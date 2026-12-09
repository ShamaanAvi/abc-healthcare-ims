/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : sessionStorage.test.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests: a stored session is reloaded; an expired or
 *               corrupt one is dropped.
 *  Design ref : TRD 6 (token expiry)
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */

import { describe, expect, it } from 'vitest';
import { isExpired, loadSession, saveSession } from './sessionStorage';
import { sessionFor } from '../test/renderWithProviders';

describe('sessionStorage', () => {
  it('reloads a valid session', () => {
    const session = sessionFor('ADMIN');
    saveSession(session);
    expect(loadSession()).toEqual(session);
  });

  it('drops an expired session', () => {
    const expired = { ...sessionFor('PATIENT', 100000), expiresAt: '2020-01-01T00:00:00Z' };
    expect(isExpired(expired)).toBe(true);
    saveSession(expired);
    expect(loadSession()).toBeNull();
    expect(window.sessionStorage.length).toBe(0);
  });

  it('drops a corrupt or unknown-role value', () => {
    window.sessionStorage.setItem('ims.session', '{not json');
    expect(loadSession()).toBeNull();
    window.sessionStorage.setItem('ims.session', JSON.stringify({ ...sessionFor('ADMIN'), role: 'ROOT' }));
    expect(loadSession()).toBeNull();
  });
});
