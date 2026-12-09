/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : ImagePreview.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Loads an image file with the JWT and shows it in a dialog
 *               (PNG / JPEG); DICOM files are offered as a download.
 *  Design ref : TRD 7.6 (GET /api/images/{id}/content), TRD 12
 *  Traces to  : FR5
 * ============================================================================
 */

import { useEffect, useState } from 'react';
import { fetchImageBlob, getImage } from '../api/imagingApi';
import { formatDateTime, humanize } from '../lib/format';
import type { ApiError } from '../types/common';
import type { ImageResponse } from '../types/imaging';
import { ErrorBanner, Spinner } from './Feedback';
import { Modal } from './Modal';

const BROWSER_IMAGE_TYPES = ['image/png', 'image/jpeg'];

interface Loaded {
  meta: ImageResponse;
  url: string;
}

export function ImagePreview({ imageId, onClose }: { imageId: string | null; onClose: () => void }) {
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [error, setError] = useState<ApiError | null>(null);

  useEffect(() => {
    if (!imageId) return undefined;
    let cancelled = false;
    let objectUrl: string | null = null;
    Promise.all([getImage(imageId), fetchImageBlob(imageId)])
      .then(([meta, blob]) => {
        objectUrl = URL.createObjectURL(blob);
        if (!cancelled) setLoaded({ meta, url: objectUrl });
      })
      .catch((failure: unknown) => {
        if (!cancelled) setError(failure as ApiError);
      });
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
      setLoaded(null);
      setError(null);
    };
  }, [imageId]);

  return (
    <Modal title="Image" open={imageId !== null} onClose={onClose}>
      {error && <ErrorBanner error={error} />}
      {!loaded && !error && <Spinner label="Loading image" />}
      {loaded && (
        <figure>
          {BROWSER_IMAGE_TYPES.includes(loaded.meta.contentType) ? (
            <img
              src={loaded.url}
              alt={`${humanize(loaded.meta.modality)} image, ${humanize(loaded.meta.diseaseCategory)}`}
              className="mx-auto max-h-[60vh] rounded bg-black"
            />
          ) : (
            <a href={loaded.url} download={loaded.meta.originalFilename ?? `${loaded.meta.id}.dcm`} className="btn-secondary">
              Download {loaded.meta.originalFilename ?? 'file'} (browser cannot display {loaded.meta.contentType})
            </a>
          )}
          <figcaption className="mt-3 text-sm text-slate-700">
            {humanize(loaded.meta.modality)} · {humanize(loaded.meta.diseaseCategory)}
            {loaded.meta.bodyPart && ` · ${loaded.meta.bodyPart}`} · uploaded {formatDateTime(loaded.meta.uploadedAt)}
          </figcaption>
        </figure>
      )}
    </Modal>
  );
}
