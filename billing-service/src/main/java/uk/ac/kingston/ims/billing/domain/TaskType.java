/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : TaskType.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Billable task kinds. billing-service keeps its own copy of
 *               the workflow enum: services share the event contract (the
 *               names), not code.
 *  Design ref : CWK1 Fig. 3 (TaskType), TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

/** Task kinds, each with a base cost in {@link Tariff}. */
public enum TaskType {
    IMAGE_UPLOAD,
    IMAGE_REVIEW,
    REPORT_CONFIRMATION,
    CONSULTATION
}
