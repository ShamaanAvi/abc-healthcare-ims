/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of POST /api/reports (a radiologist's draft). The
 *               patient and modality are not accepted from the client: they
 *               come from the image.
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;

import java.util.UUID;

/**
 * @param imageId   reviewed image
 * @param findings  findings text
 * @param diagnosis diagnosis text
 */
public record ReportRequest(
        @NotNull UUID imageId,
        @NotBlank @Size(max = DiagnosticReport.MAX_FINDINGS_LENGTH) String findings,
        @NotBlank @Size(max = DiagnosticReport.MAX_DIAGNOSIS_LENGTH) String diagnosis) {
}
