/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : patient.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for patients, counts and the composed patient history.
 *  Design ref : TRD 7.4, 7.4.1 (PatientResponse, PatientHistoryResponse)
 *  Traces to  : FR1, FR2, FR11, FR12, FR13
 * ============================================================================
 */

import type { Address } from './common';

export type PatientStatus = 'ACTIVE' | 'INACTIVE';

export interface PatientResponse {
  id: number;
  fullName: string;
  address: Address;
  dateOfBirth: string;
  email: string;
  phone: string | null;
  nhsNumber: string | null;
  conditions: string[];
  status: PatientStatus;
  createdAt: string;
}

/** Fields an admin can change (`PUT /api/patients/{id}`). */
export interface UpdatePatientRequest {
  fullName: string;
  address: Address;
  dateOfBirth: string;
  email: string;
  phone: string | null;
  nhsNumber: string | null;
  conditions: string[];
}

/** Registration also creates the patient's login (`POST /api/patients`). */
export interface CreatePatientRequest extends UpdatePatientRequest {
  username: string;
  password: string;
}

export interface PatientCountResponse {
  activePatients: number;
}

/** Entry types produced by the history composition (tasks, reports, charges). */
export type HistoryEntryType =
  | 'IMAGE_UPLOAD'
  | 'IMAGE_REVIEW'
  | 'REPORT_CONFIRMATION'
  | 'CONSULTATION'
  | 'REPORT'
  | 'CHARGE';

export interface HistoryEntry {
  timestamp: string;
  type: HistoryEntryType;
  description: string;
  imageId: string | null;
  taskId: number | null;
  reportId: number | null;
  amount: number | null;
}

export interface PatientSummary {
  id: number;
  fullName: string;
  dateOfBirth: string;
  status: PatientStatus;
}

/** `GET /api/patients/{id}/history`. `partial` is true when a source was down. */
export interface PatientHistory {
  patient: PatientSummary;
  entries: HistoryEntry[];
  totalCost: number | null;
  partial: boolean;
  warnings: string[];
}

export type HistoryOrder = 'asc' | 'desc';
