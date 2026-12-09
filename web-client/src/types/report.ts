/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : report.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for diagnostic reports.
 *  Design ref : CWK1 Fig. 3 (DiagnosticReport, ReportStatus), TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */

export type ReportStatus = 'DRAFT' | 'CONFIRMED';

export interface ReportResponse {
  id: number;
  patientId: number;
  imageId: string;
  modality: string;
  radiologistId: number;
  findings: string;
  diagnosis: string;
  status: ReportStatus;
  createdAt: string;
  updatedAt: string;
  confirmedBy: number | null;
  confirmedAt: string | null;
}

export interface ReportRequest {
  imageId: string;
  findings: string;
  diagnosis: string;
}
