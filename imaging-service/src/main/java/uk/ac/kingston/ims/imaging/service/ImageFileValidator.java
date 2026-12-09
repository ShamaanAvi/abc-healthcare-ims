/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageFileValidator.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Checks an uploaded file before it is stored: not empty, at
 *               most 50 MB, declared type PNG, JPEG or DICOM, and the file's
 *               first bytes match that type (a renamed file is rejected).
 *  Design ref : TRD 7.6 (validate type and size)
 *  Traces to  : FR5, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

/** Selection on the declared type, then a signature ("magic bytes") check. */
@Component
public class ImageFileValidator {

    /** Upload limit; matches the gateway RequestSize filter. */
    public static final long MAX_SIZE_BYTES = 50L * 1024 * 1024;

    public static final String PNG = "image/png";
    public static final String JPEG = "image/jpeg";
    public static final String DICOM = "application/dicom";

    private static final String DICOM_EXTENSION = ".dcm";
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    /** DICOM Part 10 files: 128-byte preamble, then "DICM". */
    private static final int DICOM_PREAMBLE_LENGTH = 128;
    private static final byte[] DICOM_SIGNATURE = {'D', 'I', 'C', 'M'};
    private static final int HEADER_LENGTH = DICOM_PREAMBLE_LENGTH + DICOM_SIGNATURE.length;

    /**
     * @param upload the upload to check
     * @return the canonical MIME type to store (png, jpeg or dicom)
     * @throws ValidationException if the file is empty, too large, of another type or does not match its type (400)
     */
    public String validate(ImageUpload upload) {
        if (upload.sizeBytes() <= 0) {
            throw new ValidationException("The image file is empty");
        }
        if (upload.sizeBytes() > MAX_SIZE_BYTES) { // Traces: FR5 (size limit)
            throw new ValidationException("The image file is larger than 50 MB");
        }
        String declaredType = declaredType(upload);
        byte[] header = readHeader(upload);
        boolean signatureMatches = switch (declaredType) { // Traces: FR5 (type check)
            case PNG -> startsWith(header, 0, PNG_SIGNATURE);
            case JPEG -> startsWith(header, 0, JPEG_SIGNATURE);
            case DICOM -> startsWith(header, DICOM_PREAMBLE_LENGTH, DICOM_SIGNATURE);
            default -> throw new ValidationException("Only PNG, JPEG and DICOM images are accepted");
        };
        if (!signatureMatches) {
            throw new ValidationException("The file content does not match its type " + declaredType);
        }
        return declaredType;
    }

    /** Normalises the client's MIME type; a {@code .dcm} name means DICOM whatever the browser sent. */
    private static String declaredType(ImageUpload upload) {
        String filename = upload.originalFilename() == null ? "" : upload.originalFilename().toLowerCase(Locale.ROOT);
        if (filename.endsWith(DICOM_EXTENSION)) {
            return DICOM;
        }
        String contentType = upload.contentType() == null ? "" : upload.contentType().toLowerCase(Locale.ROOT);
        int parameterStart = contentType.indexOf(';');
        String baseType = (parameterStart >= 0 ? contentType.substring(0, parameterStart) : contentType).trim();
        return "image/jpg".equals(baseType) ? JPEG : baseType;
    }

    private static byte[] readHeader(ImageUpload upload) {
        try (InputStream stream = upload.content().getInputStream()) {
            return stream.readNBytes(HEADER_LENGTH);
        } catch (IOException ioFailure) {
            throw new ValidationException("The image file could not be read");
        }
    }

    private static boolean startsWith(byte[] header, int offset, byte[] signature) {
        return header.length >= offset + signature.length
                && Arrays.equals(header, offset, offset + signature.length, signature, 0, signature.length);
    }
}
