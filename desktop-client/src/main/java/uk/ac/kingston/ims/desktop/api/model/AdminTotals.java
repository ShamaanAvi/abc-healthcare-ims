/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : AdminTotals.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Admin dashboard figures: active patients and total cost.
 *  Design ref : TRD 7.4, 7.9
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.math.BigDecimal;

/**
 * Figures from GET /api/patients/count and GET /api/billing/summary (ADMIN only).
 *
 * @param activePatients number of active patients
 * @param totalCost      total charged across all patients
 */
public record AdminTotals(long activePatients, BigDecimal totalCost) {
}
