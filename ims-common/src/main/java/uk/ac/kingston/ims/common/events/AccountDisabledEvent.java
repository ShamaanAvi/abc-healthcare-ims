/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AccountDisabledEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Event contract published by auth-service after a login is
 *               disabled (patient or staff deleted). The gateway and every
 *               service add the user ID to their revocation list, so tokens
 *               the user already holds stop working at once.
 *  Design ref : ADR-P6, TRD Section 6 and 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "this login is disabled; refuse its tokens".
 * Carries the user ID only, never names (NFR2).
 *
 * @param eventId    unique ID of this event
 * @param occurredAt when the account was disabled
 * @param userId     auth-service user ID (the JWT {@code sub} claim)
 */
public record AccountDisabledEvent(UUID eventId, Instant occurredAt, long userId) {

    /**
     * Creates an event with a fresh ID and the current time.
     *
     * @param userId the disabled user's ID
     * @return the event
     */
    public static AccountDisabledEvent of(long userId) {
        return new AccountDisabledEvent(UUID.randomUUID(), Instant.now(), userId);
    }
}
