/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : TransactionalEventOutbox.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : EventOutbox that writes the event as JSON into the outbox
 *               table inside the caller's transaction, keeps the request's
 *               correlation ID, and wakes the relay once the transaction has
 *               committed so delivery normally takes milliseconds.
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 9
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.slf4j.MDC;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.events.AfterCommit;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.time.Clock;
import java.util.UUID;

/**
 * Stores events in the service's outbox table.
 */
public class TransactionalEventOutbox implements EventOutbox {

    private final OutboxRepository repository;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final Runnable relayWakeUp;

    /**
     * @param repository  outbox table
     * @param jsonMapper  the same mapper the AMQP converter uses, so the stored JSON is the wire format
     * @param clock       time source
     * @param relayWakeUp asks the relay to run now (called after commit)
     */
    public TransactionalEventOutbox(OutboxRepository repository, JsonMapper jsonMapper, Clock clock,
                                    Runnable relayWakeUp) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.relayWakeUp = relayWakeUp;
    }

    @Override
    public void enqueue(String routingKey, UUID eventId, Object event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("EventOutbox.enqueue needs an active transaction (ADR-P4)");
        }
        String payload = jsonMapper.writeValueAsString(event);
        OutboxMessage message = new OutboxMessage(eventId, routingKey, event.getClass().getName(), payload,
                MDC.get(CorrelationId.MDC_KEY), 0);
        repository.insert(message, clock.instant());
        AfterCommit.run(relayWakeUp); // Traces: ADR-P4 - sent only once the business change is committed
    }
}
