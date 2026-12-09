/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : ReportDraftPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Radiologist drafts the diagnostic report for an image
 *               (findings and diagnosis); shows the image's details first.
 *  Design ref : TRD 12 (/radiology/reports/new?imageId=), CWK1 Fig. 5, PRD 10 step 3
 *  Traces to  : FR8
 * ============================================================================
 */

import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { getImage } from '../api/imagingApi';
import { draftReport } from '../api/reportApi';
import { ErrorBanner, PageHeader, Spinner } from '../components/Feedback';
import { TextAreaField } from '../components/FormField';
import { useToast } from '../components/useToast';
import { formatDateTime, humanize } from '../lib/format';
import type { ApiError } from '../types/common';
import type { ImageResponse } from '../types/imaging';

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const MAX_DIAGNOSIS_LENGTH = 500;

export function ReportDraftPage() {
  const [params] = useSearchParams();
  const imageId = params.get('imageId') ?? '';
  const validImageId = UUID_PATTERN.test(imageId);
  const navigate = useNavigate();
  const { notify } = useToast();
  const [image, setImage] = useState<ImageResponse | null>(null);
  const [loadError, setLoadError] = useState<ApiError | null>(null);
  const [findings, setFindings] = useState('');
  const [diagnosis, setDiagnosis] = useState('');
  const [error, setError] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!validImageId) return undefined;
    let cancelled = false;
    getImage(imageId)
      .then((found) => !cancelled && setImage(found))
      .catch((failure: unknown) => !cancelled && setLoadError(failure as ApiError));
    return () => {
      cancelled = true;
    };
  }, [imageId, validImageId]);

  if (!validImageId) {
    return (
      <>
        <PageHeader title="Draft report" />
        <ErrorBanner error={{ status: 400, error: 'Bad Request', message: 'Open this page from an uploaded image (the image ID is missing).' }} />
        <Link to="/radiology/upload" className="btn-secondary">
          Upload an image
        </Link>
      </>
    );
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!findings.trim() || !diagnosis.trim()) {
      setError({
        status: 400,
        error: 'Bad Request',
        message: 'Enter both findings and diagnosis.',
        fieldErrors: {
          ...(findings.trim() ? {} : { findings: 'findings is required' }),
          ...(diagnosis.trim() ? {} : { diagnosis: 'diagnosis is required' }),
        },
      });
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const report = await draftReport({ imageId, findings: findings.trim(), diagnosis: diagnosis.trim() }); // Traces: FR8
      notify('success', `Report ${report.id} drafted. A doctor can now confirm it.`);
      navigate(`/patients/${report.patientId}`);
    } catch (failure) {
      setError(failure as ApiError);
      setBusy(false);
    }
  };

  const fieldErrors = error?.fieldErrors ?? {};

  return (
    <>
      <PageHeader title="Draft report" />
      {loadError && <ErrorBanner error={loadError} />}
      {!image && !loadError && <Spinner label="Loading image details" />}
      {image && (
        <section className="card mb-5 max-w-2xl text-sm" aria-label="Image">
          <p>
            <span className="font-medium">{humanize(image.modality)}</span> · {humanize(image.diseaseCategory)}
            {image.bodyPart && ` · ${image.bodyPart}`} · patient <span className="font-mono">{image.patientId}</span>
          </p>
          <p className="mt-1 text-slate-600">
            Uploaded {formatDateTime(image.uploadedAt)} · image <span className="font-mono">{image.id}</span>
          </p>
        </section>
      )}
      <form onSubmit={submit} noValidate className="card max-w-2xl space-y-4">
        {error && <ErrorBanner error={{ ...error, fieldErrors: undefined }} />}
        <TextAreaField id="findings" label="Findings" rows={6} value={findings} onChange={setFindings} error={fieldErrors.findings} required />
        <TextAreaField
          id="diagnosis"
          label="Diagnosis"
          rows={3}
          value={diagnosis}
          onChange={setDiagnosis}
          error={fieldErrors.diagnosis}
          hint={`Up to ${MAX_DIAGNOSIS_LENGTH} characters`}
          required
        />
        <div className="flex gap-2">
          <button type="submit" className="btn-primary" disabled={busy || !image}>
            {busy ? 'Saving...' : 'Save draft report'}
          </button>
          {image && (
            <Link to={`/patients/${image.patientId}`} className="btn-secondary">
              Cancel
            </Link>
          )}
        </div>
      </form>
    </>
  );
}
