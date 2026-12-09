/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : fixtures.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Synthetic test data (no real people) shared by page tests.
 *  Design ref : TRD 15, CLAUDE.md (no real patient data)
 *  Traces to  : NFR6
 * ============================================================================
 */

import type { PageResponse } from '../types/common';
import type { PatientResponse } from '../types/patient';
import type { StaffResponse } from '../types/staff';

export function page<T>(content: T[]): PageResponse<T> {
  return { content, page: 0, size: content.length || 10, totalElements: content.length, totalPages: content.length ? 1 : 0 };
}

export function patient(id: number, fullName: string): PatientResponse {
  return {
    id,
    fullName,
    address: { line1: '1 Test Street', city: 'Kingston', postcode: 'KT1 1AA', country: 'United Kingdom' },
    dateOfBirth: '1980-05-01',
    email: `p${id}@example.com`,
    phone: null,
    nhsNumber: null,
    conditions: [],
    status: 'ACTIVE',
    createdAt: '2026-12-01T09:00:00Z',
  };
}

export function staffMember(id: number, staffType: StaffResponse['staffType'], fullName: string): StaffResponse {
  return {
    id,
    staffType,
    fullName,
    address: null,
    dateOfBirth: null,
    email: `s${id}@example.com`,
    phone: null,
    registrationNumber: `REG${id}`,
    department: 'Radiology',
    specialisation: null,
    canConfirmReports: staffType === 'DOCTOR',
    status: 'ACTIVE',
    createdAt: '2026-12-01T09:00:00Z',
  };
}
