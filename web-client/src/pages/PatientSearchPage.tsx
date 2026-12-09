/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : PatientSearchPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Patient lookup for doctors and radiologists (by name fragment
 *               or ID) that opens the patient's history.
 *  Design ref : TRD 12, CWK1 Table 12 (staff query patients), PRD 10 step 4
 *  Traces to  : FR12, FR13
 * ============================================================================
 */

import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import { searchPatients } from '../api/patientApi';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { Pager } from '../components/FormField';
import { formatDate } from '../lib/format';
import type { ApiError, PageResponse } from '../types/common';
import type { PatientResponse } from '../types/patient';

const PAGE_SIZE = 10;

export function PatientSearchPage() {
  const [queryInput, setQueryInput] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<PatientResponse> | null>(null);
  const [error, setError] = useState<ApiError | null>(null);

  useEffect(() => {
    let cancelled = false;
    searchPatients(query, page, PAGE_SIZE)
      .then((found) => {
        if (!cancelled) {
          setResult(found);
          setError(null);
        }
      })
      .catch((failure: unknown) => {
        if (!cancelled) setError(failure as ApiError);
      });
    return () => {
      cancelled = true;
    };
  }, [query, page]);

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPage(0);
    setQuery(queryInput);
  };

  return (
    <>
      <PageHeader title="Find patient" />
      <form onSubmit={submit} role="search" className="mb-4 flex max-w-xl gap-2">
        <label htmlFor="staff-patient-search" className="sr-only">
          Name or patient ID
        </label>
        <input
          id="staff-patient-search"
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
      {!result && !error && <Spinner label="Loading patients" />}
      {result && (
        <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
          {result.content.length === 0 && <li className="p-3 text-slate-600">No active patients match.</li>}
          {result.content.map((patient) => (
            <li key={patient.id}>
              <Link to={`/patients/${patient.id}`} className="flex justify-between gap-3 p-3 hover:bg-slate-50 focus-visible:outline-2 focus-visible:outline-teal-800">
                <span>
                  <span className="font-medium">{patient.fullName}</span>{' '}
                  <span className="text-sm text-slate-600">born {formatDate(patient.dateOfBirth)}</span>
                </span>
                <span className="font-mono text-sm">{patient.id}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      {result && <Pager page={result.page} totalPages={result.totalPages} totalElements={result.totalElements} onPage={setPage} />}
    </>
  );
}
