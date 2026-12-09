/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : TariffLineResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one price-list row: base cost and the price
 *               each modality strategy produces.
 *  Design ref : CWK1 Table 11, TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import java.math.BigDecimal;
import java.util.Map;

/**
 * @param taskType        task type
 * @param baseCost        tariff base cost (GBP)
 * @param priceByModality modality name to price; empty for CONSULTATION (flat fee)
 */
public record TariffLineResponse(String taskType, BigDecimal baseCost, Map<String, BigDecimal> priceByModality) {
}
