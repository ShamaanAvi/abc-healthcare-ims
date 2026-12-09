/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : RadiologyUploadPage.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Upload and classify an image: choose the patient, the file,
 *               modality and disease category; on success offer the report
 *               draft for that image.
 *  Design ref : TRD 12 (/radiology/upload), CWK1 Fig. 4 (upload sequence), PRD 10 step 3
 *  Traces to  : FR5, FR6
 * ============================================================================
 */

import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import { uploadImage } from '../api/imagingApi';
import { useSession } from '../auth/useAuth';
import { ErrorBanner, PageHeader } from '../components/Feedback';
import { SelectField, TextField } from '../components/FormField';
import { PatientPicker } from '../components/PatientPicker';
import { useToast } from '../components/useToast';
import { humanize } from '../lib/format';
import { checkImageFile } from '../lib/imageFile';
import type { ApiError } from '../types/common';
import {
  ACCEPTED_IMAGE_TYPES,
  DISEASE_CATEGORIES,
  IMAGE_MODALITIES,
  type DiseaseCategory,
  type ImageModality,
  type ImageResponse,
} from '../types/imaging';
import type { PatientResponse } from '../types/patient';

type FieldErrors = Partial<Record<'patient' | 'file' | 'modality' | 'diseaseCategory', string>>;

export function RadiologyUploadPage() {
  const session = useSession();
  const { notify } = useToast();
  const [patient, setPatient] = useState<PatientResponse | null>(null);
  const [file, setFile] = useState<File | null>(null);
  const [modality, setModality] = useState<ImageModality | ''>('');
  const [diseaseCategory, setDiseaseCategory] = useState<DiseaseCategory | ''>('');
  const [bodyPart, setBodyPart] = useState('');
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [error, setError] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);
  const [uploaded, setUploaded] = useState<ImageResponse | null>(null);
  const [fileInputKey, setFileInputKey] = useState(0);

  const validate = (): FieldErrors => {
    const errors: FieldErrors = {};
    if (!patient) errors.patient = 'Choose the patient.';
    if (!file) errors.file = 'Choose an image file.';
    else {
      const fileProblem = checkImageFile(file);
      if (fileProblem) errors.file = fileProblem;
    }
    if (!modality) errors.modality = 'Choose the modality.'; // Traces: FR6
    if (!diseaseCategory) errors.diseaseCategory = 'Choose the disease category.';
    return errors;
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const errors = validate();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0 || !patient || !file || !modality || !diseaseCategory) return;
    setBusy(true);
    setError(null);
    try {
      const image = await uploadImage(file, { patientId: patient.id, modality, diseaseCategory, bodyPart }); // Traces: FR5
      setUploaded(image);
      notify('success', `${humanize(image.modality)} image uploaded for patient ${image.patientId}.`);
      setFile(null);
      setFileInputKey((key) => key + 1);
      setBodyPart('');
    } catch (failure) {
      setError(failure as ApiError);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Upload image" />
      {uploaded && (
        <section role="status" className="card mb-6 border-emerald-300 bg-emerald-50">
          <h2 className="font-semibold text-emerald-900">Image stored</h2>
          <p className="mt-1 text-sm text-emerald-900">
            {humanize(uploaded.modality)}, {humanize(uploaded.diseaseCategory)} for patient {uploaded.patientId}. Image ID{' '}
            <span className="font-mono">{uploaded.id}</span>.
          </p>
          <div className="mt-3 flex flex-wrap gap-3">
            {session.role === 'RADIOLOGIST' && (
              <Link to={`/radiology/reports/new?imageId=${uploaded.id}`} className="btn-primary">
                Draft report for this image
              </Link>
            )}
            <Link to={`/patients/${uploaded.patientId}`} className="btn-secondary">
              Open patient history
            </Link>
          </div>
        </section>
      )}
      <form onSubmit={submit} noValidate className="card max-w-2xl space-y-5">
        {error && <ErrorBanner error={error} />}
        <PatientPicker selected={patient} onSelect={setPatient} error={fieldErrors.patient} />
        <div>
          <label htmlFor="image-file" className="field-label">
            Image file<span className="text-red-700"> *</span>
          </label>
          <input
            key={fileInputKey}
            id="image-file"
            type="file"
            accept={ACCEPTED_IMAGE_TYPES}
            className="field-input"
            onChange={(event) => setFile(event.target.files?.[0] ?? null)}
            aria-invalid={fieldErrors.file ? true : undefined}
            aria-describedby="image-file-hint"
          />
          <p id="image-file-hint" className="mt-1 text-xs text-slate-600">
            PNG, JPEG or DICOM, up to 50 MB. Synthetic images only.
          </p>
          {fieldErrors.file && <p className="mt-1 text-xs text-red-700">{fieldErrors.file}</p>}
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField<ImageModality>
            id="modality"
            label="Modality"
            value={modality}
            options={IMAGE_MODALITIES}
            renderOption={humanize}
            placeholder="Choose..."
            onChange={setModality}
            error={fieldErrors.modality}
            required
          />
          <SelectField<DiseaseCategory>
            id="diseaseCategory"
            label="Disease category"
            value={diseaseCategory}
            options={DISEASE_CATEGORIES}
            renderOption={humanize}
            placeholder="Choose..."
            onChange={setDiseaseCategory}
            error={fieldErrors.diseaseCategory}
            required
          />
        </div>
        <TextField id="bodyPart" label="Body part" value={bodyPart} onChange={setBodyPart} hint="Optional, e.g. chest" />
        <button type="submit" className="btn-primary" disabled={busy}>
          {busy ? 'Uploading...' : 'Upload and classify'}
        </button>
      </form>
    </>
  );
}
