/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : EventOutbox.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Port producers use to publish an event reliably: the event
 *               is stored in the caller's database transaction and sent to
 *               RabbitMQ later by the OutboxRelay. A rolled-back change
 *               therefore never publishes, and a committed one always does
 *               (at least once).
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 9
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import java.util.UUID;

/**
 * Stores events for at-least-once delivery after commit.
 */
public interface EventOutbox {

    /**
     * Stores the event in the current transaction.
     *
     * @param routingKey routing key on {@code ims.events}
     * @param eventId    the event's ID; consumers use it to drop duplicates
     * @param event      the event record (serialised to JSON)
     * @throws IllegalStateException if no transaction is active, because the event could
     *                               then commit without the business change, or the other way round
     */
    void enqueue(String routingKey, UUID eventId, Object event);
}
