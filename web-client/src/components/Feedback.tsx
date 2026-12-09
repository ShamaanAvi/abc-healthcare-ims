/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : Feedback.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Small status components: loading spinner, error banner and
 *               page heading.
 *  Design ref : TRD 12 (loading states, error messages)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */

import type { ReactNode } from 'react';
import type { ApiError } from '../types/common';
import { describeError } from '../api/http';

/** Loading indicator announced to screen readers. */
export function Spinner({ label = 'Loading' }: { label?: string }) {
  return (
    <div role="status" className="flex items-center gap-2 py-4 text-slate-600">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-slate-300 border-t-teal-700" aria-hidden="true" />
      <span className="text-sm">{label}...</span>
    </div>
  );
}

/** Red banner for a failed request; shows the correlation ID for support. */
export function ErrorBanner({ error }: { error: ApiError }) {
  return (
    <div role="alert" className="my-3 rounded-md border border-red-300 bg-red-50 p-3 text-sm text-red-900">
      <p className="font-semibold">{describeError(error)}</p>
      {error.correlationId && <p className="mt-1 text-xs text-red-700">Reference: {error.correlationId}</p>}
    </div>
  );
}

/** Page title with optional actions on the right. */
export function PageHeader({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
      <h1 className="text-2xl font-semibold text-slate-900">{title}</h1>
      {children && <div className="flex flex-wrap gap-2">{children}</div>}
    </div>
  );
}
