/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : reportApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to diagnosis-service: draft, confirm, list, pending.
 *  Design ref : TRD 7.8, CWK1 Fig. 5 (report sequence)
 *  Traces to  : FR8, FR9
 * ============================================================================
 */

import { http } from './http';
import type { ReportRequest, ReportResponse } from '../types/report';

const BASE = '/api/reports';

/** Radiologist drafts a report for an image (status DRAFT). */
export async function draftReport(request: ReportRequest): Promise<ReportResponse> {
  const { data } = await http.post<ReportResponse>(BASE, request);
  return data;
}

/** Doctor confirms; a second confirmation is rejected with 409. */
export async function confirmReport(id: number): Promise<ReportResponse> {
  const { data } = await http.put<ReportResponse>(`${BASE}/${id}/confirm`);
  return data;
}

export async function getReport(id: number): Promise<ReportResponse> {
  const { data } = await http.get<ReportResponse>(`${BASE}/${id}`);
  return data;
}

/** Draft reports waiting for a doctor, oldest first. */
export async function listPendingReports(): Promise<ReportResponse[]> {
  const { data } = await http.get<ReportResponse[]>(`${BASE}/pending`);
  return data;
}

export async function listReportsForPatient(patientId: number): Promise<ReportResponse[]> {
  const { data } = await http.get<ReportResponse[]>(BASE, { params: { patientId } });
  return data;
}
