/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : authApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to auth-service through the gateway.
 *  Design ref : TRD 7.3
 *  Traces to  : FR4
 * ============================================================================
 */

import { http } from './http';
import type { LoginRequest, LoginResponse } from '../types/auth';

/** `POST /api/auth/login` (public). */
export async function login(request: LoginRequest): Promise<LoginResponse> {
  const { data } = await http.post<LoginResponse>('/api/auth/login', request);
  return data;
}
