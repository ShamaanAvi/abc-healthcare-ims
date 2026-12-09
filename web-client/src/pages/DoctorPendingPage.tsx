/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : DoctorPendingPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Doctor's queue of draft reports (oldest first): read findings
 *               and diagnosis, confirm. A 409 (already confirmed, e.g. in
 *               another tab) is shown as a clear message, not a failure. A
 *               confirmed row stays visible until refresh.
 *  Design ref : TRD 12 (/doctor/pending), CWK1 Fig. 5, PRD 10 step 4
 *  Traces to  : FR9
 * ============================================================================
 */

import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { confirmReport, listPendingReports } from '../api/reportApi';
import { describeError } from '../api/http';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { useToast } from '../components/useToast';
import { formatDateTime, humanize } from '../lib/format';
import type { ApiError } from '../types/common';
import type { ReportResponse } from '../types/report';

const HTTP_CONFLICT = 409;

/** Result of the last confirm attempt per report. */
type RowState = { kind: 'idle' } | { kind: 'busy' } | { kind: 'confirmed'; at: string } | { kind: 'conflict'; message: string };

export function DoctorPendingPage() {
  const { notify } = useToast();
  const [reports, setReports] = useState<ReportResponse[] | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [rowStates, setRowStates] = useState<Record<number, RowState>>({});

  const load = useCallback(async () => {
    try {
      setReports(await listPendingReports());
      setRowStates({});
      setError(null);
    } catch (failure) {
      setError(failure as ApiError);
    }
  }, []);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  const setRow = (id: number, state: RowState) => setRowStates((current) => ({ ...current, [id]: state }));

  const confirm = async (report: ReportResponse) => {
    setRow(report.id, { kind: 'busy' });
    try {
      const confirmed = await confirmReport(report.id); // Traces: FR9
      setRow(report.id, { kind: 'confirmed', at: confirmed.confirmedAt ?? new Date().toISOString() });
      notify('success', `Report ${report.id} confirmed.`);
    } catch (failure) {
      const apiError = failure as ApiError;
      if (apiError.status === HTTP_CONFLICT) {
        // Traces: FR9 - confirming twice is refused with 409
        const message = `Report ${report.id} is already confirmed, so it was not confirmed again (server: ${apiError.message}).`;
        setRow(report.id, { kind: 'conflict', message });
        notify('info', message);
      } else {
        setRow(report.id, { kind: 'idle' });
        notify('error', describeError(apiError));
      }
    }
  };

  return (
    <>
      <PageHeader title="Reports waiting for confirmation">
        <button type="button" className="btn-secondary" onClick={() => void load()}>
          Refresh
        </button>
      </PageHeader>
      {error && <ErrorBanner error={error} />}
      {!reports && !error && <Spinner label="Loading pending reports" />}
      {reports && reports.length === 0 && <p className="card text-slate-700">No draft reports are waiting. Well done.</p>}
      {reports && reports.length > 0 && (
        <ul className="space-y-4">
          {reports.map((report) => {
            const state = rowStates[report.id] ?? { kind: 'idle' };
            return (
              <li key={report.id} className="card">
                <article aria-labelledby={`report-${report.id}`}>
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <h2 id={`report-${report.id}`} className="font-semibold">
                      Report {report.id} · {humanize(report.modality)} · patient{' '}
                      <Link to={`/patients/${report.patientId}`} className="btn-link font-mono">
                        {report.patientId}
                      </Link>
                    </h2>
                    <span className="text-xs text-slate-600">
                      Drafted {formatDateTime(report.createdAt)} by radiologist {report.radiologistId}
                    </span>
                  </div>
                  <dl className="mt-3 space-y-2 text-sm">
                    <div>
                      <dt className="font-medium text-slate-700">Findings</dt>
                      <dd className="whitespace-pre-wrap">{report.findings}</dd>
                    </div>
                    <div>
                      <dt className="font-medium text-slate-700">Diagnosis</dt>
                      <dd>{report.diagnosis}</dd>
                    </div>
                  </dl>
                  <div className="mt-4 flex flex-wrap items-center gap-3">
                    <button type="button" className="btn-primary" onClick={() => void confirm(report)} disabled={state.kind === 'busy'}>
                      {state.kind === 'busy' ? 'Confirming...' : state.kind === 'idle' ? 'Confirm report' : 'Confirm again'}
                    </button>
                    {state.kind === 'confirmed' && (
                      <span role="status" className="text-sm font-medium text-emerald-800">
                        Confirmed {formatDateTime(state.at)}
                      </span>
                    )}
                    {state.kind === 'conflict' && (
                      <span role="status" className="text-sm font-medium text-amber-800">
                        {state.message}
                      </span>
                    )}
                  </div>
                </article>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
}
