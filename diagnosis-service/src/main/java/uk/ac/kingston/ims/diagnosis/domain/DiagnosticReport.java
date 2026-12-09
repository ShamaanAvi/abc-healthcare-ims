/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : DiagnosticReport.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : A radiologist's findings and diagnosis for one image. The
 *               state rules live here (encapsulation): a draft may be revised,
 *               confirmation happens once, a confirmed report is final.
 *               Findings and diagnosis are clinical text and never logged.
 *  Design ref : CWK1 Fig. 3 (DiagnosticReport.confirm), Fig. 5, TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import uk.ac.kingston.ims.common.error.ConflictException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** JPA entity for table {@code diagnostic_report}. No public setters. */
@Entity
@Table(name = "diagnostic_report", indexes = {
        @Index(name = "idx_report_patient", columnList = "patient_id"),
        @Index(name = "idx_report_status_created", columnList = "status, created_at")})
public class DiagnosticReport {

    /** Upper bound on the findings text. */
    public static final int MAX_FINDINGS_LENGTH = 10_000;
    /** Upper bound on the diagnosis text. */
    public static final int MAX_DIAGNOSIS_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    /** One report per image. */
    @Column(name = "image_id", nullable = false, unique = true)
    private UUID imageId;

    @Column(name = "radiologist_id", nullable = false)
    private Long radiologistId;

    @Column(nullable = false, columnDefinition = "text")
    private String findings;

    @Column(nullable = false, length = MAX_DIAGNOSIS_LENGTH)
    private String diagnosis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReportStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "confirmed_by")
    private Long confirmedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    /** Modality of the image, copied at drafting time (drives pricing downstream). */
    @Column(nullable = false, length = 10)
    private String modality;

    /** Optimistic lock: two doctors confirming at once cannot both succeed. */
    @Version
    private long version;

    /** Required by JPA. */
    protected DiagnosticReport() {
    }

    private DiagnosticReport(long patientId, UUID imageId, String modality, long radiologistId, String findings,
                             String diagnosis, Instant createdAt) {
        this.patientId = patientId;
        this.imageId = Objects.requireNonNull(imageId, "imageId");
        this.modality = Objects.requireNonNull(modality, "modality");
        this.radiologistId = radiologistId;
        this.findings = Objects.requireNonNull(findings, "findings");
        this.diagnosis = Objects.requireNonNull(diagnosis, "diagnosis");
        this.status = ReportStatus.DRAFT;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = createdAt;
    }

    /**
     * A new DRAFT report, timestamped now.
     *
     * @param patientId     owner of the image
     * @param imageId       reviewed image
     * @param modality      image modality name
     * @param radiologistId drafting radiologist's staff ID
     * @param findings      findings text
     * @param diagnosis     diagnosis text
     * @return the unsaved report
     */
    public static DiagnosticReport draft(long patientId, UUID imageId, String modality, long radiologistId,
                                         String findings, String diagnosis) {
        return draft(patientId, imageId, modality, radiologistId, findings, diagnosis, Instant.now());
    }

    /**
     * A new DRAFT report with a given time (used by the seed).
     *
     * @param patientId     owner of the image
     * @param imageId       reviewed image
     * @param modality      image modality name
     * @param radiologistId drafting radiologist's staff ID
     * @param findings      findings text
     * @param diagnosis     diagnosis text
     * @param createdAt     drafting time
     * @return the unsaved report
     */
    public static DiagnosticReport draft(long patientId, UUID imageId, String modality, long radiologistId,
                                         String findings, String diagnosis, Instant createdAt) {
        return new DiagnosticReport(patientId, imageId, modality, radiologistId, findings, diagnosis, createdAt);
    }

    /**
     * Confirms the report now. Name and signature match CWK1 Fig. 3.
     *
     * @param doctorId confirming doctor's staff ID
     * @throws ConflictException if the report is already confirmed
     */
    public void confirm(Long doctorId) {
        confirm(doctorId, Instant.now());
    }

    /**
     * Confirms the report at a given time (used by the seed).
     *
     * @param doctorId    confirming doctor's staff ID
     * @param confirmedAt confirmation time
     * @throws ConflictException if the report is already confirmed
     */
    public void confirm(Long doctorId, Instant confirmedAt) {
        if (status == ReportStatus.CONFIRMED) {
            throw new ConflictException("Report already confirmed"); // Traces: FR9
        }
        this.status = ReportStatus.CONFIRMED;
        this.confirmedBy = Objects.requireNonNull(doctorId, "doctorId");
        this.confirmedAt = Objects.requireNonNull(confirmedAt, "confirmedAt");
        this.updatedAt = confirmedAt;
    }

    /**
     * Replaces the findings and diagnosis of a draft.
     *
     * @param newFindings  findings text
     * @param newDiagnosis diagnosis text
     * @throws ConflictException if the report is already confirmed (it is final)
     */
    public void revise(String newFindings, String newDiagnosis) {
        if (status != ReportStatus.DRAFT) {
            throw new ConflictException("A confirmed report cannot be revised"); // Traces: FR9
        }
        this.findings = Objects.requireNonNull(newFindings, "findings");
        this.diagnosis = Objects.requireNonNull(newDiagnosis, "diagnosis");
        this.updatedAt = Instant.now();
    }

    /** @return {@code true} once a doctor has confirmed the report */
    public boolean isConfirmed() {
        return status == ReportStatus.CONFIRMED;
    }

    /** @return report ID */
    public Long getId() {
        return id;
    }

    /** @return patient ID */
    public Long getPatientId() {
        return patientId;
    }

    /** @return reviewed image ID */
    public UUID getImageId() {
        return imageId;
    }

    /** @return drafting radiologist's staff ID */
    public Long getRadiologistId() {
        return radiologistId;
    }

    /** @return findings text (never log it) */
    public String getFindings() {
        return findings;
    }

    /** @return diagnosis text (never log it) */
    public String getDiagnosis() {
        return diagnosis;
    }

    /** @return current status */
    public ReportStatus getStatus() {
        return status;
    }

    /** @return drafting time */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** @return last change time */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** @return confirming doctor's staff ID, or null */
    public Long getConfirmedBy() {
        return confirmedBy;
    }

    /** @return confirmation time, or null */
    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    /** @return image modality name */
    public String getModality() {
        return modality;
    }
}
