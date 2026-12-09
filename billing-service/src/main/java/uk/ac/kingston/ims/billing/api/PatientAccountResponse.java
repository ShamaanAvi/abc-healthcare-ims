/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : PatientAccountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of a patient's account: charges and total cost.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param patientId patient ID
 * @param charges   charges, oldest first
 * @param totalCost sum in GBP
 */
public record PatientAccountResponse(long patientId, List<ChargeResponse> charges, BigDecimal totalCost) {
}
