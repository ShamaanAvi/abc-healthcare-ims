/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : EventSender.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Port the OutboxRelay uses to hand one stored event to the
 *               broker. Returns only when the broker has taken
 *               responsibility for it; anything else is an exception, so the
 *               relay keeps the event and tries again.
 *  Design ref : ADR-P4 (transactional outbox), Adapter pattern
 *  Traces to  : FR7, FR10, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

/**
 * Sends a stored event and waits for the broker's confirmation.
 */
public interface EventSender {

    /**
     * @param message the stored event
     * @throws EventNotDeliveredException if the broker did not confirm, returned the message
     *                                    as unroutable, or could not be reached
     */
    void send(OutboxMessage message);
}
