/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : PatientHistory.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Response of GET /api/patients/{id}/history.
 *  Design ref : CWK1 Fig. 6, TRD 7.4
 *  Traces to  : FR10, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Date-ordered patient history with its total cost.
 *
 * @param patient   patient header
 * @param entries   entries in the requested order
 * @param totalCost total charged, or {@code null} if billing did not answer
 * @param partial   {@code true} if some part is missing or still being charged
 * @param warnings  what is missing when {@code partial}
 */
public record PatientHistory(PatientSummary patient, List<HistoryEntry> entries, BigDecimal totalCost,
                             boolean partial, List<String> warnings) {
}
