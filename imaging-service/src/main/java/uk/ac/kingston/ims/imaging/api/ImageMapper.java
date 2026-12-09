/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Converts MedicalImage entities to API records.
 *  Design ref : TRD 7.6
 *  Traces to  : FR5, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.api;

import org.springframework.data.domain.Page;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;

/** Static mapping helpers; no state. */
public final class ImageMapper {

    /** Base path of the image API (also used to build {@code contentUrl}). */
    public static final String BASE_PATH = "/api/images";

    private ImageMapper() {
        // static helpers only
    }

    /**
     * @param image entity
     * @return API representation (without the storage key)
     */
    public static ImageResponse toResponse(MedicalImage image) {
        return new ImageResponse(image.getId(), image.getPatientId(), image.getModality().name(),
                image.getDiseaseCategory().name(), image.getBodyPart(), image.getOriginalFilename(),
                image.getContentType(), image.getSizeBytes(), image.getUploadedBy(), image.getUploadedAt(),
                BASE_PATH + "/" + image.getId() + "/content");
    }

    /**
     * @param page page of entities
     * @return page of API records
     */
    public static PageResponse<ImageResponse> toPageResponse(Page<MedicalImage> page) {
        return PageResponse.of(page.getContent().stream().map(ImageMapper::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
