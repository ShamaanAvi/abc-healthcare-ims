/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowTaskRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for workflow tasks: a patient's tasks
 *               in time order and the idempotency lookup by source event.
 *  Design ref : TRD 7.7
 *  Traces to  : FR7, FR12, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Repository pattern: persistence of {@link WorkflowTask}s. */
public interface WorkflowTaskRepository extends JpaRepository<WorkflowTask, Long> {

    /**
     * @param patientId patient ID
     * @return the patient's tasks, newest first
     */
    List<WorkflowTask> findByPatientIdOrderByTimestampDesc(Long patientId);

    /**
     * @param patientId patient ID
     * @return the patient's tasks, oldest first
     */
    List<WorkflowTask> findByPatientIdOrderByTimestampAsc(Long patientId);

    /**
     * @param sourceEventId ID of the event that created a task
     * @return that task, if the event was already processed
     */
    Optional<WorkflowTask> findBySourceEventId(UUID sourceEventId);
}
