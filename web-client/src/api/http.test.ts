/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : http.test.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for error normalisation: server ApiError bodies are
 *               kept, network failures get a readable message.
 *  Design ref : TRD 11 (ApiError)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios';
import { describe, expect, it } from 'vitest';
import { describeError, toApiError } from './http';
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
