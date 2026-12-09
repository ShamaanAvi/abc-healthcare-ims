/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : PricingStrategy.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Strategy pattern: how to price a task. One implementation per
 *               modality plus one for tasks without a modality; the factory
 *               picks one at runtime (polymorphism).
 *  Design ref : CWK1 Fig. 3 (PricingStrategy), TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.math.BigDecimal;

/** Prices one task. */
public interface PricingStrategy {

    /**
     * @return the modality this strategy prices, or null for tasks without one
     */
    ImageModality modality();

    /**
     * @param taskType the task
     * @return its price in GBP, 2 decimal places
     */
    BigDecimal calculate(TaskType taskType);
}
