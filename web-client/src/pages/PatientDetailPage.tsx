/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : PatientDetailPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Patient page used by every role: patient card, history
 *               timeline (newest or oldest first), total cost, and a notice
 *               when a source service was unavailable. A refused request
 *               (403, audited by the server) shows an access-denied message.
 *  Design ref : TRD 12 (/patients/:id), TRD 7.4.1, PRD 10 steps 4 and 7
 *  Traces to  : FR4, FR12
 * ============================================================================
 */

import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { getHistory } from '../api/patientApi';
import { useSession } from '../auth/useAuth';
import { AccessDeniedNotice } from '../components/AccessDeniedNotice';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { HistoryTimeline } from '../components/HistoryTimeline';
import { ImagePreview } from '../components/ImagePreview';
import { formatDate, formatMoney, humanize } from '../lib/format';
import type { ApiError } from '../types/common';
import type { HistoryOrder, PatientHistory } from '../types/patient';

const HTTP_FORBIDDEN = 403;

export function PatientDetailPage() {
  const session = useSession();
  const { id } = useParams();
  const patientId = Number(id);
  const validId = Number.isInteger(patientId) && patientId > 0;
  const [order, setOrder] = useState<HistoryOrder>('desc');
  const [history, setHistory] = useState<PatientHistory | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [loading, setLoading] = useState(true);
  const [previewImageId, setPreviewImageId] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!validId) return;
    setLoading(true);
    try {
      // The server decides access and audits a refusal; the UI never skips the call. Traces: FR4
      setHistory(await getHistory(patientId, order));
      setError(null);
    } catch (failure) {
      setHistory(null);
      setError(failure as ApiError);
    } finally {
      setLoading(false);
    }
  }, [patientId, order, validId]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load();
  }, [load]);

  if (!validId) {
    return <ErrorBanner error={{ status: 400, error: 'Bad Request', message: `"${id}" is not a patient ID.` }} />;
  }
  if (error?.status === HTTP_FORBIDDEN) {
    return <AccessDeniedNotice message={error.message} recorded />; // refused by the server, which publishes AuditEvent(DENIED)
  }

  return (
    <>
      <PageHeader title={history ? history.patient.fullName : `Patient ${patientId}`}>
        {session.role !== 'PATIENT' && (
          <Link to={session.role === 'ADMIN' ? '/admin/patients' : '/patients'} className="btn-secondary">
            Back to patients
          </Link>
        )}
      </PageHeader>
      {error && <ErrorBanner error={error} />}
      {loading && !history && <Spinner label="Loading history" />}
      {history && (
        <div className="grid gap-6 lg:grid-cols-[18rem_1fr]">
          <aside className="space-y-4">
            <section className="card" aria-labelledby="patient-card">
              <h2 id="patient-card" className="text-sm font-medium text-slate-600">
                Patient
              </h2>
              <dl className="mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
                <dt className="text-slate-600">ID</dt>
                <dd className="font-mono">{history.patient.id}</dd>
                <dt className="text-slate-600">Born</dt>
                <dd>{formatDate(history.patient.dateOfBirth)}</dd>
                <dt className="text-slate-600">Status</dt>
                <dd>{humanize(history.patient.status)}</dd>
              </dl>
            </section>
            <section className="card" aria-labelledby="total-cost">
              <h2 id="total-cost" className="text-sm font-medium text-slate-600">
                Total cost
              </h2>
              <p className="mt-1 text-3xl font-semibold">{history.totalCost === null ? 'Not available' : formatMoney(history.totalCost)}</p>
            </section>
          </aside>
          <section aria-labelledby="history-heading">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
              <h2 id="history-heading" className="text-lg font-semibold">
                History
              </h2>
              <div role="group" aria-label="Order" className="flex gap-1">
                {(['desc', 'asc'] as const).map((value) => (
                  <button
                    key={value}
                    type="button"
                    aria-pressed={order === value}
                    onClick={() => setOrder(value)}
                    className={order === value ? 'btn-primary' : 'btn-secondary'}
                  >
                    {value === 'desc' ? 'Newest first' : 'Oldest first'}
                  </button>
                ))}
              </div>
            </div>
            {history.partial && (
              <div role="status" className="mb-4 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
                <p className="font-semibold">Some information is missing right now.</p>
                <ul className="mt-1 list-disc pl-5">
                  {history.warnings.map((warning) => (
                    <li key={warning}>{warning}</li>
                  ))}
                </ul>
              </div>
            )}
            <HistoryTimeline
              entries={history.entries}
              canDraftReports={session.role === 'RADIOLOGIST'}
              onViewImage={session.role === 'PATIENT' ? undefined : setPreviewImageId}
            />
          </section>
        </div>
      )}
      <ImagePreview imageId={previewImageId} onClose={() => setPreviewImageId(null)} />
    </>
  );
}
