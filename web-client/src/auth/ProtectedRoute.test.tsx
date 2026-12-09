/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : ProtectedRoute.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests for the route guard: no session goes to
 *               login, a wrong role goes to access denied, an allowed role sees
 *               the page.
 *  Design ref : TRD 12 (ProtectedRoute)
 *  Traces to  : FR4
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import { Route, Routes } from 'react-router';
import { describe, expect, it } from 'vitest';
import { ProtectedRoute } from './ProtectedRoute';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';

function routes() {
  return (
    <Routes>
      <Route path="/login" element={<p>login page</p>} />
      <Route path="/access-denied" element={<p>denied page</p>} />
      <Route element={<ProtectedRoute roles={['ADMIN']} />}>
        <Route path="/admin" element={<p>admin page</p>} />
      </Route>
    </Routes>
  );
}

describe('ProtectedRoute', () => {
  it('sends a visitor without a session to the login page', () => {
    renderWithProviders(routes(), '/admin');
    expect(screen.getByText('login page')).toBeInTheDocument();
  });

  it('sends a wrong role to access denied', () => {
    renderWithProviders(routes(), '/admin', sessionFor('PATIENT', 100000));
    expect(screen.getByText('denied page')).toBeInTheDocument();
  });

  it('shows the page to an allowed role', () => {
    renderWithProviders(routes(), '/admin', sessionFor('ADMIN'));
    expect(screen.getByText('admin page')).toBeInTheDocument();
  });
});
