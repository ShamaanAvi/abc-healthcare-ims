/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : PatientForm.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Add / edit patient form (modal body). Create mode also asks
 *               for the login's username and password. Shows the server's
 *               field errors next to each input.
 *  Design ref : TRD 12 (/admin/patients add modal), TRD 7.4
 *  Traces to  : FR1, FR2
 * ============================================================================
 */

import { useState, type FormEvent } from 'react';
import type { ApiError } from '../types/common';
import type { CreatePatientRequest, PatientResponse, UpdatePatientRequest } from '../types/patient';
import { ErrorBanner } from './Feedback';
import { TextAreaField, TextField } from './FormField';

interface PatientFormValues {
  fullName: string;
  dateOfBirth: string;
  email: string;
  phone: string;
  nhsNumber: string;
  line1: string;
  city: string;
  postcode: string;
  country: string;
  conditions: string;
  username: string;
  password: string;
}

const EMPTY: PatientFormValues = {
  fullName: '',
  dateOfBirth: '',
  email: '',
  phone: '',
  nhsNumber: '',
  line1: '',
  city: '',
  postcode: '',
  country: 'United Kingdom',
  conditions: '',
  username: '',
  password: '',
};

function valuesFrom(patient: PatientResponse): PatientFormValues {
  return {
    ...EMPTY,
    fullName: patient.fullName,
    dateOfBirth: patient.dateOfBirth,
    email: patient.email,
    phone: patient.phone ?? '',
    nhsNumber: patient.nhsNumber ?? '',
    line1: patient.address.line1,
    city: patient.address.city,
    postcode: patient.address.postcode,
    country: patient.address.country,
    conditions: patient.conditions.join('\n'),
  };
}

const blankToNull = (value: string): string | null => (value.trim() ? value.trim() : null);

/** @returns the update body; conditions are one per line */
function toUpdateRequest(values: PatientFormValues): UpdatePatientRequest {
  return {
    fullName: values.fullName.trim(),
    dateOfBirth: values.dateOfBirth,
    email: values.email.trim(),
    phone: blankToNull(values.phone),
    nhsNumber: blankToNull(values.nhsNumber),
    address: {
      line1: values.line1.trim(),
      city: values.city.trim(),
      postcode: values.postcode.trim(),
      country: values.country.trim(),
    },
    conditions: values.conditions
      .split(/[\n,]/)
      .map((condition) => condition.trim())
      .filter((condition) => condition.length > 0),
  };
}

type PatientFormProps =
  | { mode: 'create'; onSubmit: (request: CreatePatientRequest) => Promise<void>; onCancel: () => void }
  | { mode: 'edit'; patient: PatientResponse; onSubmit: (request: UpdatePatientRequest) => Promise<void>; onCancel: () => void };

/** Patient details form; the parent decides what to do with the request. */
export function PatientForm(props: PatientFormProps) {
  const [values, setValues] = useState<PatientFormValues>(() => (props.mode === 'edit' ? valuesFrom(props.patient) : EMPTY));
  const [error, setError] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);
  const fieldErrors = error?.fieldErrors ?? {};
  const today = new Date().toISOString().slice(0, 10);

  const set = (field: keyof PatientFormValues) => (value: string) => setValues((current) => ({ ...current, [field]: value }));

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const update = toUpdateRequest(values);
      if (props.mode === 'create') {
        await props.onSubmit({ ...update, username: values.username.trim(), password: values.password });
      } else {
        await props.onSubmit(update);
      }
    } catch (failure) {
      setError(failure as ApiError);
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate>
      {error && <ErrorBanner error={{ ...error, fieldErrors: undefined }} />}
      <fieldset className="grid gap-4 sm:grid-cols-2">
        <legend className="sr-only">Personal details</legend>
        <TextField id="fullName" label="Full name" value={values.fullName} onChange={set('fullName')} error={fieldErrors.fullName} required />
        <TextField id="dateOfBirth" label="Date of birth" type="date" max={today} value={values.dateOfBirth} onChange={set('dateOfBirth')} error={fieldErrors.dateOfBirth} required />
        <TextField id="email" label="Email" type="email" value={values.email} onChange={set('email')} error={fieldErrors.email} required />
        <TextField id="phone" label="Phone" type="tel" value={values.phone} onChange={set('phone')} error={fieldErrors.phone} />
        <TextField id="nhsNumber" label="NHS number" value={values.nhsNumber} onChange={set('nhsNumber')} error={fieldErrors.nhsNumber} hint="10 digits, optional" />
      </fieldset>
      <fieldset className="mt-4 grid gap-4 sm:grid-cols-2">
        <legend className="mb-2 text-sm font-semibold text-slate-800">Address</legend>
        <TextField id="line1" label="Address line" value={values.line1} onChange={set('line1')} error={fieldErrors['address.line1']} required />
        <TextField id="city" label="City" value={values.city} onChange={set('city')} error={fieldErrors['address.city']} required />
        <TextField id="postcode" label="Postcode" value={values.postcode} onChange={set('postcode')} error={fieldErrors['address.postcode']} required />
        <TextField id="country" label="Country" value={values.country} onChange={set('country')} error={fieldErrors['address.country']} required />
      </fieldset>
      <div className="mt-4">
        <TextAreaField id="conditions" label="Known conditions" rows={3} value={values.conditions} onChange={set('conditions')} error={fieldErrors.conditions} hint="One per line (synthetic demo data only)" />
      </div>
      {props.mode === 'create' && (
        <fieldset className="mt-4 grid gap-4 sm:grid-cols-2">
          <legend className="mb-2 text-sm font-semibold text-slate-800">Login for the patient</legend>
          <TextField id="username" label="Username" value={values.username} onChange={set('username')} error={fieldErrors.username} autoComplete="off" required />
          <TextField id="password" label="Initial password" type="password" value={values.password} onChange={set('password')} error={fieldErrors.password} autoComplete="new-password" hint="8 to 72 characters" required />
        </fieldset>
      )}
      <div className="mt-6 flex justify-end gap-2">
        <button type="button" className="btn-secondary" onClick={props.onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn-primary" disabled={busy}>
          {busy ? 'Saving...' : props.mode === 'create' ? 'Register patient' : 'Save changes'}
        </button>
      </div>
    </form>
  );
}
