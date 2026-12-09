/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Maps DiagnosticReport entities to ReportResponse DTOs.
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;

/** Entity to DTO mapping; keeps JPA types out of the JSON contract. */
public final class ReportMapper {

    /** Base path of the reports API. */
    public static final String BASE_PATH = "/api/reports";

    private ReportMapper() {
        // static helper only
    }

    /**
     * @param report the entity
     * @return its JSON view
     */
    public static ReportResponse toResponse(DiagnosticReport report) {
        return new ReportResponse(report.getId(), report.getPatientId(), report.getImageId(), report.getModality(),
                report.getRadiologistId(), report.getFindings(), report.getDiagnosis(), report.getStatus().name(),
                report.getCreatedAt(), report.getUpdatedAt(), report.getConfirmedBy(), report.getConfirmedAt());
    }
}
