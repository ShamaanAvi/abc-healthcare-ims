/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Upload sequence of CWK1 Fig. 4: validate file, check patient
 *               (PatientClient), store file (ImageStorage), then save the
 *               metadata, ImageUploadedEvent and the CREATE audit record in
 *               one transaction (transactional outbox). Enforces the
 *               ownership rule on reads and audits access. Logs IDs only.
 *  Design ref : CWK1 Fig. 4, TRD 7.6, ADR-P4
 *  Traces to  : FR4, FR5, FR6, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.imaging.client.PatientClient;
import uk.ac.kingston.ims.imaging.client.PatientExistsResponse;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;
import uk.ac.kingston.ims.imaging.messaging.ImageEventPublisher;
import uk.ac.kingston.ims.imaging.repository.MedicalImageRepository;
import uk.ac.kingston.ims.imaging.storage.ImageStorage;
import uk.ac.kingston.ims.imaging.storage.ImageStorageException;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import static uk.ac.kingston.ims.imaging.repository.ImageSpecifications.hasDiseaseCategory;
import static uk.ac.kingston.ims.imaging.repository.ImageSpecifications.hasModality;
import static uk.ac.kingston.ims.imaging.repository.ImageSpecifications.hasPatientId;
import static uk.ac.kingston.ims.imaging.repository.ImageSpecifications.uploadedBefore;
import static uk.ac.kingston.ims.imaging.repository.ImageSpecifications.uploadedFrom;

/** Implementation of {@link ImageService}. */
@Service
public class ImageServiceImpl implements ImageService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "imaging-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "IMAGE";
    /** {@code resourceId} recorded when a list of images is read. */
    static final String LIST_RESOURCE_ID = "list";

    /** Resource ID recorded for each patient in a staff list that names no patient. */
    static final String QUERY_RESOURCE_ID = "query";

    private static final int MAX_FILENAME_LENGTH = 255;

    private static final Logger log = LoggerFactory.getLogger(ImageServiceImpl.class);

    private final MedicalImageRepository imageRepository;
    private final ImageStorage imageStorage;
    private final PatientClient patientClient;
    private final ImageEventPublisher eventPublisher;
    private final ImageFileValidator fileValidator;
    private final PatientAccessGuard patientAccessGuard;
    private final AuditPublisher auditPublisher;
    private final TransactionOperations transactions;

    /**
     * @param imageRepository    metadata persistence
     * @param imageStorage       file storage component (local or S3)
     * @param patientClient      HTTP client to patient-service
     * @param eventPublisher     outbound event port
     * @param fileValidator      file type and size checks
     * @param patientAccessGuard ownership rule with DENIED auditing
     * @param auditPublisher     audit event publisher
     * @param transactions       runs the metadata save and the outbox writes as one transaction
     */
    public ImageServiceImpl(MedicalImageRepository imageRepository, ImageStorage imageStorage,
                            PatientClient patientClient, ImageEventPublisher eventPublisher,
                            ImageFileValidator fileValidator, PatientAccessGuard patientAccessGuard,
                            AuditPublisher auditPublisher, TransactionOperations transactions) {
        this.imageRepository = imageRepository;
        this.imageStorage = imageStorage;
        this.patientClient = patientClient;
        this.eventPublisher = eventPublisher;
        this.fileValidator = fileValidator;
        this.patientAccessGuard = patientAccessGuard;
        this.auditPublisher = auditPublisher;
        this.transactions = transactions;
    }

    /**
     * The file is stored first, outside the transaction (it is not in the
     * database). The metadata, the ImageUploadedEvent and the audit record then
     * commit together through the outbox (ADR-P4), so a committed image is
     * always announced and a failed save announces nothing. If the transaction
     * fails the stored file is deleted again.
     */
    @Override
    public MedicalImage upload(ImageUpload upload) {
        AuthenticatedUser caller = CurrentUser.get();
        String contentType = fileValidator.validate(upload); // Traces: FR5
        requireActivePatient(upload.patientId());

        long uploadedBy = caller.personId() != null ? caller.personId() : caller.userId(); // staff ID; admin: user ID
        MedicalImage newImage = MedicalImage.newUpload(upload.patientId(), upload.modality(), upload.diseaseCategory(),
                trimToNull(upload.bodyPart()), safeFilename(upload.originalFilename()), contentType,
                upload.sizeBytes(), uploadedBy); // Traces: FR6 (classification)

        storeFile(upload, newImage);
        MedicalImage image;
        try {
            image = transactions.execute(status -> {
                MedicalImage saved = imageRepository.save(newImage);
                eventPublisher.publishImageUploaded(ImageUploadedEvent.create(saved.getId(), saved.getPatientId(),
                        saved.getModality().name(), saved.getDiseaseCategory().name(), uploadedBy)); // Traces: FR7
                audit(AuditAction.CREATE, saved.getId().toString(), saved.getPatientId());
                return saved;
            });
        } catch (RuntimeException saveFailure) {
            deleteFileQuietly(newImage.getStorageKey()); // compensation: no orphan files
            throw saveFailure;
        }
        log.info("Image uploaded imageId={} patientId={} modality={}", image.getId(), image.getPatientId(),
                image.getModality());
        return image;
    }

    @Override
    public Page<MedicalImage> listImages(ImageFilter filter, Pageable pageable) {
        AuthenticatedUser caller = CurrentUser.get();
        ImageFilter effectiveFilter = filter;
        if (caller.isPatient() && filter.patientId() == null) {
            effectiveFilter = filter.forPatient(caller.personId()); // a patient only ever lists their own images
        }
        if (effectiveFilter.patientId() != null) {
            patientAccessGuard.checkAccess(effectiveFilter.patientId(), RESOURCE_TYPE, LIST_RESOURCE_ID); // FR4
        }
        Specification<MedicalImage> specification = Specification.allOf(
                hasPatientId(effectiveFilter.patientId()),
                hasModality(effectiveFilter.modality()),
                hasDiseaseCategory(effectiveFilter.diseaseCategory()),
                uploadedFrom(effectiveFilter.from()),
                uploadedBefore(effectiveFilter.toExclusive())); // Traces: FR13
        Page<MedicalImage> page = imageRepository.findAll(specification, pageable);
        if (effectiveFilter.patientId() != null) {
            audit(AuditAction.READ, LIST_RESOURCE_ID, effectiveFilter.patientId()); // Traces: FR15
        } else { // Traces: FR15 (staff list across patients: one READ per patient in the page)
            patientAccessGuard.recordListRead(RESOURCE_TYPE, QUERY_RESOURCE_ID,
                    page.getContent().stream().map(MedicalImage::getPatientId).toList());
        }
        return page;
    }

    @Override
    public MedicalImage getImage(UUID imageId) {
        MedicalImage image = imageRepository.findById(imageId)
                .orElseThrow(() -> new NotFoundException("Image " + imageId + " not found"));
        patientAccessGuard.checkAccess(image.getPatientId(), RESOURCE_TYPE, imageId.toString()); // Traces: FR4
        audit(AuditAction.READ, imageId.toString(), image.getPatientId()); // Traces: FR15
        return image;
    }

    @Override
    public ImageContent openContent(UUID imageId) {
        MedicalImage image = getImage(imageId);
        return new ImageContent(image, imageStorage.load(image.getStorageKey()));
    }

    private void requireActivePatient(long patientId) {
        PatientExistsResponse patient;
        try {
            patient = patientClient.exists(patientId);
        } catch (RestClientException clientFailure) {
            throw new DownstreamServiceException("patient-service could not check the patient; please retry",
                    clientFailure);
        }
        if (patient == null || !patient.active()) { // Traces: FR5 (patient must be active)
            throw new NotFoundException("Patient " + patientId + " not found or not active");
        }
    }

    private void storeFile(ImageUpload upload, MedicalImage image) {
        try (InputStream data = upload.content().getInputStream()) {
            imageStorage.store(image.getStorageKey(), data, upload.sizeBytes(), image.getContentType());
        } catch (IOException ioFailure) {
            throw new ImageStorageException("Image could not be stored", ioFailure);
        }
    }

    private void deleteFileQuietly(String storageKey) {
        try {
            imageStorage.delete(storageKey);
        } catch (RuntimeException deleteFailure) {
            log.warn("Orphan image file left key={} reason={}", storageKey, deleteFailure.getMessage());
        }
    }

    /** Keeps only the last path segment and printable characters; display only, never a path. */
    static String safeFilename(String originalFilename) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(originalFilename == null ? "" : originalFilename));
        if (name == null) {
            return null;
        }
        String printable = name.replaceAll("[\\p{Cntrl}\\\\/\"]", "_").trim();
        if (printable.isEmpty()) {
            return null;
        }
        return printable.length() > MAX_FILENAME_LENGTH ? printable.substring(0, MAX_FILENAME_LENGTH) : printable;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void audit(AuditAction action, String resourceId, Long patientId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        auditPublisher.publish(AuditEvent.create(caller == null ? null : caller.userId(),
                caller == null ? null : caller.role(), action, RESOURCE_TYPE, resourceId, patientId, SERVICE_NAME,
                AuditEvent.OUTCOME_SUCCESS));
    }
}
