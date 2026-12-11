/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : PatientAccessGuard.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Applies the patient ownership rule in one place for every
 *               service: if the caller may not see a patient's data, publish
 *               a DENIED audit event and throw ForbiddenException (403).
 *               Also records other refusals and staff list reads (R05).
 *  Design ref : TRD Section 6 (ownership rule), CLAUDE.md golden rule 6
 *  Traces to  : FR4, FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

import java.util.Collection;

/** Ownership check with auditing of refusals. */
public class PatientAccessGuard {

    /** Message of the 403; the same for every refused patient. */
    public static final String FORBIDDEN_MESSAGE = "You may only access your own patient records";

    private final AccessAuditor accessAuditor;

    /**
     * @param auditPublisher where DENIED events go
     * @param sourceService  this service's name, recorded in the event
     */
    public PatientAccessGuard(AuditPublisher auditPublisher, String sourceService) {
        this.accessAuditor = new AccessAuditor(auditPublisher, sourceService);
    }

    /**
     * Checks that the current caller may access the given patient's data.
     *
     * @param patientId    the patient whose data is requested
     * @param resourceType kind of record requested, e.g. PATIENT, IMAGE
     * @param resourceId   ID of the record requested
     * @return the caller, for convenience
     * @throws ForbiddenException if the caller is a patient asking for someone else's data
     */
    public AuthenticatedUser checkAccess(long patientId, String resourceType, String resourceId) {
        AuthenticatedUser caller = CurrentUser.get();
        if (!caller.canAccessPatient(patientId)) { // Traces: FR4, NFR2
            accessAuditor.denied(resourceType, resourceId, patientId);
            // The message names no patient: for a record looked up by its own ID, naming the owner
            // would tell the caller whose record it is (R05).
            throw new ForbiddenException(FORBIDDEN_MESSAGE);
        }
        return caller;
    }

    /**
     * Records a refusal by a business rule other than ownership, e.g. revising another
     * radiologist's report.
     *
     * @param resourceType kind of record
     * @param resourceId   ID of the record
     * @param patientId    patient the record belongs to
     */
    public void recordDenied(String resourceType, String resourceId, Long patientId) {
        accessAuditor.denied(resourceType, resourceId, patientId); // Traces: FR15
    }

    /**
     * Records a staff list or search read: one READ per distinct patient whose records were
     * returned. A patient only ever lists their own records, which the caller audits as before.
     *
     * @param resourceType kind of record listed
     * @param resourceId   query label, e.g. "search", "list", "pending"
     * @param patientIds   owners of the returned records
     */
    public void recordListRead(String resourceType, String resourceId, Collection<Long> patientIds) {
        accessAuditor.listRead(resourceType, resourceId, patientIds); // Traces: FR15
    }
}
