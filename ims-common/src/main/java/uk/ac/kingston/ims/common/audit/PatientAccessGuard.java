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
 *  Design ref : TRD Section 6 (ownership rule), CLAUDE.md golden rule 6
 *  Traces to  : FR4, FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

/** Ownership check with auditing of refusals. */
public class PatientAccessGuard {

    private final AuditPublisher auditPublisher;
    private final String sourceService;

    /**
     * @param auditPublisher where DENIED events go
     * @param sourceService  this service's name, recorded in the event
     */
    public PatientAccessGuard(AuditPublisher auditPublisher, String sourceService) {
        this.auditPublisher = auditPublisher;
        this.sourceService = sourceService;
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
            auditPublisher.publish(AuditEvent.create(caller.userId(), caller.role(), AuditAction.DENIED,
                    resourceType, resourceId, patientId, sourceService, AuditEvent.OUTCOME_DENIED));
            throw new ForbiddenException("Access to patient " + patientId + " is not allowed");
        }
        return caller;
    }
}
