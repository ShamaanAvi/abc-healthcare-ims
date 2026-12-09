/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Optional filters of the image list; null means "any".
 *  Design ref : TRD 7.6 (GET /api/images)
 *  Traces to  : FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;

import java.time.Instant;

/**
 * @param patientId       patient ID
 * @param modality        modality
 * @param diseaseCategory disease category
 * @param from            uploaded at or after
 * @param toExclusive     uploaded before
 */
public record ImageFilter(Long patientId, ImageModality modality, DiseaseCategory diseaseCategory, Instant from,
                          Instant toExclusive) {

    /**
     * @param ownPatientId the only patient ID a PATIENT caller may see
     * @return the same filter restricted to that patient
     */
    public ImageFilter forPatient(long ownPatientId) {
        return new ImageFilter(ownPatientId, modality, diseaseCategory, from, toExclusive);
    }
}
