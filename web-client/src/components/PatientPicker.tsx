/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : PatientPicker.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Search-and-choose control for a patient (name fragment or
 *               ID), used by the upload form.
 *  Design ref : TRD 12 (/radiology/upload patient picker)
 *  Traces to  : FR5, FR13
 * ============================================================================
 */

import { useState } from 'react';
import { searchPatients } from '../api/patientApi';
import { describeError } from '../api/http';
import { formatDate } from '../lib/format';
import type { ApiError } from '../types/common';
import type { PatientResponse } from '../types/patient';

interface PatientPickerProps {
  selected: PatientResponse | null;
  onSelect: (patient: PatientResponse | null) => void;
  error?: string;
}

const MAX_RESULTS = 8;

export function PatientPicker({ selected, onSelect, error }: PatientPickerProps) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<PatientResponse[] | null>(null);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [searching, setSearching] = useState(false);

  const search = async () => {
    if (!query.trim()) return;
    setSearching(true);
    setSearchError(null);
    try {
      setResults((await searchPatients(query, 0, MAX_RESULTS)).content);
    } catch (failure) {
      setSearchError(describeError(failure as ApiError));
    } finally {
      setSearching(false);
    }
  };

  if (selected) {
    return (
      <div className="flex items-center justify-between rounded-md border border-teal-300 bg-teal-50 p-3 text-sm">
        <span>
          <span className="font-medium">{selected.fullName}</span> · ID <span className="font-mono">{selected.id}</span> · born{' '}
          {formatDate(selected.dateOfBirth)}
        </span>
        <button type="button" className="btn-link" onClick={() => onSelect(null)}>
          Change
        </button>
      </div>
    );
  }

  return (
    <fieldset>
      <legend className="field-label">
        Patient<span className="text-red-700"> *</span>
      </legend>
      <div className="flex gap-2">
        <label htmlFor="patient-query" className="sr-only">
          Patient name or ID
        </label>
        <input
          id="patient-query"
          className="field-input"
          placeholder="Name or patient ID"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter') {
              event.preventDefault();
              void search();
            }
          }}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? 'patient-query-error' : undefined}
        />
        <button type="button" className="btn-secondary" onClick={() => void search()} disabled={searching}>
          {searching ? 'Searching...' : 'Find'}
        </button>
      </div>
      {error && (
        <p id="patient-query-error" className="mt-1 text-xs text-red-700">
          {error}
        </p>
      )}
      {searchError && <p className="mt-1 text-xs text-red-700">{searchError}</p>}
      {results && (
        <ul className="mt-2 divide-y divide-slate-200 rounded-md border border-slate-200 bg-white" aria-label="Matching patients">
          {results.length === 0 && <li className="p-2 text-sm text-slate-600">No active patients match.</li>}
          {results.map((patient) => (
            <li key={patient.id}>
              <button
                type="button"
                className="w-full p-2 text-left text-sm hover:bg-slate-50 focus-visible:outline-2 focus-visible:outline-teal-800"
                onClick={() => onSelect(patient)}
              >
                {patient.fullName} · <span className="font-mono">{patient.id}</span> · born {formatDate(patient.dateOfBirth)}
              </button>
            </li>
          ))}
        </ul>
      )}
    </fieldset>
  );
}
