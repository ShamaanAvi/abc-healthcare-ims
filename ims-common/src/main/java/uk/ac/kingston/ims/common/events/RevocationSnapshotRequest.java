/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationSnapshotRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Event contract an instance publishes when its revocation
 *               consumer (re)starts: "send me the current snapshot". Lets a
 *               freshly started or reconnected instance become current in
 *               milliseconds instead of waiting for the next 30 s snapshot.
 *  Design ref : ADR-P6, TRD Section 9
 *  Traces to  : NFR1, NFR9
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "please publish a RevokedAccountsSnapshot".
 *
 * @param eventId       unique ID of this request
 * @param occurredAt    when it was sent
 * @param sourceService {@code spring.application.name} of the requester (for logs)
 */
public record RevocationSnapshotRequest(UUID eventId, Instant occurredAt, String sourceService) {

    /**
     * Creates a request with a fresh ID and the current time.
     *
     * @param sourceService name of the requesting service
     * @return the request
     */
    public static RevocationSnapshotRequest from(String sourceService) {
        return new RevocationSnapshotRequest(UUID.randomUUID(), Instant.now(), sourceService);
    }
}
