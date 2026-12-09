/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffCount.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Result of counting active staff by type.
 *  Design ref : TRD 7.5
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.service;

/**
 * @param doctors      active doctors
 * @param radiologists active radiologists
 */
public record StaffCount(long doctors, long radiologists) {

    /**
     * @return all active staff
     */
    public long total() {
        return doctors + radiologists;
    }
}
