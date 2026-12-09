/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageUpload.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Service-layer description of one upload: the file (as a
 *               re-readable InputStreamSource, so the service layer does not
 *               depend on Spring MVC's MultipartFile) and its classification.
 *  Design ref : TRD 7.6
 *  Traces to  : FR5, FR6
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.springframework.core.io.InputStreamSource;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;

/**
 * @param content          the file; each {@code getInputStream()} call starts from the beginning
 * @param originalFilename name sent by the client (display only)
 * @param contentType      MIME type sent by the client (verified against the file's bytes)
 * @param sizeBytes        file size
 * @param patientId        patient the image belongs to
 * @param modality         MRI, CT or XRAY
 * @param diseaseCategory  classification
 * @param bodyPart         body part, optional
 */
public record ImageUpload(InputStreamSource content, String originalFilename, String contentType, long sizeBytes,
                          long patientId, ImageModality modality, DiseaseCategory diseaseCategory,
                          String bodyPart) {
}
