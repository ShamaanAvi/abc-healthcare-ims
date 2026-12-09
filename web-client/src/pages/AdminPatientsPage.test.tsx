/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminPatientsPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: list, register through the modal (ID shown
 *               in a toast), server conflict kept in the form, delete after
 *               confirmation.
 *  Design ref : TRD 12 (/admin/patients), PRD 10 step 2
 *  Traces to  : FR1, FR2, FR13
 * ============================================================================
 */

import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { createPatient, deletePatient, searchPatients } from '../api/patientApi';
import { AdminPatientsPage } from './AdminPatientsPage';
import { page, patient } from '../test/fixtures';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';

vi.mock('../api/patientApi', () => ({
  searchPatients: vi.fn(),
  createPatient: vi.fn(),
  updatePatient: vi.fn(),
  deletePatient: vi.fn(),
}));

async function fillRegistration() {
  const user = userEvent.setup();
  await user.click(screen.getByRole('button', { name: 'Register patient' }));
  const dialog = screen.getByRole('dialog', { name: 'Register patient' });
  const form = within(dialog);
  await user.type(form.getByLabelText(/Full name/), 'Grace Hopper');
  await user.type(form.getByLabelText(/Date of birth/), '1906-12-09');
  await user.type(form.getByLabelText(/Email/), 'grace@example.com');
  await user.type(form.getByLabelText(/Address line/), '1 Navy Way');
  await user.type(form.getByLabelText(/City/), 'Kingston');
  await user.type(form.getByLabelText(/Postcode/), 'KT1 2EE');
  await user.type(form.getByLabelText(/Known conditions/), 'Asthma\nHypertension');
  await user.type(form.getByLabelText(/Username/), 'grace.hopper');
  await user.type(form.getByLabelText(/Initial password/), 'Grace@1234');
  return { user, form };
}

describe('AdminPatientsPage', () => {
  it('lists active patients', async () => {
    vi.mocked(searchPatients).mockReset();
    vi.mocked(searchPatients).mockResolvedValue(page([patient(100000, 'Paul Patient')]));
    renderWithProviders(<AdminPatientsPage />, '/admin/patients', sessionFor('ADMIN'));
    expect(await screen.findByText('Paul Patient')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'History' })).toHaveAttribute('href', '/patients/100000');
  });

  it('registers a patient and shows the new ID', async () => {
    vi.mocked(searchPatients).mockReset();
    vi.mocked(searchPatients).mockResolvedValue(page([]));
    vi.mocked(createPatient).mockReset();
    vi.mocked(createPatient).mockResolvedValue(patient(100007, 'Grace Hopper'));
    renderWithProviders(<AdminPatientsPage />, '/admin/patients', sessionFor('ADMIN'));
    await screen.findByText('No active patients match.');

    const { user, form } = await fillRegistration();
    await user.click(form.getByRole('button', { name: 'Register patient' }));

    expect(await screen.findByText('Registered Grace Hopper with patient ID 100007.')).toBeInTheDocument();
    expect(createPatient).toHaveBeenCalledWith(
      expect.objectContaining({
        fullName: 'Grace Hopper',
        username: 'grace.hopper',
        conditions: ['Asthma', 'Hypertension'],
        address: expect.objectContaining({ city: 'Kingston', country: 'United Kingdom' }),
      }),
    );
  });

  it('keeps the form open with the server message on a conflict', async () => {
    vi.mocked(searchPatients).mockReset();
    vi.mocked(searchPatients).mockResolvedValue(page([]));
    vi.mocked(createPatient).mockReset();
    vi.mocked(createPatient).mockImplementation(() =>
      Promise.reject({ status: 409, error: 'Conflict', message: 'Username is already taken' }),
    );
    renderWithProviders(<AdminPatientsPage />, '/admin/patients', sessionFor('ADMIN'));
    await screen.findByText('No active patients match.');

    const { user, form } = await fillRegistration();
    await user.click(form.getByRole('button', { name: 'Register patient' }));

    expect(await form.findByRole('alert')).toHaveTextContent('Username is already taken');
    expect(form.getByLabelText(/Full name/)).toHaveValue('Grace Hopper');
  });

  it('deletes only after confirmation', async () => {
    vi.mocked(searchPatients).mockReset();
    vi.mocked(searchPatients).mockResolvedValue(page([patient(100002, 'Peter Patient')]));
    vi.mocked(deletePatient).mockReset();
    vi.mocked(deletePatient).mockResolvedValue();
    const user = userEvent.setup();
    renderWithProviders(<AdminPatientsPage />, '/admin/patients', sessionFor('ADMIN'));

    await user.click(await screen.findByRole('button', { name: 'Delete' }));
    expect(deletePatient).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Delete patient' }));

    expect(deletePatient).toHaveBeenCalledWith(100002);
    expect(await screen.findByText(/Patient 100002 deleted/)).toBeInTheDocument();
  });
});
