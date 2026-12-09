/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : ModalityPricingStrategy.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Abstract base of the modality strategies: price = tariff base
 *               cost x the modality's multiplier, rounded half-up to pence.
 *               Subclasses only supply the modality and the multiplier
 *               (template method).
 *  Design ref : CWK1 Fig. 3, TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import uk.ac.kingston.ims.billing.domain.Tariff;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Shared calculation for XRayPricing, CtPricing and MriPricing. */
public abstract class ModalityPricingStrategy implements PricingStrategy {

    /** Money has 2 decimal places. */
    protected static final int MONEY_SCALE = 2;

    /**
     * @return the factor applied to every base cost for this modality
     */
    protected abstract BigDecimal multiplier();

    @Override
    public BigDecimal calculate(TaskType taskType) {
        return Tariff.baseCost(taskType).multiply(multiplier()).setScale(MONEY_SCALE, RoundingMode.HALF_UP); // FR10
    }
}
