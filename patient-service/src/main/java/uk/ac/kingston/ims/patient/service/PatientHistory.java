/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientHistory.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Result of the history composition: the patient, the merged
 *               and sorted entries, the total cost, and whether any source
 *               was unavailable (partial result with warnings).
 *  Design ref : CWK1 Fig. 6, CWK1 Section 3.4 (S5), TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import uk.ac.kingston.ims.patient.domain.Patient;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param patient   the patient
 * @param entries   merged entries in the requested order
 * @param totalCost total from billing, or null if billing was not available
 * @param partial   {@code true} if any source failed or timed out
 * @param warnings  one message per failed source
 */
public record PatientHistory(Patient patient, List<HistoryEntry> entries, BigDecimal totalCost, boolean partial,
                             List<String> warnings) {
}
