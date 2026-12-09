/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminStaffPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Admin staff management: list doctors and radiologists (filter
 *               by role), add one (modal, also creates the login), delete
 *               (soft, with a confirm dialog).
 *  Design ref : TRD 12 (/admin/staff), CWK1 Fig. 3 (MedicalStaff), PRD 10 step 2
 *  Traces to  : FR3
 * ============================================================================
 */

import { useCallback, useEffect, useState } from 'react';
import { createStaff, deleteStaff, listStaff } from '../api/staffApi';
import { describeError } from '../api/http';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { Pager, SelectField } from '../components/FormField';
import { ConfirmDialog, Modal } from '../components/Modal';
import { StaffForm } from '../components/StaffForm';
import { useToast } from '../components/useToast';
import { humanize } from '../lib/format';
import type { ApiError, PageResponse } from '../types/common';
import { STAFF_TYPES, type CreateStaffRequest, type StaffResponse, type StaffType } from '../types/staff';

const PAGE_SIZE = 20;

type Dialog = { kind: 'none' } | { kind: 'create' } | { kind: 'delete'; member: StaffResponse };

export function AdminStaffPage() {
  const { notify } = useToast();
  const [type, setType] = useState<StaffType | ''>('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<StaffResponse> | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [dialog, setDialog] = useState<Dialog>({ kind: 'none' });
  const [deleting, setDeleting] = useState(false);

  const load = useCallback(async () => {
    try {
      setResult(await listStaff(type, page, PAGE_SIZE));
      setError(null);
    } catch (failure) {
      setError(failure as ApiError);
    }
  }, [type, page]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  const close = () => setDialog({ kind: 'none' });

  const add = async (request: CreateStaffRequest) => {
    const created = await createStaff(request); // Traces: FR3
    close();
    notify('success', `Added ${humanize(created.staffType).toLowerCase()} ${created.fullName} with staff ID ${created.id}.`);
    await load();
  };

  const confirmDelete = async (member: StaffResponse) => {
    setDeleting(true);
    try {
      await deleteStaff(member.id);
      notify('success', `Staff member ${member.id} deleted. Their login is disabled; the record is kept.`);
      close();
      await load();
    } catch (failure) {
      notify('error', describeError(failure as ApiError));
    } finally {
      setDeleting(false);
    }
  };

  return (
    <>
      <PageHeader title="Doctors and radiologists">
        <button type="button" className="btn-primary" onClick={() => setDialog({ kind: 'create' })}>
          Add staff member
        </button>
      </PageHeader>
      <div className="mb-4 max-w-xs">
        <SelectField<StaffType>
          id="staff-type-filter"
          label="Show"
          value={type}
          options={STAFF_TYPES}
          renderOption={(option) => `${humanize(option)}s`}
          placeholder="All staff"
          onChange={(value) => {
            setPage(0);
            setType(value);
          }}
        />
      </div>
      {error && <ErrorBanner error={error} />}
      {!result && !error && <Spinner label="Loading staff" />}
      {result && (
        <div className="card overflow-x-auto p-0">
          <table className="data-table">
            <caption className="sr-only">Medical staff</caption>
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Role</th>
                <th scope="col">Name</th>
                <th scope="col">Registration</th>
                <th scope="col">Department</th>
                <th scope="col">Can confirm reports</th>
                <th scope="col">Status</th>
                <th scope="col">
                  <span className="sr-only">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {result.content.length === 0 && (
                <tr>
                  <td colSpan={8} className="text-slate-600">
                    No staff found.
                  </td>
                </tr>
              )}
              {result.content.map((member) => (
                <tr key={member.id}>
                  <td className="font-mono">{member.id}</td>
                  <td>{humanize(member.staffType)}</td>
                  <td>{member.fullName}</td>
                  <td>{member.registrationNumber}</td>
                  <td>{member.department ?? '-'}</td>
                  <td>{member.canConfirmReports ? 'Yes' : 'No'}</td>
                  <td>{humanize(member.status)}</td>
                  <td className="text-right">
                    {member.status === 'ACTIVE' && (
                      <button type="button" className="btn-link text-red-700" onClick={() => setDialog({ kind: 'delete', member })}>
                        Delete
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {result && <Pager page={result.page} totalPages={result.totalPages} totalElements={result.totalElements} onPage={setPage} />}

      <Modal title="Add staff member" open={dialog.kind === 'create'} onClose={close}>
        {dialog.kind === 'create' && <StaffForm initialType={type || undefined} onSubmit={add} onCancel={close} />}
      </Modal>
      <ConfirmDialog
        title="Delete staff member"
        open={dialog.kind === 'delete'}
        busy={deleting}
        confirmLabel="Delete"
        message={
          dialog.kind === 'delete' && (
            <p>
              Delete {humanize(dialog.member.staffType).toLowerCase()} <strong>{dialog.member.id}</strong> ({dialog.member.fullName})?
              Their login will be disabled.
            </p>
          )
        }
        onConfirm={() => dialog.kind === 'delete' && void confirmDelete(dialog.member)}
        onCancel={close}
      />
    </>
  );
}
