/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : auditApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to audit-service.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */

import { http } from './http';
import type { PageResponse } from '../types/common';
import type { AuditFilters, AuditRecordResponse } from '../types/audit';

/** `GET /api/audit`, newest first (ADMIN). Empty filters are left out. */
export async function searchAudit(filters: AuditFilters, page = 0, size = 50): Promise<PageResponse<AuditRecordResponse>> {
  const params: Record<string, string | number> = { page, size };
  if (filters.patientId.trim()) params.patientId = filters.patientId.trim();
  if (filters.action) params.action = filters.action;
  if (filters.from) params.from = filters.from;
  if (filters.to) params.to = filters.to;
  const { data } = await http.get<PageResponse<AuditRecordResponse>>('/api/audit', { params });
  return data;
}
