/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminAuditPage.test.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component tests: audit rows newest first with DENIED rows
 *               highlighted; filters are sent to the server.
 *  Design ref : TRD 12 (/admin/audit), PRD 10 step 7
 *  Traces to  : FR15
 * ============================================================================
 */

import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { searchAudit } from '../api/auditApi';
import { AdminAuditPage } from './AdminAuditPage';
import { page } from '../test/fixtures';
import { renderWithProviders, sessionFor } from '../test/renderWithProviders';
import type { AuditRecordResponse } from '../types/audit';

vi.mock('../api/auditApi', () => ({ searchAudit: vi.fn() }));

function record(id: number, action: AuditRecordResponse['action'], outcome: AuditRecordResponse['outcome']): AuditRecordResponse {
  return {
    id,
    eventId: `00000000-0000-4000-8000-00000000000${id}`,
    occurredAt: `2026-12-09T10:0${id}:00Z`,
    receivedAt: `2026-12-09T10:0${id}:01Z`,
    actorId: 4,
    actorRole: 'PATIENT',
    action,
    resourceType: 'PATIENT',
    resourceId: '100001',
    patientId: 100001,
    sourceService: 'patient-service',
    outcome,
  };
}

describe('AdminAuditPage', () => {
  it('highlights refused attempts', async () => {
    vi.mocked(searchAudit).mockReset();
    vi.mocked(searchAudit).mockResolvedValue(page([record(2, 'DENIED', 'DENIED'), record(1, 'READ', 'SUCCESS')]));
    renderWithProviders(<AdminAuditPage />, '/admin/audit', sessionFor('ADMIN'));

    const deniedCell = await screen.findByText('Denied', { selector: 'span' });
    expect(deniedCell.closest('tr')).toHaveAttribute('data-denied', 'true');
    expect(screen.getByText('Read', { selector: 'span' }).closest('tr')).not.toHaveAttribute('data-denied');
  });

  it('sends the chosen filters', async () => {
    vi.mocked(searchAudit).mockReset();
    vi.mocked(searchAudit).mockResolvedValue(page([]));
    const user = userEvent.setup();
    renderWithProviders(<AdminAuditPage />, '/admin/audit', sessionFor('ADMIN'));
    await screen.findByText('No audit records match.');

    await user.type(screen.getByLabelText('Patient ID'), '100001');
    await user.selectOptions(screen.getByLabelText('Action'), 'DENIED');
    await user.type(screen.getByLabelText('From'), '2026-12-01');
    await user.type(screen.getByLabelText('To (inclusive)'), '2026-12-31');
    await user.click(screen.getByRole('button', { name: 'Apply' }));

    expect(searchAudit).toHaveBeenLastCalledWith({ patientId: '100001', action: 'DENIED', from: '2026-12-01', to: '2026-12-31' }, 0, 25);
  });
});
