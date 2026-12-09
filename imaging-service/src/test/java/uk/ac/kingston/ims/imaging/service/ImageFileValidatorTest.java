/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : ImageFileValidatorTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the upload checks: accepted types, signature
 *               mismatch, unsupported type, empty and oversized files.
 *  Design ref : TRD 7.6
 *  Traces to  : FR5, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;
import uk.ac.kingston.ims.imaging.support.TestImages;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageFileValidatorTest {

    private final ImageFileValidator validator = new ImageFileValidator();

    private static ImageUpload upload(byte[] bytes, String filename, String contentType, long size) {
        return new ImageUpload(new ByteArrayResource(bytes), filename, contentType, size, 100000L,
                ImageModality.CT, DiseaseCategory.LUNG_CANCER, null);
    }

    private static ImageUpload upload(byte[] bytes, String filename, String contentType) {
        return upload(bytes, filename, contentType, bytes.length);
    }

    @Test
    void acceptsPngJpegAndDicom() {
        assertThat(validator.validate(upload(TestImages.png(), "a.png", "image/png"))).isEqualTo("image/png");
        assertThat(validator.validate(upload(TestImages.jpeg(), "a.jpg", "image/jpg"))).isEqualTo("image/jpeg");
        assertThat(validator.validate(upload(TestImages.dicom(), "scan.DCM", "application/octet-stream")))
                .isEqualTo("application/dicom");
    }

    @Test
    void rejectsFileWhoseBytesDoNotMatchItsType() {
        assertThatThrownBy(() -> validator.validate(upload(TestImages.fakePng(), "evil.png", "image/png")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("does not match");
    }

    @Test
    void rejectsUnsupportedType() {
        assertThatThrownBy(() -> validator.validate(upload(TestImages.png(), "a.gif", "image/gif")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Only PNG, JPEG and DICOM");
    }

    @Test
    void rejectsEmptyAndOversizedFiles() {
        assertThatThrownBy(() -> validator.validate(upload(new byte[0], "a.png", "image/png")))
                .isInstanceOf(ValidationException.class).hasMessage("The image file is empty");
        assertThatThrownBy(() -> validator.validate(
                upload(TestImages.png(), "a.png", "image/png", ImageFileValidator.MAX_SIZE_BYTES + 1)))
                .isInstanceOf(ValidationException.class).hasMessage("The image file is larger than 50 MB");
    }
}
