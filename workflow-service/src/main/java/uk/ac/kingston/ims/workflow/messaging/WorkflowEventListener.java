/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowEventListener.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Consumes workflow.events.q. One handler per event type (the
 *               JSON converter picks the type from the __TypeId__ header).
 *               A failure is retried 3 times, then dead-lettered.
 *  Design ref : CWK1 Fig. 4 and 5 (Observer / pub-sub), TRD 7.7, TRD 9
 *  Traces to  : FR7, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.workflow.service.WorkflowService;

import java.util.UUID;

/** Inbound event adapter: delegates every event to {@link WorkflowService}. */
@Component
@RabbitListener(queues = EventRouting.WORKFLOW_QUEUE)
public class WorkflowEventListener {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEventListener.class);

    private final WorkflowService workflowService;

    /**
     * @param workflowService task recording logic
     */
    public WorkflowEventListener(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    /**
     * @param event image.uploaded
     */
    @RabbitHandler
    public void onImageUploaded(ImageUploadedEvent event) {
        log.info("event=ImageUploaded received eventId={} imageId={}", event.eventId(), event.imageId());
        recordOnce(event.eventId(), () -> workflowService.recordImageUpload(event));
    }

    /**
     * @param event report.drafted
     */
    @RabbitHandler
    public void onReportDrafted(ReportDraftedEvent event) {
        log.info("event=ReportDrafted received eventId={} reportId={}", event.eventId(), event.reportId());
        recordOnce(event.eventId(), () -> workflowService.recordImageReview(event));
    }

    /**
     * @param event report.confirmed
     */
    @RabbitHandler
    public void onReportConfirmed(ReportConfirmedEvent event) {
        log.info("event=ReportConfirmed received eventId={} reportId={}", event.eventId(), event.reportId());
        recordOnce(event.eventId(), () -> workflowService.recordReportConfirmation(event));
    }

    /**
     * Two copies of one event processed at the same moment: the unique
     * sourceEventId column rejects the second insert. That copy is a
     * duplicate, not a failure, so it is acknowledged instead of retried.
     */
    private void recordOnce(UUID eventId, Runnable recording) {
        try {
            recording.run();
        } catch (DataIntegrityViolationException duplicate) {
            log.info("Duplicate event ignored eventId={} (concurrent delivery)", eventId);
        }
    }
}
