/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : DiagnosticReportRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for diagnostic reports: lookups by
 *               image, patient and status, and the doctor's pending queue.
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.domain.ReportStatus;

import java.util.List;
import java.util.UUID;

/** Repository pattern: persistence of {@link DiagnosticReport}s. */
public interface DiagnosticReportRepository extends JpaRepository<DiagnosticReport, Long> {

    /**
     * @param imageId image ID
     * @return {@code true} if the image already has a report
     */
    boolean existsByImageId(UUID imageId);

    /**
     * @param status report status
     * @return matching reports, oldest first (the doctor's work queue)
     */
    List<DiagnosticReport> findByStatusOrderByCreatedAtAsc(ReportStatus status);

    /**
     * @param status report status
     * @return matching reports, newest first
     */
    List<DiagnosticReport> findByStatusOrderByCreatedAtDesc(ReportStatus status);

    /**
     * @param patientId patient ID
     * @return the patient's reports, newest first
     */
    List<DiagnosticReport> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    /**
     * @param patientId patient ID
     * @param status    report status
     * @return the patient's reports in that status, newest first
     */
    List<DiagnosticReport> findByPatientIdAndStatusOrderByCreatedAtDesc(Long patientId, ReportStatus status);

    /**
     * @return every report, newest first
     */
    List<DiagnosticReport> findAllByOrderByCreatedAtDesc();
}
