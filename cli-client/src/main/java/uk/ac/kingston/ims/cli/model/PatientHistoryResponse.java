/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PatientHistoryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Body of GET /api/patients/{id}/history (API composition).
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Date-ordered patient history with its total cost.
 *
 * @param patient   patient header
 * @param entries   entries in the requested order
 * @param totalCost total charged to the patient, or {@code null} if billing did not answer
 * @param partial   {@code true} if a service did not answer and some entries are missing
 * @param warnings  which parts are missing when {@code partial}
 */
public record PatientHistoryResponse(PatientSummary patient, List<HistoryEntry> entries, BigDecimal totalCost,
                                     boolean partial, List<String> warnings) {
}
