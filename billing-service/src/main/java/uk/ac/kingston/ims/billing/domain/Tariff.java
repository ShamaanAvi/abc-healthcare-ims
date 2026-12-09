/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : Tariff.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Base cost of each task type in GBP, before the modality
 *               multiplier. One place for every price constant.
 *  Design ref : CWK1 Table 11 (tariff), TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

import java.math.BigDecimal;

/** Base costs (GBP, 2 decimal places). */
public final class Tariff {

    /** Base cost of storing and classifying an image. */
    public static final BigDecimal IMAGE_UPLOAD = new BigDecimal("20.00");
    /** Base cost of a radiologist's review (report draft). */
    public static final BigDecimal IMAGE_REVIEW = new BigDecimal("80.00");
    /** Base cost of a doctor's report confirmation. */
    public static final BigDecimal REPORT_CONFIRMATION = new BigDecimal("40.00");
    /** Flat cost of a consultation (no modality). */
    public static final BigDecimal CONSULTATION = new BigDecimal("60.00");

    private Tariff() {
        // constants only
    }

    /**
     * @param taskType the task
     * @return its base cost
     */
    public static BigDecimal baseCost(TaskType taskType) {
        return switch (taskType) {
            case IMAGE_UPLOAD -> IMAGE_UPLOAD;
            case IMAGE_REVIEW -> IMAGE_REVIEW;
            case REPORT_CONFIRMATION -> REPORT_CONFIRMATION;
            case CONSULTATION -> CONSULTATION;
        };
    }
}
