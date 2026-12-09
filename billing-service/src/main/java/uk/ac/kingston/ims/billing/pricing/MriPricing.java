/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : MriPricing.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : MRI pricing: every base cost x 2.5.
 *  Design ref : TRD 7.9 (Strategy pattern), CWK1 Table 11
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.billing.domain.ImageModality;

import java.math.BigDecimal;

/** Concrete strategy for {@link ImageModality#MRI}. */
@Component
public class MriPricing extends ModalityPricingStrategy {

    /** MRI multiplier. */
    public static final BigDecimal MULTIPLIER = new BigDecimal("2.5");

    @Override
    public ImageModality modality() {
        return ImageModality.MRI;
    }

    @Override
    protected BigDecimal multiplier() {
        return MULTIPLIER;
    }
}
