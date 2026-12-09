/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : imaging.ts
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Types for medical images and their classification.
 *  Design ref : CWK1 Fig. 3 (MedicalImage, ImageModality, DiseaseCategory), TRD 7.6
 *  Traces to  : FR5, FR6, FR13
 * ============================================================================
 */

export const IMAGE_MODALITIES = ['XRAY', 'CT', 'MRI'] as const;
export type ImageModality = (typeof IMAGE_MODALITIES)[number];

export const DISEASE_CATEGORIES = [
  'LUNG_CANCER',
  'BRAIN_CANCER',
  'BREAST_CANCER',
  'FRACTURE',
  'OTHER',
] as const;
export type DiseaseCategory = (typeof DISEASE_CATEGORIES)[number];

/** File types the imaging service accepts (FR5). */
export const ACCEPTED_IMAGE_TYPES = '.png,.jpg,.jpeg,.dcm';
export const MAX_IMAGE_BYTES = 50 * 1024 * 1024;

export interface ImageResponse {
  id: string;
  patientId: number;
  modality: ImageModality;
  diseaseCategory: DiseaseCategory;
  bodyPart: string | null;
  originalFilename: string | null;
  contentType: string;
  sizeBytes: number;
  uploadedBy: number;
  uploadedAt: string;
  contentUrl: string;
}

/** Fields of the multipart upload besides the file. */
export interface ImageUploadForm {
  patientId: number;
  modality: ImageModality;
  diseaseCategory: DiseaseCategory;
  bodyPart: string;
}
