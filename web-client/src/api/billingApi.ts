/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : billingApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to billing-service.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */

import { http } from './http';
import type { BillingSummaryResponse } from '../types/billing';

/** Total cost over all patients (ADMIN). */
export async function getBillingSummary(): Promise<BillingSummaryResponse> {
  const { data } = await http.get<BillingSummaryResponse>('/api/billing/summary');
  return data;
}
