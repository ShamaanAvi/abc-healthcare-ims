/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AuditPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Interface services use to record reads, changes and denied
 *               access to patient data. Callers do not know (or care) that
 *               the implementation sends to RabbitMQ.
 *  Design ref : CWK1 Fig. 2 (audit service), TRD Section 5
 *  Traces to  : FR4, FR15, S-5
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import uk.ac.kingston.ims.common.events.AuditEvent;

import java.util.List;

/**
 * Publishes {@link AuditEvent}s. What happens on failure depends on the implementation:
 * {@link OutboxAuditPublisher} (every service with a database) fails the request when the
 * event cannot be stored; {@link RabbitAuditPublisher} logs and carries on.
 */
public interface AuditPublisher {

    /**
     * Records an audit event.
     *
     * @param event the event to publish
     */
    void publish(AuditEvent event);

    /**
     * Records several audit events, e.g. one per patient in a list result.
     * Implementations may store them together.
     *
     * @param events the events to publish
     */
    default void publishAll(List<AuditEvent> events) {
        events.forEach(this::publish);
    }
}
