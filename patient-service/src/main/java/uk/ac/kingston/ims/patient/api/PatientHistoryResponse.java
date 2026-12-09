/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientHistoryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of GET /api/patients/{id}/history: the patient, the
 *               merged entries, total cost and the partial flag with warnings.
 *  Design ref : CWK1 Fig. 6, TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param patient   patient summary
 * @param entries   entries in the requested order
 * @param totalCost total in GBP, or null when billing was not available
 * @param partial   {@code true} if any source failed; see warnings
 * @param warnings  one message per failed source
 */
public record PatientHistoryResponse(PatientSummaryResponse patient, List<HistoryEntryResponse> entries,
                                     BigDecimal totalCost, boolean partial, List<String> warnings) {
}
