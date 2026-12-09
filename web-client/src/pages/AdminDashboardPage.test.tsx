/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminDashboardPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: the stat cards show counts and the total
 *               cost; a failing service affects only its own cards.
 *  Design ref : TRD 12 (/admin)
 *  Traces to  : FR11
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { getBillingSummary } from '../api/billingApi';
import { countPatients } from '../api/patientApi';
import { countStaff } from '../api/staffApi';
import { AdminDashboardPage } from './AdminDashboardPage';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';

vi.mock('../api/patientApi', () => ({ countPatients: vi.fn() }));
vi.mock('../api/staffApi', () => ({ countStaff: vi.fn() }));
vi.mock('../api/billingApi', () => ({ getBillingSummary: vi.fn() }));

describe('AdminDashboardPage', () => {
  it('shows patients, staff, total cost and charges', async () => {
    vi.mocked(countPatients).mockResolvedValue({ activePatients: 3 });
    vi.mocked(countStaff).mockResolvedValue({ doctors: 1, radiologists: 1, total: 2 });
    vi.mocked(getBillingSummary).mockResolvedValue({ totalCost: 320, patientsBilled: 1, chargeCount: 5 });

    renderWithProviders(<AdminDashboardPage />, '/admin', sessionFor('ADMIN'));

    expect(await screen.findByText('£320.00')).toBeInTheDocument();
    expect(screen.getByText('3')).toBeInTheDocument();
    expect(screen.getByText('1 doctors, 1 radiologists')).toBeInTheDocument();
    expect(screen.getByText('5')).toBeInTheDocument();
  });

  it('keeps the other cards when billing is down', async () => {
    vi.mocked(countPatients).mockResolvedValue({ activePatients: 4 });
    vi.mocked(countStaff).mockResolvedValue({ doctors: 1, radiologists: 2, total: 3 });
    vi.mocked(getBillingSummary).mockRejectedValue({ status: 503, error: 'Service Unavailable', message: 'billing-service is not available' });

    renderWithProviders(<AdminDashboardPage />, '/admin', sessionFor('ADMIN'));

    expect(await screen.findByText('4')).toBeInTheDocument();
    expect(screen.getAllByText(/Unavailable: billing-service is not available/)).toHaveLength(2);
  });
});
