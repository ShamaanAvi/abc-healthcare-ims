/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageSpecifications.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Composable JPA Specifications for the image list filters:
 *               patient, modality, disease category and upload date range.
 *               A null argument means "no filter".
 *  Design ref : TRD 7.6 (GET /api/images filters)
 *  Traces to  : FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.repository;

import org.springframework.data.jpa.domain.Specification;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;

import java.time.Instant;

/** Static factory of filter predicates; combine with {@link Specification#allOf}. */
public final class ImageSpecifications {

    private static final String PATIENT_ID = "patientId";
    private static final String MODALITY = "modality";
    private static final String DISEASE_CATEGORY = "diseaseCategory";
    private static final String UPLOADED_AT = "uploadedAt";

    private ImageSpecifications() {
        // static factories only
    }

    /**
     * @param patientId patient ID, or null
     * @return images of that patient
     */
    public static Specification<MedicalImage> hasPatientId(Long patientId) {
        return (root, query, builder) -> patientId == null ? null : builder.equal(root.get(PATIENT_ID), patientId);
    }

    /**
     * @param modality modality, or null
     * @return images of that modality
     */
    public static Specification<MedicalImage> hasModality(ImageModality modality) {
        return (root, query, builder) -> modality == null ? null : builder.equal(root.get(MODALITY), modality);
    }

    /**
     * @param category disease category, or null
     * @return images in that category
     */
    public static Specification<MedicalImage> hasDiseaseCategory(DiseaseCategory category) {
        return (root, query, builder) -> category == null ? null
                : builder.equal(root.get(DISEASE_CATEGORY), category);
    }

    /**
     * @param from inclusive lower bound, or null
     * @return images uploaded at or after {@code from}
     */
    public static Specification<MedicalImage> uploadedFrom(Instant from) {
        return (root, query, builder) -> from == null ? null
                : builder.greaterThanOrEqualTo(root.get(UPLOADED_AT), from);
    }

    /**
     * @param toExclusive exclusive upper bound, or null
     * @return images uploaded before {@code toExclusive}
     */
    public static Specification<MedicalImage> uploadedBefore(Instant toExclusive) {
        return (root, query, builder) -> toExclusive == null ? null
                : builder.lessThan(root.get(UPLOADED_AT), toExclusive);
    }
}
