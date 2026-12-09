/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : FormField.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Labelled form controls that show the server's field error
 *               under the input (aria-invalid, aria-describedby), plus a
 *               pager for paged tables.
 *  Design ref : TRD 12 (accessible labels), TRD 11 (fieldErrors)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import type { ReactNode } from 'react';

interface FieldShellProps {
  id: string;
  label: string;
  error?: string;
  hint?: string;
  required?: boolean;
  children: (describedBy: string | undefined) => ReactNode;
}

function FieldShell({ id, label, error, hint, required, children }: FieldShellProps) {
  const hintId = hint ? `${id}-hint` : undefined;
  const errorId = error ? `${id}-error` : undefined;
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined;
  return (
    <div>
      <label htmlFor={id} className="field-label">
        {label}
        {required && <span className="text-red-700"> *</span>}
      </label>
      {children(describedBy)}
      {hint && (
        <p id={hintId} className="mt-1 text-xs text-slate-600">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} className="mt-1 text-xs text-red-700">
          {error}
        </p>
      )}
    </div>
  );
}

interface TextFieldProps {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  type?: 'text' | 'email' | 'password' | 'date' | 'tel' | 'number';
  error?: string;
  hint?: string;
  required?: boolean;
  autoComplete?: string;
  max?: string;
}

/** Text input with label, hint and error. */
export function TextField({ id, label, value, onChange, type = 'text', error, hint, required, autoComplete, max }: TextFieldProps) {
  return (
    <FieldShell id={id} label={label} error={error} hint={hint} required={required}>
      {(describedBy) => (
        <input
          id={id}
          type={type}
          className="field-input"
          value={value}
          onChange={(event) => onChange(event.target.value)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          required={required}
          autoComplete={autoComplete}
          max={max}
        />
      )}
    </FieldShell>
  );
}

interface TextAreaFieldProps {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  rows?: number;
  error?: string;
  hint?: string;
  required?: boolean;
}

/** Multi-line text with label, hint and error. */
export function TextAreaField({ id, label, value, onChange, rows = 4, error, hint, required }: TextAreaFieldProps) {
  return (
    <FieldShell id={id} label={label} error={error} hint={hint} required={required}>
      {(describedBy) => (
        <textarea
          id={id}
          rows={rows}
          className="field-input"
          value={value}
          onChange={(event) => onChange(event.target.value)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          required={required}
        />
      )}
    </FieldShell>
  );
}

interface SelectFieldProps<T extends string> {
  id: string;
  label: string;
  value: T | '';
  options: readonly T[];
  onChange: (value: T | '') => void;
  renderOption?: (value: T) => string;
  placeholder?: string;
  error?: string;
  required?: boolean;
}

/** Select over a fixed list (e.g. an enum). */
export function SelectField<T extends string>({
  id,
  label,
  value,
  options,
  onChange,
  renderOption = (option) => option,
  placeholder,
  error,
  required,
}: SelectFieldProps<T>) {
  return (
    <FieldShell id={id} label={label} error={error} required={required}>
      {(describedBy) => (
        <select
          id={id}
          className="field-input"
          value={value}
          onChange={(event) => onChange(event.target.value as T | '')}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          required={required}
        >
          {placeholder !== undefined && <option value="">{placeholder}</option>}
          {options.map((option) => (
            <option key={option} value={option}>
              {renderOption(option)}
            </option>
          ))}
        </select>
      )}
    </FieldShell>
  );
}

interface PagerProps {
  page: number;
  totalPages: number;
  totalElements: number;
  onPage: (page: number) => void;
}

/** Previous / next buttons for a paged list. */
export function Pager({ page, totalPages, totalElements, onPage }: PagerProps) {
  return (
    <nav aria-label="Pages" className="mt-3 flex items-center justify-between text-sm text-slate-700">
      <span>
        {totalElements} result{totalElements === 1 ? '' : 's'}
        {totalPages > 1 && ` - page ${page + 1} of ${totalPages}`}
      </span>
      {totalPages > 1 && (
        <span className="flex gap-2">
          <button type="button" className="btn-secondary" onClick={() => onPage(page - 1)} disabled={page === 0}>
            Previous
          </button>
          <button type="button" className="btn-secondary" onClick={() => onPage(page + 1)} disabled={page + 1 >= totalPages}>
            Next
          </button>
        </span>
      )}
    </nav>
  );
}
