/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : RadiologyUploadPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: required choices are checked before upload;
 *               wrong file type refused; a valid upload sends patient,
 *               modality and disease and offers the draft link.
 *  Design ref : TRD 12 (/radiology/upload), PRD 10 step 3
 *  Traces to  : FR5, FR6
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { uploadImage } from '../api/imagingApi';
import { searchPatients } from '../api/patientApi';
import { RadiologyUploadPage } from './RadiologyUploadPage';
import { page, patient } from '../test/fixtures';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';
import type { ImageResponse } from '../types/imaging';

vi.mock('../api/imagingApi', () => ({ uploadImage: vi.fn() }));
vi.mock('../api/patientApi', () => ({ searchPatients: vi.fn() }));

const IMAGE_ID = '0b8f3c1e-1111-4222-8333-944455556666';

function storedImage(): ImageResponse {
  return {
    id: IMAGE_ID,
    patientId: 100007,
    modality: 'CT',
    diseaseCategory: 'LUNG_CANCER',
    bodyPart: 'chest',
    originalFilename: 'scan.png',
    contentType: 'image/png',
    sizeBytes: 4,
    uploadedBy: 500001,
    uploadedAt: '2026-12-09T10:00:00Z',
    contentUrl: `/api/images/${IMAGE_ID}/content`,
  };
}

async function choosePatient(user: ReturnType<typeof userEvent.setup>) {
  vi.mocked(searchPatients).mockResolvedValue(page([patient(100007, 'Grace Hopper')]));
  await user.type(screen.getByLabelText('Patient name or ID'), 'Grace');
  await user.click(screen.getByRole('button', { name: 'Find' }));
  await user.click(await screen.findByRole('button', { name: /Grace Hopper/ }));
}

describe('RadiologyUploadPage', () => {
  it('asks for every required choice before uploading', async () => {
    vi.mocked(uploadImage).mockReset();
    const user = userEvent.setup();
    renderWithProviders(<RadiologyUploadPage />, '/radiology/upload', sessionFor('RADIOLOGIST', 500001));

    await user.click(screen.getByRole('button', { name: 'Upload and classify' }));

    expect(screen.getByText('Choose the patient.')).toBeInTheDocument();
    expect(screen.getByText('Choose an image file.')).toBeInTheDocument();
    expect(screen.getByText('Choose the modality.')).toBeInTheDocument();
    expect(screen.getByText('Choose the disease category.')).toBeInTheDocument();
    expect(uploadImage).not.toHaveBeenCalled();
  });

  it('refuses a file type the service does not accept', async () => {
    vi.mocked(uploadImage).mockReset();
    const user = userEvent.setup({ applyAccept: false });
    renderWithProviders(<RadiologyUploadPage />, '/radiology/upload', sessionFor('RADIOLOGIST', 500001));

    await user.upload(screen.getByLabelText(/Image file/), new File(['x'], 'notes.txt', { type: 'text/plain' }));
    await user.click(screen.getByRole('button', { name: 'Upload and classify' }));

    expect(screen.getByText('Choose a PNG, JPEG or DICOM (.dcm) file.')).toBeInTheDocument();
    expect(uploadImage).not.toHaveBeenCalled();
  });

  it('uploads a classified CT image and offers the report draft', async () => {
    vi.mocked(uploadImage).mockReset();
    vi.mocked(uploadImage).mockResolvedValue(storedImage());
    const user = userEvent.setup();
    renderWithProviders(<RadiologyUploadPage />, '/radiology/upload', sessionFor('RADIOLOGIST', 500001));

    await choosePatient(user);
    const file = new File([new Uint8Array([137, 80, 78, 71])], 'scan.png', { type: 'image/png' });
    await user.upload(screen.getByLabelText(/Image file/), file);
    await user.selectOptions(screen.getByLabelText(/Modality/), 'CT');
    await user.selectOptions(screen.getByLabelText(/Disease category/), 'LUNG_CANCER');
    await user.type(screen.getByLabelText(/Body part/), 'chest');
    await user.click(screen.getByRole('button', { name: 'Upload and classify' }));

    expect(uploadImage).toHaveBeenCalledWith(file, { patientId: 100007, modality: 'CT', diseaseCategory: 'LUNG_CANCER', bodyPart: 'chest' });
    expect(await screen.findByRole('link', { name: 'Draft report for this image' })).toHaveAttribute(
      'href',
      `/radiology/reports/new?imageId=${IMAGE_ID}`,
    );
  });

  it('does not offer the draft to an admin (radiologists draft reports)', async () => {
    vi.mocked(uploadImage).mockReset();
    vi.mocked(uploadImage).mockResolvedValue(storedImage());
    const user = userEvent.setup();
    renderWithProviders(<RadiologyUploadPage />, '/radiology/upload', sessionFor('ADMIN'));

    await choosePatient(user);
    await user.upload(screen.getByLabelText(/Image file/), new File(['x'], 'scan.jpg', { type: 'image/jpeg' }));
    await user.selectOptions(screen.getByLabelText(/Modality/), 'XRAY');
    await user.selectOptions(screen.getByLabelText(/Disease category/), 'FRACTURE');
    await user.click(screen.getByRole('button', { name: 'Upload and classify' }));

    expect(await screen.findByRole('link', { name: 'Open patient history' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Draft report for this image' })).toBeNull();
  });
});
