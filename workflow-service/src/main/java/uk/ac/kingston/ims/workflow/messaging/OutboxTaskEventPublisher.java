/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : OutboxTaskEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : TaskEventPublisher that stores TaskRecordedEvent in the
 *               service's transactional outbox, in the same transaction as
 *               the workflow task, so billing always hears about a recorded
 *               task. Replaces the direct RabbitTaskEventPublisher
 *               (Phase 8R R03).
 *  Design ref : CWK1 Fig. 4 and 5, ADR-P4, TRD 9
 *  Traces to  : FR7, FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.common.outbox.EventOutbox;

/** Outbox implementation of {@link TaskEventPublisher}. */
@Component
public class OutboxTaskEventPublisher implements TaskEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxTaskEventPublisher.class);

    private final EventOutbox outbox;

    /**
     * @param outbox the service's transactional outbox (ims-common)
     */
    public OutboxTaskEventPublisher(EventOutbox outbox) {
        this.outbox = outbox;
    }

    /**
     * Must be called inside the transaction that saves the task.
     */
    @Override
    public void publishTaskRecorded(TaskRecordedEvent event) {
        outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event); // Traces: FR10, ADR-P4
        log.info("event=TaskRecorded stored eventId={} taskId={} patientId={} taskType={} modality={}",
                event.eventId(), event.taskId(), event.patientId(), event.taskType(), event.modality());
    }
}
