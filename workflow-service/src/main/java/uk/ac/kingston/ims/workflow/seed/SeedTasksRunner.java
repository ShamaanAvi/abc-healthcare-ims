/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : SeedTasksRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds the five tasks that the seeded images and reports
 *               imply for demo patient 100000, in time order (task IDs 1 to
 *               5 on an empty database; the billing seed charges them). No
 *               events are published (TRD 10: deterministic seeds).
 *  Design ref : TRD 7.7, TRD 10, PRD Section 9
 *  Traces to  : FR7, FR8, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.workflow.domain.TaskType;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;
import uk.ac.kingston.ims.workflow.repository.WorkflowTaskRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Seeds demo tasks; switch off with {@code ims.seed.enabled=false}. */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedTasksRunner implements ApplicationRunner {

    /** Image IDs from the imaging seed, report IDs from the diagnosis seed. */
    public static final UUID XRAY_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000101");
    public static final UUID CT_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000102");
    public static final long XRAY_REPORT_ID = 1L;
    public static final long CT_REPORT_ID = 2L;
    public static final long PAUL_PATIENT_ID = 100000L;
    public static final long RAJ_RADIOLOGIST_STAFF_ID = 500001L;
    public static final long DANA_DOCTOR_STAFF_ID = 500000L;

    private static final Logger log = LoggerFactory.getLogger(SeedTasksRunner.class);

    /** Fixed "source event" IDs, so the seed rows look like event-made tasks. */
    private static UUID seedEventId(int taskNumber) {
        return UUID.fromString(String.format("00000000-0000-4000-8000-0000000002%02d", taskNumber));
    }

    /** Fresh entities on every call: a saved entity must not be reused. */
    private static List<WorkflowTask> seedTasks() {
        return List.of(
                WorkflowTask.fromEvent(seedEventId(1), PAUL_PATIENT_ID, XRAY_IMAGE_ID, null, TaskType.IMAGE_UPLOAD,
                        "XRAY", RAJ_RADIOLOGIST_STAFF_ID, Instant.parse("2026-12-01T09:00:00Z")),
                WorkflowTask.fromEvent(seedEventId(2), PAUL_PATIENT_ID, XRAY_IMAGE_ID, XRAY_REPORT_ID,
                        TaskType.IMAGE_REVIEW, "XRAY", RAJ_RADIOLOGIST_STAFF_ID, Instant.parse("2026-12-01T11:00:00Z")),
                WorkflowTask.fromEvent(seedEventId(3), PAUL_PATIENT_ID, XRAY_IMAGE_ID, XRAY_REPORT_ID,
                        TaskType.REPORT_CONFIRMATION, "XRAY", DANA_DOCTOR_STAFF_ID,
                        Instant.parse("2026-12-01T15:00:00Z")),
                WorkflowTask.fromEvent(seedEventId(4), PAUL_PATIENT_ID, CT_IMAGE_ID, null, TaskType.IMAGE_UPLOAD,
                        "CT", RAJ_RADIOLOGIST_STAFF_ID, Instant.parse("2026-12-02T10:30:00Z")),
                WorkflowTask.fromEvent(seedEventId(5), PAUL_PATIENT_ID, CT_IMAGE_ID, CT_REPORT_ID,
                        TaskType.IMAGE_REVIEW, "CT", RAJ_RADIOLOGIST_STAFF_ID, Instant.parse("2026-12-02T13:00:00Z")));
    }

    private final WorkflowTaskRepository taskRepository;

    /**
     * @param taskRepository task persistence
     */
    public SeedTasksRunner(WorkflowTaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    /**
     * Inserts the seed tasks, one by one in order, if the table is empty.
     *
     * @param args application arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        if (taskRepository.count() > 0) {
            log.info("Seed skipped: workflow_task already has data");
            return;
        }
        long expectedId = 1;
        List<WorkflowTask> seedTasks = seedTasks();
        for (WorkflowTask seedTask : seedTasks) {
            WorkflowTask saved = taskRepository.save(seedTask);
            if (saved.getId() != expectedId) {
                log.warn("Seed task ID differs from the billing seed: expected={} actual={}", expectedId,
                        saved.getId());
            }
            expectedId++;
        }
        log.info("Seeded {} workflow tasks for patient {}", seedTasks.size(), PAUL_PATIENT_ID);
    }
}
