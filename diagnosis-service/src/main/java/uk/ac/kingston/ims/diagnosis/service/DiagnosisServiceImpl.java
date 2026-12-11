/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : DiagnosisServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Report rules: one report per image, patient and modality
 *               taken from imaging-service, only the author revises a draft,
 *               confirmation happens once (409 otherwise), patients see only
 *               their own confirmed reports. Events and audit records are
 *               stored in the transactional outbox with the report change
 *               (ADR-P4).
 *               Findings and diagnosis are never logged.
 *  Design ref : CWK1 Fig. 5, TRD 7.8, TRD 9
 *  Traces to  : FR4, FR7, FR8, FR9, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.diagnosis.client.ImageSummaryResponse;
import uk.ac.kingston.ims.diagnosis.client.ImagingClient;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.domain.ReportStatus;
import uk.ac.kingston.ims.diagnosis.messaging.ReportEventPublisher;
import uk.ac.kingston.ims.diagnosis.repository.DiagnosticReportRepository;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Implementation of {@link DiagnosisService}. */
@Service
public class DiagnosisServiceImpl implements DiagnosisService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "diagnosis-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "REPORT";
    /** {@code resourceId} recorded when a list of reports is read. */
    static final String LIST_RESOURCE_ID = "list";

    /** Resource ID recorded for each patient in a staff list that names no patient. */
    static final String QUERY_RESOURCE_ID = "query";

    /** Resource ID recorded for the patients whose drafts appear in the pending list. */
    static final String PENDING_RESOURCE_ID = "pending";

    private static final Logger log = LoggerFactory.getLogger(DiagnosisServiceImpl.class);

    private final DiagnosticReportRepository reportRepository;
    private final ImagingClient imagingClient;
    private final ReportEventPublisher eventPublisher;
    private final PatientAccessGuard patientAccessGuard;
    private final AuditPublisher auditPublisher;
    private final TransactionOperations transactions;

    /**
     * @param reportRepository   report persistence
     * @param imagingClient      HTTP client to imaging-service
     * @param eventPublisher     outbound event port
     * @param patientAccessGuard ownership rule with DENIED auditing
     * @param auditPublisher     audit event publisher
     * @param transactions       runs the draft save and the outbox writes as one transaction
     */
    public DiagnosisServiceImpl(DiagnosticReportRepository reportRepository, ImagingClient imagingClient,
                                ReportEventPublisher eventPublisher, PatientAccessGuard patientAccessGuard,
                                AuditPublisher auditPublisher, TransactionOperations transactions) {
        this.reportRepository = reportRepository;
        this.imagingClient = imagingClient;
        this.eventPublisher = eventPublisher;
        this.patientAccessGuard = patientAccessGuard;
        this.auditPublisher = auditPublisher;
        this.transactions = transactions;
    }

    /**
     * The image lookup is an HTTP call and stays outside the transaction; the
     * report, its ReportDraftedEvent and the audit record then commit together
     * through the outbox (ADR-P4).
     */
    @Override
    public DiagnosticReport draftReport(UUID imageId, String findings, String diagnosis) {
        AuthenticatedUser caller = CurrentUser.get();
        if (reportRepository.existsByImageId(imageId)) {
            throw new ConflictException("Image " + imageId + " already has a report");
        }
        ImageSummaryResponse image = fetchImage(imageId);
        DiagnosticReport draft = DiagnosticReport.draft(image.patientId(), imageId, image.modality(),
                staffId(caller), findings.trim(), diagnosis.trim()); // Traces: FR8 (DRAFT, linked to image and patient)
        DiagnosticReport report;
        try {
            report = transactions.execute(status -> {
                DiagnosticReport saved = reportRepository.save(draft);
                eventPublisher.publishReportDrafted(ReportDraftedEvent.create(saved.getId(), imageId,
                        saved.getPatientId(), saved.getModality(), saved.getRadiologistId())); // Traces: FR7
                audit(AuditAction.CREATE, saved.getId().toString(), saved.getPatientId());
                return saved;
            });
        } catch (DataIntegrityViolationException concurrentDraft) { // unique image_id
            throw new ConflictException("Image " + imageId + " already has a report", concurrentDraft);
        }
        log.info("Report drafted reportId={} imageId={} patientId={}", report.getId(), imageId, report.getPatientId());
        return report;
    }

    @Override
    @Transactional
    public DiagnosticReport reviseReport(long reportId, String findings, String diagnosis) {
        AuthenticatedUser caller = CurrentUser.get();
        DiagnosticReport report = findReport(reportId);
        if (!Objects.equals(report.getRadiologistId(), staffId(caller))) {
            patientAccessGuard.recordDenied(RESOURCE_TYPE, String.valueOf(reportId), report.getPatientId()); // FR15
            throw new ForbiddenException("Only the radiologist who drafted this report may revise it");
        }
        report.revise(findings.trim(), diagnosis.trim()); // 409 when already confirmed (FR9)
        audit(AuditAction.UPDATE, String.valueOf(reportId), report.getPatientId());
        log.info("Report revised reportId={}", reportId);
        return report;
    }

    @Override
    @Transactional
    public DiagnosticReport confirmReport(long reportId) {
        AuthenticatedUser caller = CurrentUser.get();
        DiagnosticReport report = findReport(reportId);
        report.confirm(staffId(caller)); // Traces: FR9 (409 if already confirmed)
        try {
            report = reportRepository.saveAndFlush(report);
        } catch (ObjectOptimisticLockingFailureException concurrentConfirm) { // another doctor won the race
            throw new ConflictException("Report already confirmed", concurrentConfirm);
        }
        ReportConfirmedEvent event = ReportConfirmedEvent.create(report.getId(), report.getImageId(),
                report.getPatientId(), report.getModality(), report.getConfirmedBy());
        eventPublisher.publishReportConfirmed(event); // ADR-P4: outbox row commits with the confirmation
        audit(AuditAction.UPDATE, String.valueOf(reportId), report.getPatientId());
        log.info("Report confirmed reportId={} doctorId={}", reportId, report.getConfirmedBy());
        return report;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiagnosticReport> listReports(Long patientId, ReportStatus status) {
        AuthenticatedUser caller = CurrentUser.get();
        Long effectivePatientId = patientId;
        ReportStatus effectiveStatus = status;
        if (caller.isPatient()) {
            if (effectivePatientId == null) {
                effectivePatientId = caller.personId(); // a patient only ever lists their own reports
            }
            if (effectiveStatus == ReportStatus.DRAFT) {
                return List.of(); // drafts are not shown to patients
            }
            effectiveStatus = ReportStatus.CONFIRMED;
        }
        if (effectivePatientId != null) {
            patientAccessGuard.checkAccess(effectivePatientId, RESOURCE_TYPE, LIST_RESOURCE_ID); // Traces: FR4
        }
        List<DiagnosticReport> reports = query(effectivePatientId, effectiveStatus); // Traces: FR13
        if (effectivePatientId != null) {
            audit(AuditAction.READ, LIST_RESOURCE_ID, effectivePatientId); // Traces: FR15
        } else { // Traces: FR15 (staff list across patients: one READ per patient listed)
            patientAccessGuard.recordListRead(RESOURCE_TYPE, QUERY_RESOURCE_ID, patientIds(reports));
        }
        return reports;
    }

    @Override
    @Transactional(readOnly = true)
    public DiagnosticReport getReport(long reportId) {
        AuthenticatedUser caller = CurrentUser.get();
        DiagnosticReport report = findReport(reportId);
        patientAccessGuard.checkAccess(report.getPatientId(), RESOURCE_TYPE, String.valueOf(reportId)); // FR4
        if (caller.isPatient() && !report.isConfirmed()) {
            throw notFound(reportId); // a draft does not exist yet as far as the patient is concerned
        }
        audit(AuditAction.READ, String.valueOf(reportId), report.getPatientId()); // Traces: FR15
        return report;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiagnosticReport> pendingReports() {
        List<DiagnosticReport> drafts = reportRepository.findByStatusOrderByCreatedAtAsc(ReportStatus.DRAFT);
        patientAccessGuard.recordListRead(RESOURCE_TYPE, PENDING_RESOURCE_ID, patientIds(drafts)); // Traces: FR15
        return drafts;
    }

    private static List<Long> patientIds(List<DiagnosticReport> reports) {
        return reports.stream().map(DiagnosticReport::getPatientId).toList();
    }

    private List<DiagnosticReport> query(Long patientId, ReportStatus status) {
        if (patientId != null && status != null) {
            return reportRepository.findByPatientIdAndStatusOrderByCreatedAtDesc(patientId, status);
        }
        if (patientId != null) {
            return reportRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
        }
        if (status != null) {
            return reportRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        return reportRepository.findAllByOrderByCreatedAtDesc();
    }

    private ImageSummaryResponse fetchImage(UUID imageId) {
        try {
            ImageSummaryResponse image = imagingClient.getImage(imageId);
            if (image == null) {
                throw new NotFoundException("Image " + imageId + " not found");
            }
            return image;
        } catch (HttpClientErrorException.NotFound missing) {
            throw new NotFoundException("Image " + imageId + " not found", missing);
        } catch (RestClientException clientFailure) {
            throw new DownstreamServiceException("imaging-service could not provide the image; please retry",
                    clientFailure);
        }
    }

    private DiagnosticReport findReport(long reportId) {
        return reportRepository.findById(reportId).orElseThrow(() -> notFound(reportId));
    }

    private static NotFoundException notFound(long reportId) {
        return new NotFoundException("Report " + reportId + " not found");
    }

    /** Staff ID from the token; an account without one falls back to its user ID. */
    private static long staffId(AuthenticatedUser caller) {
        return caller.personId() != null ? caller.personId() : caller.userId();
    }

    private void audit(AuditAction action, String resourceId, Long patientId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        auditPublisher.publish(AuditEvent.create(caller == null ? null : caller.userId(),
                caller == null ? null : caller.role(), action, RESOURCE_TYPE, resourceId, patientId, SERVICE_NAME,
                AuditEvent.OUTCOME_SUCCESS));
    }
}
