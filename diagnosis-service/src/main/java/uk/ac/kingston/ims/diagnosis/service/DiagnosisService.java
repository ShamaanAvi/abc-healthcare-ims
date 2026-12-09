/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : DiagnosisService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business operations of the diagnosis service: draft, revise
 *               and confirm reports, and read them with role-based views.
 *  Design ref : CWK1 Fig. 2 (IDiagnosisAPI), Fig. 5, TRD 7.8
 *  Traces to  : FR4, FR8, FR9, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.service;

import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.domain.ReportStatus;

import java.util.List;
import java.util.UUID;

/** Program to this interface; {@link DiagnosisServiceImpl} implements it. */
public interface DiagnosisService {

    /**
     * A radiologist drafts the report for an image (CWK1 Fig. 5).
     *
     * @param imageId   reviewed image
     * @param findings  findings text
     * @param diagnosis diagnosis text
     * @return the saved DRAFT report
     * @throws uk.ac.kingston.ims.common.error.ConflictException          image already has a report
     * @throws uk.ac.kingston.ims.common.error.NotFoundException          no such image
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException imaging-service unavailable
     */
    DiagnosticReport draftReport(UUID imageId, String findings, String diagnosis);

    /**
     * The drafting radiologist revises a draft.
     *
     * @param reportId  report ID
     * @param findings  new findings
     * @param diagnosis new diagnosis
     * @return the updated report
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException not the drafting radiologist
     * @throws uk.ac.kingston.ims.common.error.ConflictException  already confirmed
     */
    DiagnosticReport reviseReport(long reportId, String findings, String diagnosis);

    /**
     * A doctor confirms a draft (FR9).
     *
     * @param reportId report ID
     * @return the confirmed report
     * @throws uk.ac.kingston.ims.common.error.ConflictException already confirmed
     */
    DiagnosticReport confirmReport(long reportId);

    /**
     * Lists reports. A PATIENT caller sees only their own CONFIRMED reports.
     *
     * @param patientId patient filter, optional
     * @param status    status filter, optional
     * @return reports, newest first
     */
    List<DiagnosticReport> listReports(Long patientId, ReportStatus status);

    /**
     * @param reportId report ID
     * @return the report; a PATIENT caller gets only their own confirmed reports
     * @throws uk.ac.kingston.ims.common.error.NotFoundException  missing (or a draft, for a patient)
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException another patient's report
     */
    DiagnosticReport getReport(long reportId);

    /**
     * @return DRAFT reports, oldest first (the doctors' work queue)
     */
    List<DiagnosticReport> pendingReports();
}
