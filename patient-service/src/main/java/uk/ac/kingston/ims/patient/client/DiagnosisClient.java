/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : DiagnosisClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to diagnosis-service: a patient's
 *               reports for the history. With the caller's JWT relayed, a
 *               patient only receives their own confirmed reports.
 *  Design ref : CWK1 Fig. 2 (IDiagnosisAPI), Fig. 6, TRD 7.4.1, TRD 8
 *  Traces to  : FR9, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.util.List;

/** Client for {@code diagnosis-service /api/reports}. */
@HttpExchange("/api/reports")
public interface DiagnosisClient {

    /**
     * @param patientId patient ID
     * @return the patient's reports visible to the caller
     */
    @GetExchange
    List<DiagnosticReportResponse> getReports(@RequestParam("patientId") long patientId);
}
