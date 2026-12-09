/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffCountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of GET /api/staff/count.
 *  Design ref : TRD 7.5
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

/**
 * @param doctors      active doctors
 * @param radiologists active radiologists
 * @param total        all active staff
 */
public record StaffCountResponse(long doctors, long radiologists, long total) {
}
