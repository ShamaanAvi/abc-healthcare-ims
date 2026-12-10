/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : App.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Routing tests over the whole route table: login when signed
 *               out, landing page per role, /me opens the patient's own
 *               history, a wrong role gets the access-denied page.
 *  Design ref : TRD 12 (route table)
 *  Traces to  : FR4, FR12
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { getHistory, searchPatients } from './api/patientApi';
import { listPendingReports } from './api/reportApi';
import { renderWithProviders, sessionFor } from './test/renderWithProviders';

vi.mock('./api/patientApi', () => ({ getHistory: vi.fn(), searchPatients: vi.fn(), countPatients: vi.fn() }));
vi.mock('./api/reportApi', () => ({ listPendingReports: vi.fn() }));

describe('App routes', () => {
  it('sends a signed-out visitor to the login page', () => {
    renderWithProviders(<App />, '/admin/audit');
    expect(screen.getByRole('button', { name: 'Sign in' })).toBeInTheDocument();
  });

  it('opens the doctor landing page (patient lookup) from /', async () => {
    vi.mocked(searchPatients).mockReset();
    vi.mocked(searchPatients).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
    renderWithProviders(<App />, '/', sessionFor('DOCTOR', 500000));
    expect(await screen.findByRole('heading', { name: 'Find patient' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Pending reports' })).toBeInTheDocument();
  });

  it('opens the pending-reports page for a doctor', async () => {
    vi.mocked(listPendingReports).mockReset();
    vi.mocked(listPendingReports).mockResolvedValue([]);
    renderWithProviders(<App />, '/doctor/pending', sessionFor('DOCTOR', 500000));
    expect(await screen.findByRole('heading', { name: 'Reports waiting for confirmation' })).toBeInTheDocument();
  });

  it('takes a patient from /me to their own history', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue({
      patient: { id: 100000, fullName: 'Paul Demo-Patient', dateOfBirth: '1980-04-12', status: 'ACTIVE' },
      entries: [],
      totalCost: 0,
      partial: false,
      warnings: [],
    });
    renderWithProviders(<App />, '/me', sessionFor('PATIENT', 100000));
    expect(await screen.findByRole('heading', { name: 'Paul Demo-Patient' })).toBeInTheDocument();
    expect(getHistory).toHaveBeenCalledWith(100000, 'desc');
  });

  it('shows access denied when a patient opens an admin page', () => {
    renderWithProviders(<App />, '/admin', sessionFor('PATIENT', 100000));
    expect(screen.getByRole('heading', { name: 'Access denied' })).toBeInTheDocument();
    expect(screen.queryByText('This attempt has been recorded.')).toBeNull();
  });
});
