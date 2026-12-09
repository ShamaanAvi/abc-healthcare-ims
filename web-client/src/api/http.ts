/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : http.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The one axios instance for the gateway: adds the JWT to every
 *               request, signs the user out on 401, and turns any failure into
 *               the standard ApiError shape for the UI.
 *  Design ref : TRD 12 (axios instance with JWT interceptor), TRD 11
 *  Traces to  : FR4, FR14
 * ============================================================================
 */

import axios, { AxiosError, type AxiosInstance } from 'axios';
import type { ApiError } from '../types/common';

/** Gateway base URL; baked in at build time (Dockerfile build arg). */
export const API_BASE: string = import.meta.env.VITE_API_BASE ?? 'http://localhost:8080';

/** Requests are cancelled after this long so the UI never hangs. */
const REQUEST_TIMEOUT_MS = 15_000;
const LOGIN_PATH = '/api/auth/login';

interface AuthHooks {
  getToken: () => string | null;
  onUnauthorized: () => void;
}

let authHooks: AuthHooks = { getToken: () => null, onUnauthorized: () => undefined };

/**
 * Connects the HTTP layer to the session without an import cycle;
 * called once by AuthProvider.
 */
export function configureAuth(hooks: AuthHooks): void {
  authHooks = hooks;
}

export const http: AxiosInstance = axios.create({ baseURL: API_BASE, timeout: REQUEST_TIMEOUT_MS });

http.interceptors.request.use((config) => {
  const token = authHooks.getToken();
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    // Traces: FR4 - an expired or rejected token ends the session (not for a failed login)
    if (error instanceof AxiosError && error.response?.status === 401 && error.config?.url !== LOGIN_PATH) {
      authHooks.onUnauthorized();
    }
    return Promise.reject(toApiError(error));
  },
);

/** A plain ApiError body (an Error object such as AxiosError also has status and message, so it is excluded). */
function isApiError(value: unknown): value is ApiError {
  if (typeof value !== 'object' || value === null || value instanceof Error) return false;
  const candidate = value as Partial<ApiError>;
  return typeof candidate.status === 'number' && typeof candidate.message === 'string';
}

/**
 * Normalises any thrown value into an ApiError.
 *
 * @param error what axios (or anything else) threw
 * @returns the server's ApiError body, or one built from the failure
 */
export function toApiError(error: unknown): ApiError {
  if (error instanceof AxiosError) {
    const body: unknown = error.response?.data;
    if (isApiError(body)) {
      return body;
    }
    if (error.response) {
      return { status: error.response.status, error: error.response.statusText, message: `Request failed (${error.response.status})` };
    }
    return { status: 0, error: 'Network Error', message: 'Cannot reach the server. Is the gateway running?' };
  }
  if (isApiError(error)) {
    return error; // already normalised (rejected by the interceptor)
  }
  return { status: 0, error: 'Error', message: error instanceof Error ? error.message : 'Unexpected error' };
}

/**
 * Text for a toast or banner: the server message plus any field errors.
 *
 * @param error the normalised error
 * @returns one readable line
 */
export function describeError(error: ApiError): string {
  const fields = error.fieldErrors ? Object.entries(error.fieldErrors).map(([field, msg]) => `${field}: ${msg}`) : [];
  return fields.length > 0 ? `${error.message} (${fields.join('; ')})` : error.message;
}
