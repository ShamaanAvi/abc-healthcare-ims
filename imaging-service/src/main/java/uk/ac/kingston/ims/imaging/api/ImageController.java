/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the imaging service (/api/images): multipart
 *               upload, filtered list, metadata and file streaming, with role
 *               checks. All rules live in ImageService.
 *  Design ref : CWK1 Fig. 2 (IImagingAPI), Fig. 4, Table 12, TRD 7.6
 *  Traces to  : FR4, FR5, FR6, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;
import uk.ac.kingston.ims.imaging.service.ImageContent;
import uk.ac.kingston.ims.imaging.service.ImageFilter;
import uk.ac.kingston.ims.imaging.service.ImageService;
import uk.ac.kingston.ims.imaging.service.ImageUpload;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** {@code /api/images}. Controllers never touch the repository or storage. */
@RestController
@RequestMapping(ImageMapper.BASE_PATH)
public class ImageController {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;
    static final String UPLOADED_AT = "uploadedAt";

    private final ImageService imageService;

    /**
     * @param imageService imaging business logic
     */
    public ImageController(ImageService imageService) {
        this.imageService = imageService;
    }

    /**
     * Uploads and classifies one image (CWK1 Fig. 4).
     *
     * @param file            PNG, JPEG or DICOM, at most 50 MB
     * @param patientId       active patient ID
     * @param modality        MRI, CT or XRAY
     * @param diseaseCategory LUNG_CANCER, BRAIN_CANCER, BREAST_CANCER, FRACTURE or OTHER
     * @param bodyPart        body part, optional
     * @return 201 with a Location header and the metadata
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('RADIOLOGIST','ADMIN')")
    @Operation(summary = "Upload and classify an image (RADIOLOGIST, ADMIN)")
    public ResponseEntity<ImageResponse> upload(@RequestPart("file") MultipartFile file,
                                                @RequestParam long patientId,
                                                @RequestParam ImageModality modality,
                                                @RequestParam DiseaseCategory diseaseCategory,
                                                @RequestParam(required = false) @Size(max = 60) String bodyPart) {
        MedicalImage image = imageService.upload(new ImageUpload(file, file.getOriginalFilename(),
                file.getContentType(), file.getSize(), patientId, modality, diseaseCategory, bodyPart));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(image.getId()).toUri();
        return ResponseEntity.created(location).body(ImageMapper.toResponse(image));
    }

    /**
     * Lists images, newest first. A PATIENT caller sees only their own.
     *
     * @param patientId       patient filter, optional
     * @param modality        modality filter, optional
     * @param diseaseCategory category filter, optional
     * @param from            first upload day (UTC, inclusive), optional
     * @param to              last upload day (UTC, inclusive), optional
     * @param page            zero-based page
     * @param size            page size, 1 to 100
     * @return one page of metadata
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "List images with filters (staff; patient: own only)")
    public PageResponse<ImageResponse> list(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) ImageModality modality,
            @RequestParam(required = false) DiseaseCategory diseaseCategory,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ValidationException("to must not be before from");
        }
        ImageFilter filter = new ImageFilter(patientId, modality, diseaseCategory, startOfDay(from),
                to == null ? null : startOfDay(to.plusDays(1)));
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, UPLOADED_AT));
        return ImageMapper.toPageResponse(imageService.listImages(filter, pageable));
    }

    /**
     * @param id image ID
     * @return the metadata
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "Get image metadata (staff; patient: own only)")
    public ImageResponse get(@PathVariable UUID id) {
        return ImageMapper.toResponse(imageService.getImage(id));
    }

    /**
     * Streams the file with its stored content type. {@code nosniff} (set by
     * Spring Security) stops browsers from treating it as anything else.
     *
     * @param id image ID
     * @return the file
     */
    @GetMapping("/{id}/content")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "Download the image file (staff; patient: own only)")
    public ResponseEntity<InputStreamResource> content(@PathVariable UUID id) {
        ImageContent content = imageService.openContent(id);
        MedicalImage image = content.image();
        String filename = image.getOriginalFilename() != null ? image.getOriginalFilename() : image.getId().toString();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .contentLength(image.getSizeBytes())
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(content.stream()));
    }

    private static Instant startOfDay(LocalDate day) {
        return day == null ? null : day.atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
