/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevokedAccountsSnapshot.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Event contract with the full set of disabled user IDs,
 *               published by auth-service every 30 s, when it starts and when
 *               an instance asks for it. Replaces each receiver's revocation
 *               list, so a lost AccountDisabledEvent is corrected within one
 *               period, and proves the receiver's view is current.
 *  Design ref : ADR-P6, TRD Section 6 and 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable message: "these are all the disabled logins right now".
 *
 * @param eventId         unique ID of this snapshot
 * @param occurredAt      when auth-service read the set
 * @param disabledUserIds every disabled user ID (IDs only, NFR2)
 */
public record RevokedAccountsSnapshot(UUID eventId, Instant occurredAt, Set<Long> disabledUserIds) {

    /**
     * Copies the set so the record stays immutable.
     *
     * @param eventId         unique ID of this snapshot
     * @param occurredAt      when auth-service read the set
     * @param disabledUserIds every disabled user ID
     */
    public RevokedAccountsSnapshot {
        disabledUserIds = disabledUserIds == null ? Set.of() : Set.copyOf(disabledUserIds);
    }

    /**
     * Creates a snapshot with a fresh ID and the current time.
     *
     * @param disabledUserIds every disabled user ID
     * @return the snapshot
     */
    public static RevokedAccountsSnapshot of(Set<Long> disabledUserIds) {
        return new RevokedAccountsSnapshot(UUID.randomUUID(), Instant.now(), disabledUserIds);
    }
}
