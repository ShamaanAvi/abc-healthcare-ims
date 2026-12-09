/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : MedicalImageTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of MedicalImage: storage key format without
 *               patient details, fresh IDs for uploads.
 *  Design ref : CWK1 Fig. 3 (MedicalImage), TRD 7.6
 *  Traces to  : FR5, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MedicalImageTest {

    @Test
    void storageKey_isYearMonthUuid_withoutPatientDetails() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000102");
        MedicalImage image = MedicalImage.withId(id, 100000L, ImageModality.CT, DiseaseCategory.LUNG_CANCER,
                "Chest", "ct.png", "image/png", 10, 500001L, Instant.parse("2026-03-02T10:30:00Z"));

        assertThat(image.getStorageKey()).isEqualTo("images/2026/03/00000000-0000-4000-8000-000000000102");
        assertThat(image.getStorageKey()).doesNotContain("100000");
    }

    @Test
    void newUpload_getsRandomIdAndCurrentTime() {
        Instant before = Instant.now();
        MedicalImage first = MedicalImage.newUpload(100000L, ImageModality.MRI, DiseaseCategory.BRAIN_CANCER,
                null, "a.png", "image/png", 1, 500001L);
        MedicalImage second = MedicalImage.newUpload(100000L, ImageModality.MRI, DiseaseCategory.BRAIN_CANCER,
                null, "a.png", "image/png", 1, 500001L);

        assertThat(first.getId()).isNotEqualTo(second.getId());
        assertThat(first.getUploadedAt()).isAfterOrEqualTo(before);
        assertThat(first.getStorageKey()).endsWith(first.getId().toString());
    }
}
