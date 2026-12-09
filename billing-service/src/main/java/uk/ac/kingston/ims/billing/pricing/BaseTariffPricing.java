/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BaseTariffPricing.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Strategy for tasks without a modality (consultations): the
 *               tariff base cost, unchanged.
 *  Design ref : TRD 7.9 (Strategy pattern), CWK1 Table 11
 *  Traces to  : FR10, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.Tariff;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.math.BigDecimal;

/** Concrete strategy with no modality. */
@Component
public class BaseTariffPricing implements PricingStrategy {

    /** @return null: this strategy is not tied to a modality */
    @Override
    public ImageModality modality() {
        return null;
    }

    @Override
    public BigDecimal calculate(TaskType taskType) {
        return Tariff.baseCost(taskType);
    }
}
