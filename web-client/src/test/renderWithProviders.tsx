/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : renderWithProviders.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Test helper: renders a tree with router, auth and toast
 *               providers and an optional signed-in session.
 *  Design ref : TRD 15
 *  Traces to  : NFR6
 * ============================================================================
 */

import { render, type RenderResult } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter } from 'react-router';
import { AuthProvider } from '../auth/AuthProvider';
import { saveSession } from '../auth/sessionStorage';
import { ToastProvider } from '../components/ToastProvider';
import type { Session } from '../types/auth';
import type { Role } from '../types/common';

/** A session that expires in one hour. */
export function sessionFor(role: Role, personId: number | null = null): Session {
  return {
    token: `test-token-${role.toLowerCase()}`,
    expiresAt: new Date(Date.now() + 60 * 60 * 1000).toISOString(),
    userId: 1,
    username: `test.${role.toLowerCase()}`,
    role,
    personId,
  };
}

/**
 * @param ui      element to render
 * @param path    starting URL
 * @param session signed-in user, or null for none
 */
export function renderWithProviders(ui: ReactElement, path = '/', session: Session | null = null): RenderResult {
  if (session) {
    saveSession(session);
  }
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <ToastProvider>{ui}</ToastProvider>
      </AuthProvider>
    </MemoryRouter>,
  );
}
