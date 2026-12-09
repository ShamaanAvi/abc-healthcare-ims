/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : patientApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to patient-service: CRUD, search, count, history.
 *  Design ref : TRD 7.4, 7.4.1
 *  Traces to  : FR1, FR2, FR11, FR12, FR13
 * ============================================================================
 */

import { http } from './http';
import type { PageResponse } from '../types/common';
import type {
  CreatePatientRequest,
  HistoryOrder,
  PatientCountResponse,
  PatientHistory,
  PatientResponse,
  UpdatePatientRequest,
} from '../types/patient';

const BASE = '/api/patients';

/** Active patients, newest first; `query` matches a name fragment or an exact ID. */
export async function searchPatients(query: string, page = 0, size = 20): Promise<PageResponse<PatientResponse>> {
  const params: Record<string, string | number> = { page, size, sort: 'createdAt,desc' };
  if (query.trim()) {
    params.q = query.trim();
  }
  const { data } = await http.get<PageResponse<PatientResponse>>(BASE, { params });
  return data;
}

export async function getPatient(id: number): Promise<PatientResponse> {
  const { data } = await http.get<PatientResponse>(`${BASE}/${id}`);
  return data;
}

export async function createPatient(request: CreatePatientRequest): Promise<PatientResponse> {
  const { data } = await http.post<PatientResponse>(BASE, request);
  return data;
}

export async function updatePatient(id: number, request: UpdatePatientRequest): Promise<PatientResponse> {
  const { data } = await http.put<PatientResponse>(`${BASE}/${id}`, request);
  return data;
}

/** Soft delete: the patient becomes INACTIVE and their login is disabled. */
export async function deletePatient(id: number): Promise<void> {
  await http.delete(`${BASE}/${id}`);
}

export async function countPatients(): Promise<PatientCountResponse> {
  const { data } = await http.get<PatientCountResponse>(`${BASE}/count`);
  return data;
}

/** Date-ordered history composed from workflow, diagnosis and billing. */
export async function getHistory(id: number, order: HistoryOrder): Promise<PatientHistory> {
  const { data } = await http.get<PatientHistory>(`${BASE}/${id}/history`, { params: { order } });
  return data;
}
