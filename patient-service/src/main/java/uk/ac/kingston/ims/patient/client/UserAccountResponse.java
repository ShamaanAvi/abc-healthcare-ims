/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : UserAccountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The account returned by auth-service POST /internal/users
 *               (only the fields this service needs).
 *  Design ref : TRD 7.3 and 8
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

/**
 * @param id       account ID in auth-service
 * @param role     account role
 * @param personId patient ID the login belongs to
 * @param enabled  whether the login is active
 */
public record UserAccountResponse(Long id, String role, Long personId, boolean enabled) {
}
