/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AccessAuditor.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Audit records that the ownership guard does not cover:
 *               refusals by role or by business rule, and staff list or
 *               search reads that return several patients' records at once
 *               (one READ per patient in the result, so the audit trail of
 *               each patient shows the query). IDs only, never content.
 *  Design ref : TRD Section 6 (ownership rule) and 7.10, Remediation R05
 *  Traces to  : FR4, FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Publishes DENIED events for refusals and per-patient READ events for list queries. */
public class AccessAuditor {

    /** Resource type recorded for a refusal by role ({@code @PreAuthorize}). */
    public static final String ENDPOINT_RESOURCE_TYPE = "ENDPOINT";

    /** Longest resource ID the audit store keeps (audit_record.resource_id). */
    static final int MAX_RESOURCE_ID_LENGTH = 64;

    private final AuditPublisher auditPublisher;
    private final String sourceService;

    /**
     * @param auditPublisher where the events go
     * @param sourceService  this service's name, recorded in each event
     */
    public AccessAuditor(AuditPublisher auditPublisher, String sourceService) {
        this.auditPublisher = auditPublisher;
        this.sourceService = sourceService;
    }

    /**
     * Records a refusal of the current caller.
     *
     * @param resourceType kind of record or {@link #ENDPOINT_RESOURCE_TYPE}
     * @param resourceId   record ID or "METHOD path"; cut to the stored length
     * @param patientId    patient concerned, or {@code null} when not known
     */
    public void denied(String resourceType, String resourceId, Long patientId) {
        Optional<AuthenticatedUser> caller = CurrentUser.optional();
        auditPublisher.publish(AuditEvent.create(caller.map(AuthenticatedUser::userId).orElse(null),
                caller.map(AuthenticatedUser::role).orElse(null), AuditAction.DENIED, resourceType,
                truncate(resourceId), patientId, sourceService, AuditEvent.OUTCOME_DENIED)); // Traces: FR4, FR15
    }

    /**
     * Records that the current caller received a list in which these patients' records appear:
     * one READ event per distinct patient, stored together.
     *
     * @param resourceType kind of record listed, e.g. PATIENT, IMAGE, REPORT
     * @param resourceId   query label, e.g. "search" or "pending"
     * @param patientIds   owners of the returned records; nulls and repeats are ignored
     */
    public void listRead(String resourceType, String resourceId, Collection<Long> patientIds) {
        Optional<AuthenticatedUser> caller = CurrentUser.optional();
        Long actorId = caller.map(AuthenticatedUser::userId).orElse(null);
        String actorRole = caller.map(AuthenticatedUser::role).orElse(null);
        List<AuditEvent> events = patientIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .map(patientId -> AuditEvent.create(actorId, actorRole, AuditAction.READ, resourceType,
                        truncate(resourceId), patientId, sourceService, AuditEvent.OUTCOME_SUCCESS))
                .toList();
        if (!events.isEmpty()) {
            auditPublisher.publishAll(events); // Traces: FR15 (who saw which patient in a list)
        }
    }

    private static String truncate(String resourceId) {
        if (resourceId == null || resourceId.length() <= MAX_RESOURCE_ID_LENGTH) {
            return resourceId;
        }
        return resourceId.substring(0, MAX_RESOURCE_ID_LENGTH);
    }
}
