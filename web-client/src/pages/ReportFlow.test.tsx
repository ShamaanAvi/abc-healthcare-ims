/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : ReportFlow.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests for the report flow: the radiologist drafts a
 *               report for an image and lands on the patient's history; the
 *               doctor confirms it, and confirming again shows the 409
 *               message instead of an error.
 *  Design ref : TRD 12 (/radiology/reports/new, /doctor/pending), PRD 10 steps 3 and 4
 *  Traces to  : FR8, FR9
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { getImage } from '../api/imagingApi';
import { confirmReport, draftReport, listPendingReports } from '../api/reportApi';
import { DoctorPendingPage } from './DoctorPendingPage';
import { ReportDraftPage } from './ReportDraftPage';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';
import type { ReportResponse } from '../types/report';

vi.mock('../api/imagingApi', () => ({ getImage: vi.fn() }));
vi.mock('../api/reportApi', () => ({ draftReport: vi.fn(), confirmReport: vi.fn(), listPendingReports: vi.fn() }));

const IMAGE_ID = '0b8f3c1e-1111-4222-8333-944455556666';

function report(status: ReportResponse['status']): ReportResponse {
  return {
    id: 7,
    patientId: 100007,
    imageId: IMAGE_ID,
    modality: 'CT',
    radiologistId: 500001,
    findings: 'Synthetic finding: 8 mm nodule in the right upper lobe.',
    diagnosis: 'Synthetic: suspected early lung cancer.',
    status,
    createdAt: '2026-12-09T10:05:00Z',
    updatedAt: '2026-12-09T10:05:00Z',
    confirmedBy: status === 'CONFIRMED' ? 500000 : null,
    confirmedAt: status === 'CONFIRMED' ? '2026-12-09T11:00:00Z' : null,
  };
}

describe('report flow', () => {
  it('radiologist drafts a report and opens the patient history', async () => {
    vi.mocked(getImage).mockReset();
    vi.mocked(getImage).mockResolvedValue({
      id: IMAGE_ID,
      patientId: 100007,
      modality: 'CT',
      diseaseCategory: 'LUNG_CANCER',
      bodyPart: null,
      originalFilename: 'scan.png',
      contentType: 'image/png',
      sizeBytes: 4,
      uploadedBy: 500001,
      uploadedAt: '2026-12-09T10:00:00Z',
      contentUrl: '',
    });
    vi.mocked(draftReport).mockReset();
    vi.mocked(draftReport).mockResolvedValue(report('DRAFT'));
    const user = userEvent.setup();
    renderWithProviders(
      <Routes>
        <Route path="/radiology/reports/new" element={<ReportDraftPage />} />
        <Route path="/patients/:id" element={<p>history page</p>} />
      </Routes>,
      `/radiology/reports/new?imageId=${IMAGE_ID}`,
      sessionFor('RADIOLOGIST', 500001),
    );

    expect(await screen.findByText(/Lung cancer/)).toBeInTheDocument();
    await user.type(screen.getByLabelText(/Findings/), 'Synthetic finding: 8 mm nodule.');
    await user.type(screen.getByLabelText(/^Diagnosis/), 'Synthetic: suspected early lung cancer.');
    await user.click(screen.getByRole('button', { name: 'Save draft report' }));

    expect(draftReport).toHaveBeenCalledWith({
      imageId: IMAGE_ID,
      findings: 'Synthetic finding: 8 mm nodule.',
      diagnosis: 'Synthetic: suspected early lung cancer.',
    });
    expect(await screen.findByText('history page')).toBeInTheDocument();
  });

  it('doctor confirms, and confirming again shows the 409 message', async () => {
    vi.mocked(listPendingReports).mockReset();
    vi.mocked(listPendingReports).mockResolvedValue([report('DRAFT')]);
    vi.mocked(confirmReport).mockReset();
    vi.mocked(confirmReport)
      .mockResolvedValueOnce(report('CONFIRMED'))
      .mockImplementationOnce(() => Promise.reject({ status: 409, error: 'Conflict', message: 'Report already confirmed' }));
    const user = userEvent.setup();
    renderWithProviders(<DoctorPendingPage />, '/doctor/pending', sessionFor('DOCTOR', 500000));

    await user.click(await screen.findByRole('button', { name: 'Confirm report' }));
    expect(await screen.findByText(/^Confirmed /)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Confirm again' }));
    expect(
      await screen.findAllByText('Report 7 is already confirmed, so it was not confirmed again (server: Report already confirmed).'),
    ).not.toHaveLength(0);
    expect(confirmReport).toHaveBeenCalledTimes(2);
  });
});
