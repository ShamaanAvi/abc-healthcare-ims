/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : imagingApi.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls to imaging-service: multipart upload, list, file download.
 *  Design ref : TRD 7.6, CWK1 Fig. 4 (upload sequence)
 *  Traces to  : FR5, FR6, FR13
 * ============================================================================
 */

import { http } from './http';
import type { PageResponse } from '../types/common';
import type { ImageResponse, ImageUploadForm } from '../types/imaging';

const BASE = '/api/images';

/** Upload timeout is longer than the default: files may be up to 50 MB. */
const UPLOAD_TIMEOUT_MS = 120_000;

/** `POST /api/images` as multipart/form-data. */
export async function uploadImage(file: File, form: ImageUploadForm): Promise<ImageResponse> {
  const body = new FormData();
  body.append('file', file);
  const params: Record<string, string | number> = {
    patientId: form.patientId,
    modality: form.modality,
    diseaseCategory: form.diseaseCategory,
  };
  if (form.bodyPart.trim()) {
    params.bodyPart = form.bodyPart.trim();
  }
  const { data } = await http.post<ImageResponse>(BASE, body, { params, timeout: UPLOAD_TIMEOUT_MS });
  return data;
}

export async function listImages(patientId: number): Promise<PageResponse<ImageResponse>> {
  const { data } = await http.get<PageResponse<ImageResponse>>(BASE, { params: { patientId, size: 100 } });
  return data;
}

export async function getImage(id: string): Promise<ImageResponse> {
  const { data } = await http.get<ImageResponse>(`${BASE}/${id}`);
  return data;
}

/** Downloads the file with the JWT (an <img src> cannot send the header). */
export async function fetchImageBlob(id: string): Promise<Blob> {
  const { data } = await http.get<Blob>(`${BASE}/${id}/content`, { responseType: 'blob' });
  return data;
}
