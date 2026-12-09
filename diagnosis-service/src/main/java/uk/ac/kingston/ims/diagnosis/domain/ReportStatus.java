/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportStatus.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Life cycle of a diagnostic report: a radiologist's DRAFT
 *               becomes CONFIRMED once, by a doctor.
 *  Design ref : CWK1 Fig. 3 (ReportStatus), Fig. 5, TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.domain;

/** Report states; the only transition is DRAFT to CONFIRMED. */
public enum ReportStatus {
    DRAFT,
    CONFIRMED
}
