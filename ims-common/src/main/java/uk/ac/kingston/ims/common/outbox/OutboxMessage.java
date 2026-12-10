/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxMessage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : One event waiting in (or sent from) a service's outbox table:
 *               the JSON body exactly as it will go on the wire, its routing
 *               key and type, and the delivery attempts so far.
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 9
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import java.util.Objects;
import java.util.UUID;

/**
 * An outbox row. The event ID is the primary key, so one event is stored once.
 *
 * @param eventId       the event's own ID (also the AMQP message ID)
 * @param routingKey    routing key on the {@code ims.events} exchange
 * @param eventType     fully qualified class name, sent as the {@code __TypeId__} header
 * @param payload       the event serialised as JSON
 * @param correlationId the request's correlation ID, or null
 * @param attempts      failed delivery attempts so far
 */
public record OutboxMessage(UUID eventId, String routingKey, String eventType, String payload,
                            String correlationId, int attempts) {

    /**
     * Validates the required fields.
     */
    public OutboxMessage {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(routingKey, "routingKey");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(payload, "payload");
    }
}
