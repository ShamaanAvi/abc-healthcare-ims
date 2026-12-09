/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : staff.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for doctors and radiologists.
 *  Design ref : TRD 7.5 (StaffResponse, CreateStaffRequest)
 *  Traces to  : FR3, FR11
 * ============================================================================
 */

import type { Address } from './common';

export const STAFF_TYPES = ['DOCTOR', 'RADIOLOGIST'] as const;
export type StaffType = (typeof STAFF_TYPES)[number];

export interface StaffResponse {
  id: number;
  staffType: StaffType;
  fullName: string;
  address: Address | null;
  dateOfBirth: string | null;
  email: string;
  phone: string | null;
  registrationNumber: string;
  department: string | null;
  specialisation: string | null;
  canConfirmReports: boolean;
  status: 'ACTIVE' | 'INACTIVE';
  createdAt: string;
}

/** `POST /api/staff`; also creates the login. */
export interface CreateStaffRequest {
  staffType: StaffType;
  fullName: string;
  address: Address | null;
  dateOfBirth: string | null;
  email: string;
  phone: string | null;
  registrationNumber: string;
  department: string | null;
  specialisation: string | null;
  username: string;
  password: string;
}

export interface StaffCountResponse {
  doctors: number;
  radiologists: number;
  total: number;
}
