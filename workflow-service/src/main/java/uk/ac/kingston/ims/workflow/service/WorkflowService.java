/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business operations of the workflow service: turn domain
 *               events into tasks (idempotently), record consultations and
 *               show a patient's care timeline.
 *  Design ref : CWK1 Fig. 2 (IWorkflowAPI), Fig. 4 and 5, TRD 7.7
 *  Traces to  : FR7, FR12, FR13, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.service;

import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;

import java.util.List;

/** Program to this interface; {@link WorkflowServiceImpl} implements it. */
public interface WorkflowService {

    /**
     * Records an IMAGE_UPLOAD task (FR7).
     *
     * @param event the imaging event
     * @return the task, new or (for a redelivered event) the existing one
     */
    WorkflowTask recordImageUpload(ImageUploadedEvent event);

    /**
     * Records an IMAGE_REVIEW task when a radiologist drafts a report.
     *
     * @param event the diagnosis event
     * @return the task, new or existing
     */
    WorkflowTask recordImageReview(ReportDraftedEvent event);

    /**
     * Records a REPORT_CONFIRMATION task when a doctor confirms a report.
     *
     * @param event the diagnosis event
     * @return the task, new or existing
     */
    WorkflowTask recordReportConfirmation(ReportConfirmedEvent event);

    /**
     * Records a manual consultation for an active patient (FR16).
     *
     * @param patientId patient ID
     * @param notes     optional notes (never logged)
     * @return the saved task
     * @throws uk.ac.kingston.ims.common.error.NotFoundException          patient missing or inactive
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException patient-service unavailable
     */
    WorkflowTask recordConsultation(long patientId, String notes);

    /**
     * Lists a patient's tasks. A PATIENT caller may only list their own.
     *
     * @param patientId   patient ID, or null for a PATIENT caller (their own)
     * @param oldestFirst {@code true} for ascending time order
     * @return the tasks
     * @throws uk.ac.kingston.ims.common.error.ValidationException staff caller without patientId
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException  another patient's tasks
     */
    List<WorkflowTask> listTasks(Long patientId, boolean oldestFirst);

    /**
     * @param taskId task ID
     * @return the task
     * @throws uk.ac.kingston.ims.common.error.NotFoundException no such task
     */
    WorkflowTask getTask(long taskId);
}
