/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AccountEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Outbound port for account-revocation events, so the service
 *               layer does not depend on RabbitMQ (program to interfaces).
 *  Design ref : ADR-P6, TRD Section 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.messaging;

import java.util.Set;

/**
 * Publishes the events that let the gateway and services refuse tokens of
 * disabled accounts.
 */
public interface AccountEventPublisher {

    /**
     * Announces that one login has been disabled.
     *
     * @param userId the disabled user's ID
     * @return {@code true} if the broker accepted the event
     */
    boolean publishAccountDisabled(long userId);

    /**
     * Publishes the full set of disabled logins.
     *
     * @param disabledUserIds every disabled user ID
     * @return {@code true} if the broker accepted the snapshot
     */
    boolean publishSnapshot(Set<Long> disabledUserIds);
}
