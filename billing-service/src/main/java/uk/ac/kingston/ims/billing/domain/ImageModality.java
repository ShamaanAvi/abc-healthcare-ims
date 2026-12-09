/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : ImageModality.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Imaging modalities, which select the pricing strategy.
 *               billing-service keeps its own copy (shared contract, not
 *               shared code).
 *  Design ref : CWK1 Fig. 3 (ImageModality), TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

/** Modalities, each priced by one {@code ModalityPricingStrategy}. */
public enum ImageModality {
    MRI,
    CT,
    XRAY
}
