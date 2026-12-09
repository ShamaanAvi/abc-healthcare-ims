/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : StaffForm.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Add doctor / radiologist form (modal body), including the
 *               login's username and password.
 *  Design ref : TRD 12 (/admin/staff), TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */

import { useState, type FormEvent } from 'react';
import { humanize } from '../lib/format';
import type { ApiError } from '../types/common';
import { STAFF_TYPES, type CreateStaffRequest, type StaffType } from '../types/staff';
import { ErrorBanner } from './Feedback';
import { SelectField, TextField } from './FormField';

interface StaffFormValues {
  staffType: StaffType | '';
  fullName: string;
  email: string;
  phone: string;
  registrationNumber: string;
  department: string;
  specialisation: string;
  username: string;
  password: string;
}

const EMPTY: StaffFormValues = {
  staffType: '',
  fullName: '',
  email: '',
  phone: '',
  registrationNumber: '',
  department: '',
  specialisation: '',
  username: '',
  password: '',
};

const blankToNull = (value: string): string | null => (value.trim() ? value.trim() : null);

interface StaffFormProps {
  initialType?: StaffType;
  onSubmit: (request: CreateStaffRequest) => Promise<void>;
  onCancel: () => void;
}

export function StaffForm({ initialType, onSubmit, onCancel }: StaffFormProps) {
  const [values, setValues] = useState<StaffFormValues>({ ...EMPTY, staffType: initialType ?? '' });
  const [error, setError] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);
  const fieldErrors = error?.fieldErrors ?? {};

  const set = (field: keyof StaffFormValues) => (value: string) => setValues((current) => ({ ...current, [field]: value }));

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!values.staffType) {
      setError({ status: 400, error: 'Bad Request', message: 'Choose doctor or radiologist.', fieldErrors: { staffType: 'staffType is required' } });
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onSubmit({
        staffType: values.staffType,
        fullName: values.fullName.trim(),
        address: null,
        dateOfBirth: null,
        email: values.email.trim(),
        phone: blankToNull(values.phone),
        registrationNumber: values.registrationNumber.trim(),
        department: blankToNull(values.department),
        specialisation: blankToNull(values.specialisation),
        username: values.username.trim(),
        password: values.password,
      });
    } catch (failure) {
      setError(failure as ApiError);
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate>
      {error && <ErrorBanner error={{ ...error, fieldErrors: undefined }} />}
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField<StaffType>
          id="staffType"
          label="Role"
          value={values.staffType}
          options={STAFF_TYPES}
          renderOption={humanize}
          placeholder="Choose..."
          onChange={(value) => setValues((current) => ({ ...current, staffType: value }))}
          error={fieldErrors.staffType}
          required
        />
        <TextField id="fullName" label="Full name" value={values.fullName} onChange={set('fullName')} error={fieldErrors.fullName} required />
        <TextField id="email" label="Email" type="email" value={values.email} onChange={set('email')} error={fieldErrors.email} required />
        <TextField id="phone" label="Phone" type="tel" value={values.phone} onChange={set('phone')} error={fieldErrors.phone} />
        <TextField id="registrationNumber" label="Registration number" value={values.registrationNumber} onChange={set('registrationNumber')} error={fieldErrors.registrationNumber} hint="e.g. GMC or HCPC number" required />
        <TextField id="department" label="Department" value={values.department} onChange={set('department')} error={fieldErrors.department} />
        <TextField id="specialisation" label="Specialisation" value={values.specialisation} onChange={set('specialisation')} error={fieldErrors.specialisation} />
      </div>
      <fieldset className="mt-4 grid gap-4 sm:grid-cols-2">
        <legend className="mb-2 text-sm font-semibold text-slate-800">Login</legend>
        <TextField id="username" label="Username" value={values.username} onChange={set('username')} error={fieldErrors.username} autoComplete="off" required />
        <TextField id="password" label="Initial password" type="password" value={values.password} onChange={set('password')} error={fieldErrors.password} autoComplete="new-password" hint="8 to 72 characters" required />
      </fieldset>
      <div className="mt-6 flex justify-end gap-2">
        <button type="button" className="btn-secondary" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn-primary" disabled={busy}>
          {busy ? 'Saving...' : 'Add staff member'}
        </button>
      </div>
    </form>
  );
}
