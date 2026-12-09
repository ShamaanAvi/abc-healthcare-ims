/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminPatientsPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Admin patient management: search by name or ID, register
 *               (modal, also creates the login), edit, delete (soft, with a
 *               confirm dialog), open history.
 *  Design ref : TRD 12 (/admin/patients), CWK1 Table 12, PRD 10 step 2
 *  Traces to  : FR1, FR2, FR13
 * ============================================================================
 */

import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import { createPatient, deletePatient, searchPatients, updatePatient } from '../api/patientApi';
import { describeError } from '../api/http';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { Pager } from '../components/FormField';
import { ConfirmDialog, Modal } from '../components/Modal';
import { PatientForm } from '../components/PatientForm';
import { useToast } from '../components/useToast';
import { formatDate } from '../lib/format';
import type { ApiError, PageResponse } from '../types/common';
import type { CreatePatientRequest, PatientResponse, UpdatePatientRequest } from '../types/patient';

const PAGE_SIZE = 10;

/** Which dialog is open. */
type Dialog = { kind: 'none' } | { kind: 'create' } | { kind: 'edit'; patient: PatientResponse } | { kind: 'delete'; patient: PatientResponse };

export function AdminPatientsPage() {
  const { notify } = useToast();
  const [queryInput, setQueryInput] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<PatientResponse> | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [loading, setLoading] = useState(true);
  const [dialog, setDialog] = useState<Dialog>({ kind: 'none' });
  const [deleting, setDeleting] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setResult(await searchPatients(query, page, PAGE_SIZE));
      setError(null);
    } catch (failure) {
      setError(failure as ApiError);
    } finally {
      setLoading(false);
    }
  }, [query, page]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  const search = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPage(0);
    setQuery(queryInput);
  };

  const close = () => setDialog({ kind: 'none' });

  const register = async (request: CreatePatientRequest) => {
    const created = await createPatient(request); // Traces: FR1 (errors stay in the form)
    close();
    notify('success', `Registered ${created.fullName} with patient ID ${created.id}.`);
    setQuery('');
    setQueryInput('');
    setPage(0);
    await load();
  };

  const save = async (id: number, request: UpdatePatientRequest) => {
    await updatePatient(id, request);
    close();
    notify('success', `Patient ${id} updated.`);
    await load();
  };

  const confirmDelete = async (patient: PatientResponse) => {
    setDeleting(true);
    try {
      await deletePatient(patient.id); // Traces: FR2 (soft delete, login disabled)
      notify('success', `Patient ${patient.id} deleted. Their login is disabled; the record is kept.`);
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
      <PageHeader title="Patients">
        <button type="button" className="btn-primary" onClick={() => setDialog({ kind: 'create' })}>
          Register patient
        </button>
      </PageHeader>

      <form onSubmit={search} role="search" className="mb-4 flex max-w-xl gap-2">
        <label htmlFor="patient-search" className="sr-only">
          Search patients
        </label>
        <input
          id="patient-search"
          className="field-input"
          placeholder="Name or patient ID"
          value={queryInput}
          onChange={(event) => setQueryInput(event.target.value)}
        />
        <button type="submit" className="btn-secondary">
          Search
        </button>
      </form>

      {error && <ErrorBanner error={error} />}
      {loading && !result && <Spinner label="Loading patients" />}
      {result && (
        <div className="card overflow-x-auto p-0">
          <table className="data-table">
            <caption className="sr-only">Active patients, newest first</caption>
            <thead>
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Name</th>
                <th scope="col">Date of birth</th>
                <th scope="col">Email</th>
                <th scope="col">
                  <span className="sr-only">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {result.content.length === 0 && (
                <tr>
                  <td colSpan={5} className="text-slate-600">
                    No active patients match.
                  </td>
                </tr>
              )}
              {result.content.map((patient) => (
                <tr key={patient.id}>
                  <td className="font-mono">{patient.id}</td>
                  <td>{patient.fullName}</td>
                  <td>{formatDate(patient.dateOfBirth)}</td>
                  <td>{patient.email}</td>
                  <td className="whitespace-nowrap text-right">
                    <Link to={`/patients/${patient.id}`} className="btn-link mr-3">
                      History
                    </Link>
                    <button type="button" className="btn-link mr-3" onClick={() => setDialog({ kind: 'edit', patient })}>
                      Edit
                    </button>
                    <button type="button" className="btn-link text-red-700" onClick={() => setDialog({ kind: 'delete', patient })}>
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {result && <Pager page={result.page} totalPages={result.totalPages} totalElements={result.totalElements} onPage={setPage} />}

      <Modal title="Register patient" open={dialog.kind === 'create'} onClose={close}>
        {dialog.kind === 'create' && <PatientForm mode="create" onSubmit={register} onCancel={close} />}
      </Modal>
      <Modal title="Edit patient" open={dialog.kind === 'edit'} onClose={close}>
        {dialog.kind === 'edit' && (
          <PatientForm mode="edit" patient={dialog.patient} onSubmit={(request) => save(dialog.patient.id, request)} onCancel={close} />
        )}
      </Modal>
      <ConfirmDialog
        title="Delete patient"
        open={dialog.kind === 'delete'}
        busy={deleting}
        confirmLabel="Delete patient"
        message={
          dialog.kind === 'delete' && (
            <p>
              Delete patient <strong>{dialog.patient.id}</strong> ({dialog.patient.fullName})? They will no longer be able to sign
              in and will disappear from lists and counts. Their records are kept.
            </p>
          )
        }
        onConfirm={() => dialog.kind === 'delete' && void confirmDelete(dialog.patient)}
        onCancel={close}
      />
    </>
  );
}
