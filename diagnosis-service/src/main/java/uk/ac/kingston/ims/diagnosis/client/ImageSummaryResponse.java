/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ImageSummaryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The fields of imaging-service's ImageResponse that this
 *               service reads. Other JSON fields are ignored, so imaging can
 *               add fields without breaking diagnosis (tolerant reader).
 *  Design ref : TRD 7.6, 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.client;

import java.util.UUID;

/**
 * @param id        image ID
 * @param patientId owner of the image
 * @param modality  MRI, CT or XRAY
 */
public record ImageSummaryResponse(UUID id, long patientId, String modality) {
}
