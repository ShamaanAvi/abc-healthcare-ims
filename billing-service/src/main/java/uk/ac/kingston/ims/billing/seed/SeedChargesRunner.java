/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : SeedChargesRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds the charges for the five seeded workflow tasks of demo
 *               patient 100000, priced by the real strategies: X-ray upload,
 *               review and confirmation 140.00 plus CT upload and review
 *               180.00, total 320.00. No events (TRD 10).
 *  Design ref : TRD 7.9, TRD 10, PRD Section 9
 *  Traces to  : FR10, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.billing.domain.Charge;
import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.TaskType;
import uk.ac.kingston.ims.billing.pricing.PricingStrategyFactory;
import uk.ac.kingston.ims.billing.repository.ChargeRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Seeds demo charges; switch off with {@code ims.seed.enabled=false}. */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedChargesRunner implements ApplicationRunner {

    public static final long PAUL_PATIENT_ID = 100000L;

    private static final Logger log = LoggerFactory.getLogger(SeedChargesRunner.class);

    /** One seeded workflow task (task IDs from the workflow seed). */
    private record SeedTask(long taskId, TaskType taskType, ImageModality modality, Instant timestamp) {
    }

    private static final List<SeedTask> SEED_TASKS = List.of(
            new SeedTask(1, TaskType.IMAGE_UPLOAD, ImageModality.XRAY, Instant.parse("2026-12-01T09:00:00Z")),
            new SeedTask(2, TaskType.IMAGE_REVIEW, ImageModality.XRAY, Instant.parse("2026-12-01T11:00:00Z")),
            new SeedTask(3, TaskType.REPORT_CONFIRMATION, ImageModality.XRAY, Instant.parse("2026-12-01T15:00:00Z")),
            new SeedTask(4, TaskType.IMAGE_UPLOAD, ImageModality.CT, Instant.parse("2026-12-02T10:30:00Z")),
            new SeedTask(5, TaskType.IMAGE_REVIEW, ImageModality.CT, Instant.parse("2026-12-02T13:00:00Z")));

    private final ChargeRepository chargeRepository;
    private final PricingStrategyFactory pricingStrategyFactory;

    /**
     * @param chargeRepository       charge persistence
     * @param pricingStrategyFactory prices each seed task like a live one
     */
    public SeedChargesRunner(ChargeRepository chargeRepository, PricingStrategyFactory pricingStrategyFactory) {
        this.chargeRepository = chargeRepository;
        this.pricingStrategyFactory = pricingStrategyFactory;
    }

    /**
     * Inserts the seed charges if the table is empty.
     *
     * @param args application arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        if (chargeRepository.count() > 0) {
            log.info("Seed skipped: charge already has data");
            return;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (SeedTask task : SEED_TASKS) {
            BigDecimal amount = pricingStrategyFactory.select(task.taskType(), task.modality())
                    .calculate(task.taskType());
            chargeRepository.save(Charge.forTask(task.taskId(), PAUL_PATIENT_ID, task.taskType(), task.modality(),
                    amount, task.timestamp()));
            total = total.add(amount);
        }
        log.info("Seeded {} charges for patient {} total={}", SEED_TASKS.size(), PAUL_PATIENT_ID, total);
    }
}
