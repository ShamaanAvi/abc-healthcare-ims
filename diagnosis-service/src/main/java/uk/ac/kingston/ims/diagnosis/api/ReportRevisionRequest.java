/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportRevisionRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of PUT /api/reports/{id} (revise a draft).
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;

/**
 * @param findings  new findings text
 * @param diagnosis new diagnosis text
 */
public record ReportRevisionRequest(
        @NotBlank @Size(max = DiagnosticReport.MAX_FINDINGS_LENGTH) String findings,
        @NotBlank @Size(max = DiagnosticReport.MAX_DIAGNOSIS_LENGTH) String diagnosis) {
}
