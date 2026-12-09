/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminStaffPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: lists staff with their role; adding a
 *               radiologist sends staffType and the login details.
 *  Design ref : TRD 12 (/admin/staff), PRD 10 step 2
 *  Traces to  : FR3
 * ============================================================================
 */

import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { createStaff, listStaff } from '../api/staffApi';
import { AdminStaffPage } from './AdminStaffPage';
import { page, staffMember } from '../test/fixtures';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';

vi.mock('../api/staffApi', () => ({ listStaff: vi.fn(), createStaff: vi.fn(), deleteStaff: vi.fn() }));

describe('AdminStaffPage', () => {
  it('lists staff and adds a radiologist', async () => {
    vi.mocked(listStaff).mockReset();
    vi.mocked(listStaff).mockResolvedValue(page([staffMember(500000, 'DOCTOR', 'Dana Doctor')]));
    vi.mocked(createStaff).mockReset();
    vi.mocked(createStaff).mockResolvedValue(staffMember(500002, 'RADIOLOGIST', 'Rita Rad'));
    const user = userEvent.setup();
    renderWithProviders(<AdminStaffPage />, '/admin/staff', sessionFor('ADMIN'));

    const row = (await screen.findByText('Dana Doctor')).closest('tr');
    expect(row).not.toBeNull();
    expect(within(row as HTMLElement).getByText('Doctor')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Add staff member' }));
    const form = within(screen.getByRole('dialog', { name: 'Add staff member' }));
    await user.selectOptions(form.getByLabelText(/Role/), 'RADIOLOGIST');
    await user.type(form.getByLabelText(/Full name/), 'Rita Rad');
    await user.type(form.getByLabelText(/Email/), 'rita@example.com');
    await user.type(form.getByLabelText(/Registration number/), 'HCPC123');
    await user.type(form.getByLabelText(/Username/), 'rita.rad');
    await user.type(form.getByLabelText(/Initial password/), 'Radio@1234');
    await user.click(form.getByRole('button', { name: 'Add staff member' }));

    expect(createStaff).toHaveBeenCalledWith(
      expect.objectContaining({ staffType: 'RADIOLOGIST', registrationNumber: 'HCPC123', username: 'rita.rad' }),
    );
    expect(await screen.findByText('Added radiologist Rita Rad with staff ID 500002.')).toBeInTheDocument();
  });

  it('asks for the role before sending', async () => {
    vi.mocked(listStaff).mockReset();
    vi.mocked(listStaff).mockResolvedValue(page([]));
    vi.mocked(createStaff).mockReset();
    const user = userEvent.setup();
    renderWithProviders(<AdminStaffPage />, '/admin/staff', sessionFor('ADMIN'));
    await screen.findByText('No staff found.');

    await user.click(screen.getByRole('button', { name: 'Add staff member' }));
    const form = within(screen.getByRole('dialog', { name: 'Add staff member' }));
    await user.click(form.getByRole('button', { name: 'Add staff member' }));

    expect(form.getByRole('alert')).toHaveTextContent('Choose doctor or radiologist.');
    expect(createStaff).not.toHaveBeenCalled();
  });
});
