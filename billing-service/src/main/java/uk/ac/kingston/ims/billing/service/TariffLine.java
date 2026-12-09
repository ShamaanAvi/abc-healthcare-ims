/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : TariffLine.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : One row of the price list: a task type's base cost and what
 *               each modality's strategy charges for it.
 *  Design ref : CWK1 Table 11, TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.service;

import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.math.BigDecimal;
import java.util.Map;

/**
 * @param taskType          task type
 * @param baseCost          tariff base cost
 * @param priceByModality   strategy output per modality; empty for CONSULTATION (flat fee)
 */
public record TariffLine(TaskType taskType, BigDecimal baseCost, Map<ImageModality, BigDecimal> priceByModality) {
}
