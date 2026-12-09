/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AuditAction.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The fixed set of actions an AuditEvent can record, so services
 *               cannot publish misspelt action strings.
 *  Design ref : CWK1 Section 4 (GDPR accountability), TRD Section 5
 *  Traces to  : FR4, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

/** Action recorded in an {@link AuditEvent}. Values match TRD Section 5. */
public enum AuditAction {
    /** Patient data was read. */
    READ,
    /** A record was created. */
    CREATE,
    /** A record was changed. */
    UPDATE,
    /** A record was deleted or deactivated. */
    DELETE,
    /** Access was refused (e.g. a patient reading another patient's data). */
    DENIED,
    /** A user logged in. */
    LOGIN
}
