/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageStorage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Component interface for storing image files. Callers never
 *               know whether files are on a local volume or in S3/MinIO
 *               (Adapter pattern; the implementation is chosen by profile).
 *  Design ref : CWK1 Fig. 3 (ImageStorage), TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import java.io.InputStream;

/** Program to this interface: {@link LocalImageStorage} (default) or {@link S3ImageStorage} (profile s3). */
public interface ImageStorage {

    /**
     * Stores a file, replacing any file with the same key.
     *
     * @param key         storage key, e.g. {@code images/2026/12/<uuid>}
     * @param data        file content; read fully, not closed by this method
     * @param size        content length in bytes
     * @param contentType MIME type
     * @return the key the file was stored under
     * @throws ImageStorageException if the file cannot be written
     */
    String store(String key, InputStream data, long size, String contentType);

    /**
     * Opens a stored file. The caller must close the stream.
     *
     * @param key storage key
     * @return the file content
     * @throws ImageStorageException if the file is missing or unreadable
     */
    InputStream load(String key);

    /**
     * Deletes a file; deleting a missing key is not an error.
     *
     * @param key storage key
     * @throws ImageStorageException if the file exists but cannot be deleted
     */
    void delete(String key);
}
