/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : MedicalImage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Metadata of one uploaded medical image. The file itself
 *               lives in ImageStorage under a key that contains no patient
 *               details: images/{yyyy}/{MM}/{uuid}.
 *  Design ref : CWK1 Fig. 3 (MedicalImage), TRD 7.6
 *  Traces to  : FR5, FR6, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.UUID;

/** JPA entity for table {@code medical_image}. Immutable after creation. */
@Entity
@Table(name = "medical_image", indexes = @Index(name = "idx_medical_image_patient", columnList = "patient_id"))
public class MedicalImage {

    /** Prefix of every storage key. */
    public static final String STORAGE_KEY_PREFIX = "images";

    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ImageModality modality;

    @Enumerated(EnumType.STRING)
    @Column(name = "disease_category", nullable = false, length = 20)
    private DiseaseCategory diseaseCategory;

    @Column(name = "body_part", length = 60)
    private String bodyPart;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 60)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "storage_key", nullable = false, unique = true, length = 80)
    private String storageKey;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    /** Required by JPA. */
    protected MedicalImage() {
    }

    private MedicalImage(UUID id, long patientId, ImageModality modality, DiseaseCategory diseaseCategory,
                         String bodyPart, String originalFilename, String contentType, long sizeBytes,
                         long uploadedBy, Instant uploadedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.patientId = patientId;
        this.modality = Objects.requireNonNull(modality, "modality");
        this.diseaseCategory = Objects.requireNonNull(diseaseCategory, "diseaseCategory");
        this.bodyPart = bodyPart;
        this.originalFilename = originalFilename;
        this.contentType = Objects.requireNonNull(contentType, "contentType");
        this.sizeBytes = sizeBytes;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = Objects.requireNonNull(uploadedAt, "uploadedAt");
        this.storageKey = storageKeyFor(id, uploadedAt);
    }

    /**
     * Factory for a newly uploaded image with a fresh random ID.
     *
     * @param patientId        patient the image belongs to
     * @param modality         MRI, CT or XRAY
     * @param diseaseCategory  classification
     * @param bodyPart         e.g. "Chest", optional
     * @param originalFilename file name as uploaded (display only, never used as a path)
     * @param contentType      validated MIME type
     * @param sizeBytes        file size
     * @param uploadedBy       staff ID of the uploader
     * @return the new, unsaved image
     */
    public static MedicalImage newUpload(long patientId, ImageModality modality, DiseaseCategory diseaseCategory,
                                         String bodyPart, String originalFilename, String contentType,
                                         long sizeBytes, long uploadedBy) {
        return new MedicalImage(UUID.randomUUID(), patientId, modality, diseaseCategory, bodyPart,
                originalFilename, contentType, sizeBytes, uploadedBy, Instant.now());
    }

    /**
     * Factory with a fixed ID and time, used for deterministic seed data.
     *
     * @param id               fixed image ID
     * @param patientId        patient ID
     * @param modality         modality
     * @param diseaseCategory  classification
     * @param bodyPart         body part
     * @param originalFilename file name
     * @param contentType      MIME type
     * @param sizeBytes        size
     * @param uploadedBy       staff ID
     * @param uploadedAt       upload time
     * @return the new, unsaved image
     */
    public static MedicalImage withId(UUID id, long patientId, ImageModality modality,
                                      DiseaseCategory diseaseCategory, String bodyPart, String originalFilename,
                                      String contentType, long sizeBytes, long uploadedBy, Instant uploadedAt) {
        return new MedicalImage(id, patientId, modality, diseaseCategory, bodyPart, originalFilename, contentType,
                sizeBytes, uploadedBy, uploadedAt);
    }

    /**
     * Storage key with no patient details in it (privacy): {@code images/yyyy/MM/uuid}.
     *
     * @param id         image ID
     * @param uploadedAt upload time (UTC year and month)
     * @return the key
     */
    public static String storageKeyFor(UUID id, Instant uploadedAt) {
        ZonedDateTime utc = uploadedAt.atZone(ZoneOffset.UTC);
        return "%s/%04d/%02d/%s".formatted(STORAGE_KEY_PREFIX, utc.getYear(), utc.getMonthValue(), id);
    }

    /** @return image ID */
    public UUID getId() {
        return id;
    }

    /** @return patient ID */
    public Long getPatientId() {
        return patientId;
    }

    /** @return modality */
    public ImageModality getModality() {
        return modality;
    }

    /** @return disease category */
    public DiseaseCategory getDiseaseCategory() {
        return diseaseCategory;
    }

    /** @return body part, may be null */
    public String getBodyPart() {
        return bodyPart;
    }

    /** @return original file name, may be null */
    public String getOriginalFilename() {
        return originalFilename;
    }

    /** @return MIME type */
    public String getContentType() {
        return contentType;
    }

    /** @return size in bytes */
    public long getSizeBytes() {
        return sizeBytes;
    }

    /** @return key of the file in ImageStorage */
    public String getStorageKey() {
        return storageKey;
    }

    /** @return staff ID of the uploader */
    public Long getUploadedBy() {
        return uploadedBy;
    }

    /** @return upload time */
    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
