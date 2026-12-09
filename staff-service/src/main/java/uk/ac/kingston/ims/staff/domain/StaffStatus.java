/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffStatus.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Lifecycle of a staff record: ACTIVE, or INACTIVE after deletion (record retained).
 *  Design ref : TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

/** Soft delete marker. */
public enum StaffStatus {
    ACTIVE,
    INACTIVE
}
