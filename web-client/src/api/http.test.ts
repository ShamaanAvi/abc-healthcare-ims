/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : http.test.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for error normalisation (server ApiError bodies are
 *               kept, network failures get a readable message) and session
 *               handling: a 401 ends the session, a failed login or 503 does not.
 *  Design ref : TRD 11 (ApiError)
 *  Traces to  : NFR-Q2, FR4 (R02 revocation)
 * ============================================================================
 */

import { AxiosError, AxiosHeaders, type AxiosAdapter, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios';
import { describe, expect, it, vi } from 'vitest';
import { configureAuth, describeError, http, toApiError } from './http';
import type { ApiError } from '../types/common';

function axiosErrorWith(status: number, data: unknown): AxiosError {
  const config = { headers: new AxiosHeaders() };
  const response = { status, statusText: 'Status', data, headers: {}, config } as AxiosResponse;
  return new AxiosError('failed', 'ERR_BAD_REQUEST', config, null, response);
}

describe('toApiError', () => {
  it('keeps the server ApiError body', () => {
    const body: ApiError = { status: 409, error: 'Conflict', message: 'Report already confirmed', correlationId: 'abc' };
    expect(toApiError(axiosErrorWith(409, body))).toEqual(body);
  });

  it('builds an error when the body is not an ApiError', () => {
    expect(toApiError(axiosErrorWith(502, '<html>')).status).toBe(502);
  });

  it('explains a network failure', () => {
    const error = toApiError(new AxiosError('Network Error', 'ERR_NETWORK'));
    expect(error.status).toBe(0);
    expect(error.message).toMatch(/cannot reach the server/i);
  });

  it('lists field errors after the message', () => {
    const error: ApiError = { status: 400, error: 'Bad Request', message: 'Validation failed', fieldErrors: { email: 'must be valid' } };
    expect(describeError(error)).toBe('Validation failed (email: must be valid)');
  });
});

/** An axios adapter that answers every request with the given status. */
function answerWith(status: number, data: unknown): AxiosAdapter {
  return (config: InternalAxiosRequestConfig) => {
    const response = { status, statusText: 'Status', data, headers: {}, config } as AxiosResponse;
    return Promise.reject(new AxiosError('failed', 'ERR_BAD_REQUEST', config, null, response));
  };
}

describe('session handling (R02)', () => {
  it('ends the session when a token is rejected or revoked (401)', async () => {
    const onUnauthorized = vi.fn();
    configureAuth({ getToken: () => 'revoked-token', onUnauthorized });
    const body: ApiError = { status: 401, error: 'Unauthorized', message: 'Token has been revoked' };

    await expect(http.get('/api/patients/100000', { adapter: answerWith(401, body) })).rejects.toEqual(body);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });

  it('keeps the session when only the login itself fails', async () => {
    const onUnauthorized = vi.fn();
    configureAuth({ getToken: () => null, onUnauthorized });
    const body: ApiError = { status: 401, error: 'Unauthorized', message: 'Invalid username or password' };

    await expect(http.post('/api/auth/login', {}, { adapter: answerWith(401, body) })).rejects.toEqual(body);
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('keeps the session when sign-in status is temporarily unknown (503)', async () => {
    const onUnauthorized = vi.fn();
    configureAuth({ getToken: () => 'valid-token', onUnauthorized });
    const body: ApiError = { status: 503, error: 'Service Unavailable', message: 'Sign-in status cannot be checked right now, please retry shortly' };

    await expect(http.get('/api/patients/100000', { adapter: answerWith(503, body) })).rejects.toEqual(body);
    expect(onUnauthorized).not.toHaveBeenCalled();
  });
});
