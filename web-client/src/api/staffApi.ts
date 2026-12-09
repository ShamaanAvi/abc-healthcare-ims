/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : staffApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to staff-service.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */

import { http } from './http';
import type { PageResponse } from '../types/common';
import type { CreateStaffRequest, StaffCountResponse, StaffResponse, StaffType } from '../types/staff';

const BASE = '/api/staff';

export async function listStaff(type: StaffType | '', page = 0, size = 50): Promise<PageResponse<StaffResponse>> {
  const params: Record<string, string | number> = { page, size };
  if (type) {
    params.type = type;
  }
  const { data } = await http.get<PageResponse<StaffResponse>>(BASE, { params });
  return data;
}

export async function createStaff(request: CreateStaffRequest): Promise<StaffResponse> {
  const { data } = await http.post<StaffResponse>(BASE, request);
  return data;
}

/** Soft delete: the member becomes INACTIVE and their login is disabled. */
export async function deleteStaff(id: number): Promise<void> {
  await http.delete(`${BASE}/${id}`);
}

export async function countStaff(): Promise<StaffCountResponse> {
  const { data } = await http.get<StaffCountResponse>(`${BASE}/count`);
  return data;
}
