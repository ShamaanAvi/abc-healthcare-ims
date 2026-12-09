/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : roles.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Role rules for the UI: each role's landing page and nav links
 *               (switch on the role), and who counts as staff. The server
 *               enforces the same rules; this only shapes the screens.
 *  Design ref : TRD 12 (role-aware nav bar), TRD 6, CWK1 Table 12
 *  Traces to  : FR4
 * ============================================================================
 */

import { STAFF_ROLES, type Role } from '../types/common';
import type { Session } from '../types/auth';

export interface NavItem {
  to: string;
  label: string;
}

/**
 * The page a user lands on after login.
 *
 * @param session the signed-in user
 * @returns a route path
 */
export function landingPathFor(session: Session): string {
  switch (session.role) {
    case 'ADMIN':
      return '/admin';
    case 'DOCTOR':
      return '/doctor/pending';
    case 'RADIOLOGIST':
      return '/radiology/upload';
    case 'PATIENT':
      return '/me';
  }
}

/**
 * Links shown in the nav bar for a role (selection by switch).
 *
 * @param role the user's role
 * @returns ordered nav items
 */
export function navItemsFor(role: Role): NavItem[] {
  switch (role) {
    case 'ADMIN':
      return [
        { to: '/admin', label: 'Dashboard' },
        { to: '/admin/patients', label: 'Patients' },
        { to: '/admin/staff', label: 'Staff' },
        { to: '/radiology/upload', label: 'Upload image' },
        { to: '/admin/audit', label: 'Audit log' },
      ];
    case 'DOCTOR':
      return [
        { to: '/doctor/pending', label: 'Pending reports' },
        { to: '/patients', label: 'Find patient' },
      ];
    case 'RADIOLOGIST':
      return [
        { to: '/radiology/upload', label: 'Upload image' },
        { to: '/patients', label: 'Find patient' },
      ];
    case 'PATIENT':
      return [{ to: '/me', label: 'My history' }];
  }
}

/** @returns true for ADMIN, DOCTOR and RADIOLOGIST */
export function isStaff(role: Role): boolean {
  return STAFF_ROLES.includes(role);
}

/**
 * Mirrors the server's ownership rule so the UI can explain a refusal early;
 * the server still decides (and audits) every request.
 *
 * @returns true if the user may open that patient's records
 */
export function canViewPatient(session: Session, patientId: number): boolean {
  return isStaff(session.role) || session.personId === patientId;
}
