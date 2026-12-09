/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Image metadata as returned by the imaging API. The storage
 *               key is internal and never returned; clients use contentUrl.
 *  Design ref : CWK1 Fig. 3 (MedicalImage), TRD 7.6
 *  Traces to  : FR5, FR6
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id               image ID
 * @param patientId        patient ID
 * @param modality         MRI, CT or XRAY
 * @param diseaseCategory  classification
 * @param bodyPart         body part, may be null
 * @param originalFilename uploaded file name, may be null
 * @param contentType      MIME type
 * @param sizeBytes        file size
 * @param uploadedBy       staff ID of the uploader
 * @param uploadedAt       upload time
 * @param contentUrl       path of the file through the gateway
 */
public record ImageResponse(UUID id, Long patientId, String modality, String diseaseCategory, String bodyPart,
                            String originalFilename, String contentType, long sizeBytes, Long uploadedBy,
                            Instant uploadedAt, String contentUrl) {
}
