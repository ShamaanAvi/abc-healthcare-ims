/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : RabbitTaskEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Sends TaskRecordedEvent to ims.events with routing key
 *               task.recorded. Logs IDs only.
 *  Design ref : TRD 9, TRD 16
 *  Traces to  : FR7, FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;

/** RabbitMQ implementation of {@link TaskEventPublisher}. */
@Component
public class RabbitTaskEventPublisher implements TaskEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitTaskEventPublisher.class);

    private final RabbitOperations rabbitOperations;

    /**
     * @param rabbitOperations Boot-configured RabbitTemplate (JSON converter from ims-common)
     */
    public RabbitTaskEventPublisher(RabbitOperations rabbitOperations) {
        this.rabbitOperations = rabbitOperations;
    }

    /**
     * Called after the task commit. A broker failure here propagates: when the
     * task came from an event, the listener's retry and DLQ take over.
     */
    @Override
    public void publishTaskRecorded(TaskRecordedEvent event) {
        rabbitOperations.convertAndSend(EventRouting.EXCHANGE, EventRouting.TASK_RECORDED, event);
        log.info("event=TaskRecorded taskId={} patientId={} taskType={} modality={}",
                event.taskId(), event.patientId(), event.taskType(), event.modality());
    }
}
