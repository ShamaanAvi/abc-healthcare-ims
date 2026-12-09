/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : DiseaseCategory.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Classification of an image by suspected disease, used to
 *               filter and group images.
 *  Design ref : CWK1 Fig. 3 (DiseaseCategory), TRD 7.6
 *  Traces to  : FR6, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.domain;

/** Disease classification of an image. */
public enum DiseaseCategory {
    LUNG_CANCER,
    BRAIN_CANCER,
    BREAST_CANCER,
    FRACTURE,
    OTHER
}
