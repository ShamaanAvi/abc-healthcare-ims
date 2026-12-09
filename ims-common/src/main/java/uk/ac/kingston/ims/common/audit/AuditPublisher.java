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

/** Publishes {@link AuditEvent}s. Implementations must never throw to the caller. */
public interface AuditPublisher {

    /**
     * Records an audit event. Failures are logged, not propagated, so auditing
     * cannot break the user's request.
     *
     * @param event the event to publish
     */
    void publish(AuditEvent event);
}
