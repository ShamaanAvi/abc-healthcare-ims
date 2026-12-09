/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : roles.test.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for the role rules: landing pages, nav links and
 *               the patient ownership check.
 *  Design ref : TRD 12, TRD 6
 *  Traces to  : FR4
 * ============================================================================
 */

import { describe, expect, it } from 'vitest';
import { canViewPatient, isStaff, landingPathFor, navItemsFor } from './roles';
import { sessionFor } from '../test/renderWithProviders';

describe('roles', () => {
  it('sends each role to its own landing page', () => {
    expect(landingPathFor(sessionFor('ADMIN'))).toBe('/admin');
    expect(landingPathFor(sessionFor('DOCTOR', 500000))).toBe('/doctor/pending');
    expect(landingPathFor(sessionFor('RADIOLOGIST', 500001))).toBe('/radiology/upload');
    expect(landingPathFor(sessionFor('PATIENT', 100000))).toBe('/me');
  });

  it('shows admin pages only to the admin', () => {
    const adminLinks = navItemsFor('ADMIN').map((item) => item.to);
    expect(adminLinks).toContain('/admin/audit');
    for (const role of ['DOCTOR', 'RADIOLOGIST', 'PATIENT'] as const) {
      expect(navItemsFor(role).some((item) => item.to.startsWith('/admin'))).toBe(false);
    }
    expect(navItemsFor('PATIENT')).toEqual([{ to: '/me', label: 'My history' }]);
  });

  it('lets staff view any patient but a patient only their own', () => {
    expect(isStaff('DOCTOR')).toBe(true);
    expect(isStaff('PATIENT')).toBe(false);
    expect(canViewPatient(sessionFor('DOCTOR', 500000), 100001)).toBe(true);
    expect(canViewPatient(sessionFor('PATIENT', 100000), 100000)).toBe(true);
    expect(canViewPatient(sessionFor('PATIENT', 100000), 100001)).toBe(false);
  });
});
