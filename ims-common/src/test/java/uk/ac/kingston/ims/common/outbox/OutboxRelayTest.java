/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxRelayTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the relay on a real outbox table: confirmed events are
 *               marked sent and not sent again; a broker failure keeps the
 *               event, stops the batch and backs off exponentially (capped);
 *               after the broker returns every stored event goes out once;
 *               several batches drain a large backlog.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : FR7, FR10, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxRelayTest {

    private static final Instant START = Instant.parse("2026-12-11T10:00:00Z");

    /** Clock whose time the test can move. */
    private static final class MovableClock extends Clock {
        private Instant now = START;

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    /** Broker stand-in: records what it accepted, or fails while "down". */
    private static final class ScriptedSender implements EventSender {
        private final List<UUID> delivered = new ArrayList<>();
        private boolean brokerDown;
        private int attempts;

        @Override
        public void send(OutboxMessage message) {
            attempts++;
            if (brokerDown) {
                throw new EventNotDeliveredException("broker unreachable: connection refused");
            }
            delivered.add(message.eventId());
        }
    }

    private final OutboxTestDatabase database = new OutboxTestDatabase();
    private final MovableClock clock = new MovableClock();
    private final ScriptedSender sender = new ScriptedSender();
    private final OutboxProperties properties = defaults(Map.of("ims.outbox.batch-size", "2"));
    private final OutboxRelay relay = new OutboxRelay(database.repository, sender, database.transactions,
            properties, clock);

    private static OutboxProperties defaults(Map<String, String> overrides) {
        return new Binder(new MapConfigurationPropertySource(overrides))
                .bindOrCreate("ims.outbox", Bindable.of(OutboxProperties.class));
    }

    private OutboxMessage stored(String routingKey) {
        OutboxMessage message = OutboxTestDatabase.message(routingKey);
        database.repository.insert(message, clock.instant());
        return message;
    }

    @Test
    void defaults_areTheDocumentedValues() {
        OutboxProperties standard = defaults(Map.of());
        assertThat(standard.pollInterval()).isEqualTo(Duration.ofSeconds(1));
        assertThat(standard.batchSize()).isEqualTo(50);
        assertThat(standard.confirmTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(standard.maxBackoff()).isEqualTo(Duration.ofSeconds(60));
        assertThat(standard.retention()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void confirmedEvents_areMarkedSentAndNotSentAgain() {
        OutboxMessage image = stored("image.uploaded");
        OutboxMessage report = stored("report.drafted");

        assertThat(relay.relayDue()).isEqualTo(2);
        assertThat(relay.relayDue()).isZero();

        assertThat(sender.delivered).containsExactly(image.eventId(), report.eventId());
        assertThat(database.unpublishedCount()).isZero();
    }

    @Test
    void brokerDown_keepsEventsStopsTheBatchAndBacksOff() {
        stored("image.uploaded");
        stored("report.drafted");
        sender.brokerDown = true;

        assertThat(relay.relayDue()).isZero();
        assertThat(sender.attempts).isEqualTo(1); // stopped at the first failure
        assertThat(database.unpublishedCount()).isEqualTo(2);

        relay.relayDue(); // second event is still due now
        int attemptsSoFar = sender.attempts;
        relay.relayDue(); // both are now backing off
        assertThat(sender.attempts).isEqualTo(attemptsSoFar);
    }

    @Test
    void brokerBack_everyStoredEventIsDeliveredOnce() {
        OutboxMessage image = stored("image.uploaded");
        OutboxMessage report = stored("report.drafted");
        OutboxMessage confirm = stored("report.confirmed");
        sender.brokerDown = true;
        relay.relayDue();
        relay.relayDue();

        sender.brokerDown = false;
        clock.advance(Duration.ofSeconds(1)); // first backoff has passed
        relay.relayDue();

        assertThat(sender.delivered).containsExactlyInAnyOrder(image.eventId(), report.eventId(), confirm.eventId());
        assertThat(database.unpublishedCount()).isZero();
    }

    @Test
    void largeBacklog_isDrainedInSeveralBatches() {
        for (int index = 0; index < 5; index++) {
            stored("task.recorded");
        }
        assertThat(relay.relayDue()).isEqualTo(5); // batch size 2: three transactions
        assertThat(database.unpublishedCount()).isZero();
    }

    @Test
    void backoff_doublesAndIsCapped() {
        assertThat(relay.backoff(1)).isEqualTo(Duration.ofSeconds(1));
        assertThat(relay.backoff(2)).isEqualTo(Duration.ofSeconds(2));
        assertThat(relay.backoff(4)).isEqualTo(Duration.ofSeconds(8));
        assertThat(relay.backoff(7)).isEqualTo(Duration.ofSeconds(60));
        assertThat(relay.backoff(500)).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void tick_removesOldSentEventsButKeepsUnsentOnes() {
        OutboxMessage sent = stored("image.uploaded");
        relay.relayDue();
        sender.brokerDown = true;
        stored("report.drafted");
        clock.advance(Duration.ofDays(8));

        relay.tick();

        assertThat(database.rowCount()).isEqualTo(1);
        assertThat(database.unpublishedCount()).isEqualTo(1);
        assertThat(sender.delivered).containsExactly(sent.eventId());
    }

    @Test
    void startAndStop_runTheScheduler() throws InterruptedException {
        stored("image.uploaded");
        relay.start();
        try {
            assertThat(relay.isRunning()).isTrue();
            long deadline = System.currentTimeMillis() + 5000;
            while (database.unpublishedCount() > 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            assertThat(database.unpublishedCount()).isZero();
        } finally {
            relay.stop();
        }
        assertThat(relay.isRunning()).isFalse();
    }
}
