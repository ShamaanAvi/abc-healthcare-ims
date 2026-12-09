/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : TaskRecordedListener.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Consumes billing.tasks.q (task.recorded). Messages wait in
 *               the durable queue while billing is down and are charged when
 *               it comes back. A message that can never be priced is rejected
 *               without requeue; every failure ends in the DLQ after retries.
 *  Design ref : CWK1 Fig. 4 and 5 (Observer / pub-sub), TRD 7.9, TRD 9
 *  Traces to  : FR10, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.billing.service.BillingService;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;

/** Inbound event adapter: delegates to {@link BillingService#recordCharge}. */
@Component
public class TaskRecordedListener {

    private static final Logger log = LoggerFactory.getLogger(TaskRecordedListener.class);

    private final BillingService billingService;

    /**
     * @param billingService charging logic
     */
    public TaskRecordedListener(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * @param event task.recorded
     */
    @RabbitListener(queues = EventRouting.BILLING_QUEUE)
    public void onTaskRecorded(TaskRecordedEvent event) {
        log.info("event=TaskRecorded received eventId={} taskId={}", event.eventId(), event.taskId());
        try {
            billingService.recordCharge(event);
        } catch (DataIntegrityViolationException duplicate) { // unique task_id: concurrent copy of the same task
            log.info("Duplicate task ignored taskId={} (concurrent delivery)", event.taskId());
        } catch (IllegalArgumentException unpriceable) { // retrying cannot fix bad data
            throw new AmqpRejectAndDontRequeueException("Task " + event.taskId() + " cannot be priced", unpriceable);
        }
    }
}
