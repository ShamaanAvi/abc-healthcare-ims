/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : billing.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for charges, patient accounts and the cost summary.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */

export interface BillingSummaryResponse {
  totalCost: number;
  patientsBilled: number;
  chargeCount: number;
}
