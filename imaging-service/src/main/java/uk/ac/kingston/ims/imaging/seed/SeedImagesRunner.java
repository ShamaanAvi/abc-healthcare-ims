/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : SeedImagesRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds one X-ray and one CT image for demo patient 100000:
 *               copies the synthetic PNGs from /seed/images into
 *               ImageStorage and inserts their metadata with fixed IDs and
 *               times. No events are published (TRD 10: deterministic seeds).
 *  Design ref : TRD 7.6, TRD 10, PRD Section 9
 *  Traces to  : FR5, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;
import uk.ac.kingston.ims.imaging.repository.MedicalImageRepository;
import uk.ac.kingston.ims.imaging.service.ImageFileValidator;
import uk.ac.kingston.ims.imaging.storage.ImageStorage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Seeds demo images; switch off with {@code ims.seed.enabled=false}. */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedImagesRunner implements ApplicationRunner {

    /** Fixed IDs, reused by the diagnosis, workflow and billing seeds. */
    public static final UUID XRAY_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000101");
    public static final UUID CT_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000102");
    public static final long PAUL_PATIENT_ID = 100000L;
    public static final long RAJ_RADIOLOGIST_STAFF_ID = 500001L;

    private static final Logger log = LoggerFactory.getLogger(SeedImagesRunner.class);

    /** One seed image: metadata plus the file name under the seed directory. */
    private record SeedImage(UUID id, String fileName, ImageModality modality, DiseaseCategory category,
                             String bodyPart, Instant uploadedAt) {
    }

    private static final List<SeedImage> SEED_IMAGES = List.of(
            new SeedImage(XRAY_IMAGE_ID, "xray-chest-sample.png", ImageModality.XRAY, DiseaseCategory.OTHER,
                    "Chest", Instant.parse("2026-12-01T09:00:00Z")),
            new SeedImage(CT_IMAGE_ID, "ct-lung-sample.png", ImageModality.CT, DiseaseCategory.LUNG_CANCER,
                    "Chest", Instant.parse("2026-12-02T10:30:00Z")));

    private final MedicalImageRepository imageRepository;
    private final ImageStorage imageStorage;
    private final Path seedDirectory;

    /**
     * @param imageRepository metadata persistence
     * @param imageStorage    file storage
     * @param seedDirectory   folder with the synthetic sample files ({@code ims.seed.images-dir})
     */
    public SeedImagesRunner(MedicalImageRepository imageRepository, ImageStorage imageStorage,
                            @Value("${ims.seed.images-dir:/seed/images}") Path seedDirectory) {
        this.imageRepository = imageRepository;
        this.imageStorage = imageStorage;
        this.seedDirectory = seedDirectory;
    }

    /**
     * Inserts the seed images if, and only if, the table is empty. A missing
     * sample file skips that image with a warning (the service still starts).
     *
     * @param args application arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        if (imageRepository.count() > 0) {
            log.info("Seed skipped: medical_image already has data");
            return;
        }
        int seeded = 0;
        for (SeedImage seedImage : SEED_IMAGES) {
            Path file = seedDirectory.resolve(seedImage.fileName());
            if (!Files.isRegularFile(file)) {
                log.warn("Seed image file missing, skipped imageId={} file={}", seedImage.id(), seedImage.fileName());
                continue;
            }
            try (InputStream data = Files.newInputStream(file)) {
                long size = Files.size(file);
                MedicalImage image = MedicalImage.withId(seedImage.id(), PAUL_PATIENT_ID, seedImage.modality(),
                        seedImage.category(), seedImage.bodyPart(), seedImage.fileName(), ImageFileValidator.PNG,
                        size, RAJ_RADIOLOGIST_STAFF_ID, seedImage.uploadedAt());
                imageStorage.store(image.getStorageKey(), data, size, image.getContentType());
                imageRepository.save(image);
                seeded++;
            } catch (IOException ioFailure) {
                log.warn("Seed image could not be read imageId={} reason={}", seedImage.id(), ioFailure.getMessage());
            }
        }
        log.info("Seeded {} demo images for patientId={}", seeded, PAUL_PATIENT_ID);
    }
}
