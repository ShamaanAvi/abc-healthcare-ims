/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the workflow service (/api/workflow/tasks):
 *               a patient's care timeline, one task, and manual
 *               consultations. All rules live in WorkflowService.
 *  Design ref : CWK1 Fig. 2 (IWorkflowAPI), Table 12, TRD 7.7
 *  Traces to  : FR4, FR12, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.workflow.domain.TaskType;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;
import uk.ac.kingston.ims.workflow.service.WorkflowService;

import java.net.URI;
import java.util.List;

/** {@code /api/workflow/tasks}. Controllers never touch the repository. */
@RestController
@RequestMapping(TaskMapper.BASE_PATH)
public class WorkflowController {

    static final String ORDER_ASC = "asc";
    static final String ORDER_DESC = "desc";

    private final WorkflowService workflowService;

    /**
     * @param workflowService workflow business logic
     */
    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    /**
     * A patient's tasks in time order (FR12 timeline). A PATIENT caller may omit
     * patientId and only ever sees their own.
     *
     * @param patientId patient ID (required for staff)
     * @param order     {@code desc} (newest first, default) or {@code asc}
     * @return the tasks
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "List a patient's workflow tasks (staff; patient: own only)")
    public List<TaskResponse> list(@RequestParam(required = false) Long patientId,
                                   @RequestParam(defaultValue = ORDER_DESC) String order) {
        boolean oldestFirst = switch (order.toLowerCase()) {
            case ORDER_ASC -> true;
            case ORDER_DESC -> false;
            default -> throw new ValidationException("order must be asc or desc");
        };
        return workflowService.listTasks(patientId, oldestFirst).stream().map(TaskMapper::toResponse).toList();
    }

    /**
     * @param id task ID
     * @return the task
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST')")
    @Operation(summary = "Get one workflow task (staff)")
    public TaskResponse get(@PathVariable long id) {
        return TaskMapper.toResponse(workflowService.getTask(id));
    }

    /**
     * Records a consultation (FR16). Other task types come from events only.
     *
     * @param request patient ID, optional task type (CONSULTATION) and notes
     * @return 201 with a Location header and the task
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','ADMIN')")
    @Operation(summary = "Record a consultation (DOCTOR, ADMIN)")
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskRequest request) {
        if (request.taskType() != null && request.taskType() != TaskType.CONSULTATION) { // Traces: FR16
            throw new ValidationException("Only CONSULTATION tasks can be recorded manually");
        }
        WorkflowTask task = workflowService.recordConsultation(request.patientId(), request.notes());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(task.getId()).toUri();
        return ResponseEntity.created(location).body(TaskMapper.toResponse(task));
    }
}
