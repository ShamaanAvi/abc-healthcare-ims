/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : TaskRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of POST /api/workflow/tasks. Only CONSULTATION may be
 *               recorded by hand; the other task types come from events.
 *  Design ref : TRD 7.7
 *  Traces to  : FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import uk.ac.kingston.ims.workflow.domain.TaskType;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;

/**
 * @param patientId patient ID (&gt;= 100000)
 * @param taskType  optional; must be CONSULTATION if given
 * @param notes     optional consultation notes
 */
public record TaskRequest(
        @NotNull @Min(100000) Long patientId,
        TaskType taskType,
        @Size(max = WorkflowTask.MAX_NOTES_LENGTH) String notes) {
}
