/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : TaskType.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Kinds of clinical workflow task. Each one is billed with its
 *               own base cost (billing-service Tariff).
 *  Design ref : CWK1 Fig. 3 (TaskType), TRD 7.7
 *  Traces to  : FR8, FR10, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.domain;

/** Task kinds; only CONSULTATION can be recorded manually (FR16). */
public enum TaskType {
    IMAGE_UPLOAD,
    IMAGE_REVIEW,
    REPORT_CONFIRMATION,
    CONSULTATION
}
