/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : TaskMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Maps WorkflowTask entities to TaskResponse DTOs.
 *  Design ref : TRD 7.7
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import uk.ac.kingston.ims.workflow.domain.WorkflowTask;

/** Entity to DTO mapping; keeps JPA types out of the JSON contract. */
public final class TaskMapper {

    /** Base path of the workflow API. */
    public static final String BASE_PATH = "/api/workflow/tasks";

    private TaskMapper() {
        // static helper only
    }

    /**
     * @param task the entity
     * @return its JSON view
     */
    public static TaskResponse toResponse(WorkflowTask task) {
        return new TaskResponse(task.getId(), task.getPatientId(), task.getImageId(), task.getReportId(),
                task.getTaskType().name(), task.getModality(), task.getPerformedBy(), task.getTimestamp(),
                task.getNotes());
    }
}
