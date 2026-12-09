/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : imageFile.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Client-side checks on the chosen file before upload (type by
 *               extension, size); the server checks again by content.
 *  Design ref : TRD 7.6 (png, jpg, dcm; 50 MB), CWK1 Fig. 4
 *  Traces to  : FR5
 * ============================================================================
 */

import { MAX_IMAGE_BYTES } from '../types/imaging';

const ALLOWED_EXTENSIONS = ['png', 'jpg', 'jpeg', 'dcm'];

/**
 * @param file the chosen file
 * @returns an error message, or null when the file may be sent
 */
export function checkImageFile(file: File): string | null {
  const extension = file.name.includes('.') ? file.name.split('.').pop()?.toLowerCase() : undefined;
  if (!extension || !ALLOWED_EXTENSIONS.includes(extension)) {
    return 'Choose a PNG, JPEG or DICOM (.dcm) file.';
  }
  if (file.size === 0) {
    return 'The file is empty.';
  }
  if (file.size > MAX_IMAGE_BYTES) {
    return 'The file is larger than 50 MB.';
  }
  return null;
}
