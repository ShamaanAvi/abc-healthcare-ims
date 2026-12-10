/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxRelay.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Moves committed events from the outbox table to RabbitMQ.
 *               Runs right after each commit (wake-up) and every
 *               poll-interval; locks due rows (SKIP LOCKED on PostgreSQL),
 *               sends each with a publisher confirmation, marks it sent, or
 *               records the failure and retries with exponential backoff.
 *               Stops a batch at the first failure (the broker is probably
 *               down), warns while events are stuck, and deletes sent rows
 *               after the retention period.
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 9
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background publisher for the transactional outbox.
 */
public class OutboxRelay implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final EventSender sender;
    private final TransactionOperations transactions;
    private final OutboxProperties properties;
    private final Clock clock;
    private final AtomicBoolean wakeUpPending = new AtomicBoolean();

    private ScheduledExecutorService executor;
    private volatile boolean running;
    private Instant lastBacklogReport = Instant.EPOCH;
    private Instant lastCleanup = Instant.EPOCH;

    /**
     * @param repository   outbox table
     * @param sender       broker adapter
     * @param transactions runs each batch in one transaction (row locks)
     * @param properties   intervals, batch size, backoff, retention
     * @param clock        time source
     */
    public OutboxRelay(OutboxRepository repository, EventSender sender, TransactionOperations transactions,
                       OutboxProperties properties, Clock clock) {
        this.repository = repository;
        this.sender = sender;
        this.transactions = transactions;
        this.properties = properties;
        this.clock = clock;
    }

    /** Asks for a run now; several requests before it starts are merged into one. */
    public void wakeUp() {
        ScheduledExecutorService current = executor;
        if (running && current != null && wakeUpPending.compareAndSet(false, true)) {
            current.execute(this::safeRun);
        }
    }

    /**
     * Sends every due event, batch by batch, until none is left or a send fails.
     *
     * @return events confirmed by the broker in this run
     */
    public int relayDue() {
        int sentTotal = 0;
        while (true) {
            BatchResult batch = transactions.execute(status -> relayBatch());
            if (batch == null) {
                return sentTotal;
            }
            sentTotal += batch.sent();
            if (batch.failed() || batch.locked() < properties.batchSize()) {
                return sentTotal;
            }
        }
    }

    private BatchResult relayBatch() {
        Instant now = clock.instant();
        List<OutboxMessage> due = repository.lockDue(now, properties.batchSize());
        int sent = 0;
        for (OutboxMessage message : due) {
            try {
                sender.send(message);
                repository.markPublished(message.eventId(), clock.instant());
                sent++;
            } catch (EventNotDeliveredException deliveryFailure) {
                recordFailure(message, deliveryFailure);
                return new BatchResult(due.size(), sent, true); // broker likely down: stop, keep the rest due
            }
        }
        if (sent > 0) {
            log.debug("Outbox relayed {} event(s)", sent);
        }
        return new BatchResult(due.size(), sent, false);
    }

    private void recordFailure(OutboxMessage message, EventNotDeliveredException deliveryFailure) {
        int attempts = message.attempts() + 1;
        Duration delay = backoff(attempts);
        repository.markFailed(message.eventId(), attempts, clock.instant().plus(delay), deliveryFailure.getMessage());
        if (attempts >= properties.alertAfterAttempts()) {
            log.error("Outbox event still not delivered eventId={} routingKey={} attempts={} nextRetryIn={}s reason={}",
                    message.eventId(), message.routingKey(), attempts, delay.toSeconds(), deliveryFailure.getMessage());
        } else {
            log.warn("Outbox event not delivered, will retry eventId={} routingKey={} attempts={} nextRetryIn={}s "
                    + "reason={}", message.eventId(), message.routingKey(), attempts, delay.toSeconds(),
                    deliveryFailure.getMessage());
        }
    }

    /**
     * Exponential backoff: initial, 2x, 4x ... capped at max-backoff.
     *
     * @param attempts failed attempts so far (1 or more)
     * @return delay before the next attempt
     */
    Duration backoff(int attempts) {
        long factor = 1L << Math.min(attempts - 1, 20);
        Duration delay = properties.initialBackoff().multipliedBy(factor);
        return delay.compareTo(properties.maxBackoff()) > 0 ? properties.maxBackoff() : delay;
    }

    /** One scheduled tick: relay, report the backlog when it is old, clean up now and then. */
    void tick() {
        relayDue();
        Instant now = clock.instant();
        reportBacklog(now);
        if (Duration.between(lastCleanup, now).compareTo(properties.cleanupInterval()) >= 0) {
            lastCleanup = now;
            int deleted = repository.deletePublishedBefore(now.minus(properties.retention()));
            if (deleted > 0) {
                log.info("Outbox retention removed {} sent event(s) older than {}", deleted, properties.retention());
            }
        }
    }

    private void reportBacklog(Instant now) {
        if (Duration.between(lastBacklogReport, now).compareTo(properties.backlogReportInterval()) < 0) {
            return;
        }
        OutboxRepository.OutboxBacklog backlog = repository.backlog(now);
        if (backlog.pending() > 0 && backlog.oldestAge().compareTo(properties.backlogWarnAge()) >= 0) {
            lastBacklogReport = now;
            log.error("Outbox backlog pending={} oldestAgeSeconds={} maxAttempts={} (events are kept and retried; "
                    + "check the broker)", backlog.pending(), backlog.oldestAge().toSeconds(), backlog.maxAttempts());
        }
    }

    private void safeRun() {
        wakeUpPending.set(false);
        try {
            relayDue();
        } catch (RuntimeException unexpected) { // e.g. database briefly unavailable: the next tick retries
            log.warn("Outbox relay run failed reason={}", unexpected.getMessage());
        }
    }

    private void safeTick() {
        try {
            tick();
        } catch (RuntimeException unexpected) {
            log.warn("Outbox relay tick failed reason={}", unexpected.getMessage());
        }
    }

    @Override
    public void start() {
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ims-outbox-relay");
            thread.setDaemon(true);
            return thread;
        });
        running = true;
        long intervalMillis = properties.pollInterval().toMillis();
        executor.scheduleWithFixedDelay(this::safeTick, 0, intervalMillis, TimeUnit.MILLISECONDS);
        log.info("Outbox relay started pollInterval={}", properties.pollInterval());
    }

    @Override
    public void stop() {
        running = false;
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(properties.confirmTimeout().toMillis() + 1000, TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** Starts after the broker connection and listeners, stops before them. */
    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 1000;
    }

    private record BatchResult(int locked, int sent, boolean failed) {
    }
}
