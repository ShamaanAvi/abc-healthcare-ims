/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : AdminAuditPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Admin audit log: who did what to which patient's data, newest
 *               first, filtered by patient, action and dates. Refused
 *               (DENIED) attempts are highlighted.
 *  Design ref : TRD 12 (/admin/audit), TRD 7.10, PRD 10 step 7
 *  Traces to  : FR15
 * ============================================================================
 */

import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { searchAudit } from '../api/auditApi';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { Pager, SelectField, TextField } from '../components/FormField';
import { formatDateTime, humanize } from '../lib/format';
import { AUDIT_ACTIONS, type AuditAction, type AuditFilters, type AuditRecordResponse } from '../types/audit';
import type { ApiError, PageResponse } from '../types/common';

const PAGE_SIZE = 25;
const NO_FILTERS: AuditFilters = { patientId: '', action: '', from: '', to: '' };

export function AdminAuditPage() {
  const [draft, setDraft] = useState<AuditFilters>(NO_FILTERS);
  const [filters, setFilters] = useState<AuditFilters>(NO_FILTERS);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<AuditRecordResponse> | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setResult(await searchAudit(filters, page, PAGE_SIZE));
      setError(null);
    } catch (failure) {
      setError(failure as ApiError);
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  const apply = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPage(0);
    setFilters(draft);
  };

  const clear = () => {
    setDraft(NO_FILTERS);
    setPage(0);
    setFilters(NO_FILTERS);
  };

  const set = (field: keyof AuditFilters) => (value: string) => setDraft((current) => ({ ...current, [field]: value }));

  return (
    <>
      <PageHeader title="Audit log">
        <button type="button" className="btn-secondary" onClick={() => void load()} disabled={loading}>
          Refresh
        </button>
      </PageHeader>
      <form onSubmit={apply} aria-label="Audit filters" className="card mb-5 grid items-end gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <TextField id="audit-patient" label="Patient ID" value={draft.patientId} onChange={set('patientId')} />
        <SelectField<AuditAction>
          id="audit-action"
          label="Action"
          value={draft.action}
          options={AUDIT_ACTIONS}
          renderOption={humanize}
          placeholder="All actions"
          onChange={(value) => setDraft((current) => ({ ...current, action: value }))}
        />
        <TextField id="audit-from" label="From" type="date" value={draft.from} onChange={set('from')} />
        <TextField id="audit-to" label="To (inclusive)" type="date" value={draft.to} onChange={set('to')} />
        <div className="flex gap-2">
          <button type="submit" className="btn-primary">
            Apply
          </button>
          <button type="button" className="btn-secondary" onClick={clear}>
            Clear
          </button>
        </div>
      </form>
      {error && <ErrorBanner error={error} />}
      {loading && !result && <Spinner label="Loading audit log" />}
      {result && (
        <div className="card overflow-x-auto p-0">
          <table className="data-table">
            <caption className="sr-only">Audit records, newest first. Refused attempts are marked Denied.</caption>
            <thead>
              <tr>
                <th scope="col">When</th>
                <th scope="col">Action</th>
                <th scope="col">Outcome</th>
                <th scope="col">Actor</th>
                <th scope="col">Resource</th>
                <th scope="col">Patient</th>
                <th scope="col">Service</th>
              </tr>
            </thead>
            <tbody>
              {result.content.length === 0 && (
                <tr>
                  <td colSpan={7} className="text-slate-600">
                    No audit records match.
                  </td>
                </tr>
              )}
              {result.content.map((record) => {
                const denied = record.action === 'DENIED' || record.outcome === 'DENIED'; // Traces: FR15
                return (
                  <tr key={record.id} className={denied ? 'bg-red-50' : undefined} data-denied={denied || undefined}>
                    <td className="whitespace-nowrap">{formatDateTime(record.occurredAt)}</td>
                    <td>
                      <span className={denied ? 'font-semibold text-red-800' : undefined}>{humanize(record.action)}</span>
                    </td>
                    <td>{humanize(record.outcome)}</td>
                    <td>
                      {record.actorRole ? humanize(record.actorRole) : 'System'}
                      {record.actorId !== null && <span className="text-slate-600"> #{record.actorId}</span>}
                    </td>
                    <td>
                      {record.resourceType}
                      {record.resourceId && <span className="font-mono text-slate-600"> {record.resourceId}</span>}
                    </td>
                    <td className="font-mono">{record.patientId ?? '-'}</td>
                    <td>{record.sourceService}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      {result && <Pager page={result.page} totalPages={result.totalPages} totalElements={result.totalElements} onPage={setPage} />}
    </>
  );
}
