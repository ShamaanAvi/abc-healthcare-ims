/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : TaskEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Outbound event port: announces that a workflow task was
 *               recorded, so billing can charge for it.
 *  Design ref : CWK1 Fig. 4 and 5, TRD 7.7, TRD 9
 *  Traces to  : FR7, FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.messaging;

import uk.ac.kingston.ims.common.events.TaskRecordedEvent;

/** Program to this interface; {@link OutboxTaskEventPublisher} stores it in the transactional outbox (ADR-P4). */
public interface TaskEventPublisher {

    /**
     * @param event the task event (routing key {@code task.recorded})
     */
    void publishTaskRecorded(TaskRecordedEvent event);
}
