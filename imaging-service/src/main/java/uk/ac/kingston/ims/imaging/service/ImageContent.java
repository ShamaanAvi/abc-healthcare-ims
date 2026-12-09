/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageContent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : An image's metadata together with an open stream of its
 *               file, returned for GET /api/images/{id}/content.
 *  Design ref : TRD 7.6
 *  Traces to  : FR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import uk.ac.kingston.ims.imaging.domain.MedicalImage;

import java.io.InputStream;

/**
 * @param image  metadata (content type, size, file name)
 * @param stream file content; the caller must close it
 */
public record ImageContent(MedicalImage image, InputStream stream) {
}
