/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageStorageException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown by ImageStorage implementations when a file cannot be
 *               written, read or deleted; becomes a 500 ApiError whose
 *               message never contains file system paths.
 *  Design ref : TRD 7.6, TRD 11
 *  Traces to  : FR5, C-7
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import uk.ac.kingston.ims.common.error.ImsException;

/** Storage failure (500). The cause is logged, never returned to the caller. */
public class ImageStorageException extends ImsException {

    /**
     * @param message caller-safe explanation
     * @param cause   underlying I/O or SDK exception
     */
    public ImageStorageException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * @param message caller-safe explanation
     */
    public ImageStorageException(String message) {
        super(message);
    }
}
