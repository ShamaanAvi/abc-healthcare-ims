/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business interface of the imaging service (CWK1 IImagingAPI):
 *               upload, list, read metadata and open image content.
 *  Design ref : CWK1 Fig. 2 (IImagingAPI), Fig. 4, TRD 7.6
 *  Traces to  : FR5, FR6, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;

import java.util.UUID;

/** Program to this interface; {@link ImageServiceImpl} is the implementation. */
public interface ImageService {

    /**
     * Validates the file, checks the patient is active, stores the file, saves
     * the metadata and publishes {@code ImageUploadedEvent}.
     *
     * @param upload file and classification
     * @return the saved metadata
     * @throws uk.ac.kingston.ims.common.error.ValidationException         bad file (400)
     * @throws uk.ac.kingston.ims.common.error.NotFoundException           no active patient (404)
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException patient-service unavailable (502)
     */
    MedicalImage upload(ImageUpload upload);

    /**
     * Lists images; a PATIENT caller only ever sees their own.
     *
     * @param filter   optional filters
     * @param pageable page, size and sort
     * @return one page of metadata
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException if a patient filters on another patient (403)
     */
    Page<MedicalImage> listImages(ImageFilter filter, Pageable pageable);

    /**
     * @param imageId image ID
     * @return the metadata
     * @throws uk.ac.kingston.ims.common.error.NotFoundException  unknown ID (404)
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException another patient's image (403, audited)
     */
    MedicalImage getImage(UUID imageId);

    /**
     * Same access rules as {@link #getImage(UUID)}.
     *
     * @param imageId image ID
     * @return metadata plus an open stream of the file (caller closes it)
     */
    ImageContent openContent(UUID imageId);
}
