/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : auth.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for login and the signed-in session.
 *  Design ref : TRD 7.3 (LoginRequest, LoginResponse)
 *  Traces to  : FR4
 * ============================================================================
 */

import type { Role } from './common';

export interface LoginRequest {
  username: string;
  password: string;
}

/** Body of `POST /api/auth/login`. */
export interface LoginResponse {
  token: string;
  expiresAt: string;
  userId: number;
  username: string;
  role: Role;
  /** Patient or staff ID linked to the login; null for admin. */
  personId: number | null;
}

/** What the client keeps after login (same fields as the login response). */
export type Session = LoginResponse;
