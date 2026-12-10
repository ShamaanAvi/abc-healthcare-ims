/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : EventNotDeliveredException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The broker did not take an outbox event (unreachable, no
 *               confirmation, negative confirmation or unroutable). The
 *               event stays in the outbox for another attempt.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

/**
 * Thrown by {@link EventSender#send(OutboxMessage)}.
 */
public class EventNotDeliveredException extends RuntimeException {

    /**
     * @param message reason, without event content
     */
    public EventNotDeliveredException(String message) {
        super(message);
    }

    /**
     * @param message reason, without event content
     * @param cause   the underlying failure
     */
    public EventNotDeliveredException(String message, Throwable cause) {
        super(message, cause);
    }
}
