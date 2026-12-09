/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageModality.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Imaging techniques supported by the system. The modality
 *               later selects the billing strategy (FR10).
 *  Design ref : CWK1 Fig. 3 (ImageModality), TRD 7.6
 *  Traces to  : FR5, FR6, FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.domain;

/** MRI, CT or X-ray. */
public enum ImageModality {
    MRI,
    CT,
    XRAY
}
