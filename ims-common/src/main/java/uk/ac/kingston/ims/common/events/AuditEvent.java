/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AuditEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Event contract describing who did what to which patient
 *               record. Published by any service through AuditPublisher and
 *               stored append-only by audit-service.
 *  Design ref : CWK1 Fig. 2 (audit service), TRD Section 5 and 7.10
 *  Traces to  : FR4, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable audit message. Contains IDs only, never names or clinical text.
 *
 * @param eventId        unique ID of this event
 * @param occurredAt     when the action happened
 * @param actorId        user ID of the caller, or {@code null} if unknown
 * @param actorRole      role of the caller, e.g. ADMIN
 * @param action         one of {@link AuditAction}, stored as its name
 * @param resourceType   kind of record, e.g. PATIENT, IMAGE, REPORT
 * @param resourceId     ID of the record, as text
 * @param patientId      patient the record belongs to, or {@code null}
 * @param sourceService  name of the publishing service
 * @param outcome        {@link #OUTCOME_SUCCESS}, {@link #OUTCOME_DENIED} or {@link #OUTCOME_FAILURE}
 */
public record AuditEvent(
        UUID eventId,
        Instant occurredAt,
        Long actorId,
        String actorRole,
        String action,
        String resourceType,
        String resourceId,
        Long patientId,
        String sourceService,
        String outcome) {

    /** The action completed. */
    public static final String OUTCOME_SUCCESS = "SUCCESS";
    /** The action was refused by an authorisation rule. */
    public static final String OUTCOME_DENIED = "DENIED";
    /** The action was attempted but failed (e.g. bad credentials). */
    public static final String OUTCOME_FAILURE = "FAILURE";

    /**
     * Creates a new audit event with a fresh ID and the current time.
     *
     * @param actorId       user ID of the caller, nullable
     * @param actorRole     role of the caller, nullable
     * @param action        what was done
     * @param resourceType  kind of record
     * @param resourceId    record ID as text
     * @param patientId     owning patient ID, nullable
     * @param sourceService publishing service name
     * @param outcome       outcome constant
     * @return the new event
     */
    public static AuditEvent create(Long actorId, String actorRole, AuditAction action,
                                    String resourceType, String resourceId, Long patientId,
                                    String sourceService, String outcome) {
        return new AuditEvent(UUID.randomUUID(), Instant.now(), actorId, actorRole, action.name(),
                resourceType, resourceId, patientId, sourceService, outcome);
    }
}
