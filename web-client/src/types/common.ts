/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : common.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types shared by every API module: roles, the standard ApiError
 *               body and the paged list wrapper.
 *  Design ref : TRD 6 (roles), TRD 11 (ApiError), ims-common PageResponse
 *  Traces to  : FR4, FR13
 * ============================================================================
 */

/** The four roles carried in the JWT `role` claim (TRD 6). */
export const ROLES = ['ADMIN', 'DOCTOR', 'RADIOLOGIST', 'PATIENT'] as const;
export type Role = (typeof ROLES)[number];

/** Staff roles: may look up any patient (route /patients). */
export const STAFF_ROLES: readonly Role[] = ['ADMIN', 'DOCTOR', 'RADIOLOGIST'];

/** Standard error body returned by every service and the gateway (TRD 11). */
export interface ApiError {
  timestamp?: string;
  status: number;
  error: string;
  message: string;
  path?: string;
  correlationId?: string;
  fieldErrors?: Record<string, string>;
}

/** One page of a list endpoint (`PageResponse` in ims-common). */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Postal address, shared by patients and staff. */
export interface Address {
  line1: string;
  city: string;
  postcode: string;
  country: string;
}
