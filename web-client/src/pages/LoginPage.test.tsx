/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : LoginPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: a valid login opens the role's landing
 *               page; a rejected login shows the server message.
 *  Design ref : TRD 12 (/login)
 *  Traces to  : FR4
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { login } from '../api/authApi';
import { LoginPage } from './LoginPage';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';

vi.mock('../api/authApi', () => ({ login: vi.fn() }));
const loginMock = vi.mocked(login);

function routes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/doctor/pending" element={<p>doctor landing</p>} />
    </Routes>
  );
}

describe('LoginPage', () => {
  it('signs in and opens the landing page for the role', async () => {
    loginMock.mockReset();
    loginMock.mockResolvedValue(sessionFor('DOCTOR', 500000));
    renderWithProviders(routes(), '/login');

    await userEvent.type(screen.getByLabelText('Username'), 'dana.doctor');
    await userEvent.type(screen.getByLabelText('Password'), 'Doctor@123');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('doctor landing')).toBeInTheDocument();
    expect(loginMock).toHaveBeenCalledWith({ username: 'dana.doctor', password: 'Doctor@123' });
  });

  it('shows the server message when the login is rejected', async () => {
    loginMock.mockReset();
    loginMock.mockImplementation(() => Promise.reject({ status: 401, error: 'Unauthorized', message: 'Invalid username or password' }));
    renderWithProviders(routes(), '/login');

    await userEvent.type(screen.getByLabelText('Username'), 'admin');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid username or password');
  });

  it('asks for both fields before calling the server', async () => {
    loginMock.mockReset();
    renderWithProviders(routes(), '/login');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Enter your username and password.');
    expect(loginMock).not.toHaveBeenCalled();
  });
});
