/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : PatientDetailPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: history shown in server order with charges
 *               and total; order toggle asks the server again; partial result
 *               warns; 403 shows access denied; radiologist gets a draft link
 *               only for an image without a report.
 *  Design ref : TRD 12 (/patients/:id), PRD 10 steps 4 and 7
 *  Traces to  : FR4, FR12
 * ============================================================================
 */

import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { getHistory } from '../api/patientApi';
import { PatientDetailPage } from './PatientDetailPage';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';
import type { PatientHistory } from '../types/patient';
import type { Session } from '../types/auth';

vi.mock('../api/patientApi', () => ({ getHistory: vi.fn() }));
vi.mock('../api/imagingApi', () => ({ getImage: vi.fn(), fetchImageBlob: vi.fn() }));

const CT_IMAGE = '00000000-0000-4000-8000-000000000102';
const NEW_IMAGE = '00000000-0000-4000-8000-0000000009ff';

function history(overrides: Partial<PatientHistory> = {}): PatientHistory {
  return {
    patient: { id: 100000, fullName: 'Paul Demo-Patient', dateOfBirth: '1980-04-12', status: 'ACTIVE' },
    entries: [
      { timestamp: '2026-12-03T09:00:00Z', type: 'IMAGE_UPLOAD', description: 'MRI image uploaded', imageId: NEW_IMAGE, taskId: 6, reportId: null, amount: 50 },
      { timestamp: '2026-12-02T13:00:00Z', type: 'IMAGE_REVIEW', description: 'CT image reviewed, report 2 drafted', imageId: CT_IMAGE, taskId: 5, reportId: 2, amount: 144 },
      { timestamp: '2026-12-02T10:30:00Z', type: 'IMAGE_UPLOAD', description: 'CT image uploaded', imageId: CT_IMAGE, taskId: 4, reportId: null, amount: 36 },
    ],
    totalCost: 230,
    partial: false,
    warnings: [],
    ...overrides,
  };
}

function renderAt(path: string, session: Session) {
  return renderWithProviders(
    <Routes>
      <Route path="/patients/:id" element={<PatientDetailPage />} />
    </Routes>,
    path,
    session,
  );
}

describe('PatientDetailPage', () => {
  it('shows the timeline in server order with charges and the total', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue(history());
    renderAt('/patients/100000', sessionFor('DOCTOR', 500000));

    expect(await screen.findByRole('heading', { name: 'Paul Demo-Patient' })).toBeInTheDocument();
    const items = within(screen.getByRole('list')).getAllByRole('listitem');
    expect(items.map((item) => item.textContent)).toEqual([
      expect.stringContaining('MRI image uploaded'),
      expect.stringContaining('CT image reviewed'),
      expect.stringContaining('CT image uploaded'),
    ]);
    expect(items[1]).toHaveTextContent('£144.00');
    expect(screen.getByText('£230.00')).toBeInTheDocument();
    expect(getHistory).toHaveBeenCalledWith(100000, 'desc');
  });

  it('asks the server for oldest first when the order is switched', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue(history());
    renderAt('/patients/100000', sessionFor('PATIENT', 100000));
    await screen.findByText('£230.00');

    await userEvent.click(screen.getByRole('button', { name: 'Oldest first' }));

    expect(getHistory).toHaveBeenLastCalledWith(100000, 'asc');
    expect(screen.getByRole('button', { name: 'Oldest first' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('warns when billing was unavailable', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue(
      history({ partial: true, totalCost: null, warnings: ['billing-service is unavailable; charges and total are not shown'] }),
    );
    renderAt('/patients/100000', sessionFor('DOCTOR', 500000));

    expect(await screen.findByText('Some information is missing right now.')).toBeInTheDocument();
    expect(screen.getByText(/billing-service is unavailable/)).toBeInTheDocument();
    expect(screen.getByText('Not available')).toBeInTheDocument();
  });

  it('shows access denied when the server refuses (another patient)', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockImplementation(() =>
      Promise.reject({ status: 403, error: 'Forbidden', message: 'You may only access your own records' }),
    );
    renderAt('/patients/100001', sessionFor('PATIENT', 100000));

    expect(await screen.findByRole('heading', { name: 'Access denied' })).toBeInTheDocument();
    expect(getHistory).toHaveBeenCalledWith(100001, 'desc'); // the server is still asked, so it can audit
  });

  it('offers the radiologist a draft link only for an image without a report', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue(history());
    renderAt('/patients/100000', sessionFor('RADIOLOGIST', 500001));
    await screen.findByText('£230.00');

    const links = screen.getAllByRole('link', { name: 'Draft report' });
    expect(links).toHaveLength(1);
    expect(links[0]).toHaveAttribute('href', `/radiology/reports/new?imageId=${NEW_IMAGE}`);
  });

  it('does not offer draft links to a doctor', async () => {
    vi.mocked(getHistory).mockReset();
    vi.mocked(getHistory).mockResolvedValue(history());
    renderAt('/patients/100000', sessionFor('DOCTOR', 500000));
    await screen.findByText('£230.00');
    expect(screen.queryByRole('link', { name: 'Draft report' })).toBeNull();
    expect(screen.getAllByRole('button', { name: 'View image' })).toHaveLength(2);
  });
});
