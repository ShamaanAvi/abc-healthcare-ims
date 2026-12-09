/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : TestImages.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Tiny synthetic file contents with valid PNG, JPEG and DICOM
 *               signatures, plus a fake "image" that is really text.
 *  Design ref : TRD 15
 *  Traces to  : FR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.support;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Test data only; not real images. */
public final class TestImages {

    private TestImages() {
    }

    /** @return bytes starting with the PNG signature */
    public static byte[] png() {
        byte[] bytes = Arrays.copyOf(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}, 64);
        bytes[63] = 7;
        return bytes;
    }

    /** @return bytes starting with the JPEG signature */
    public static byte[] jpeg() {
        return Arrays.copyOf(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}, 64);
    }

    /** @return 128 zero bytes, "DICM", then data */
    public static byte[] dicom() {
        byte[] bytes = new byte[200];
        System.arraycopy("DICM".getBytes(StandardCharsets.US_ASCII), 0, bytes, 128, 4);
        return bytes;
    }

    /** @return HTML pretending to be a PNG */
    public static byte[] fakePng() {
        return "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
    }
}
