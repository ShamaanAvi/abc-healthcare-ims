/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : MessagingConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declares workflow.events.q (bound to image.uploaded,
 *               report.drafted and report.confirmed) and its dead-letter
 *               queue workflow.events.dlq.
 *  Design ref : TRD 7.7, TRD 9
 *  Traces to  : FR7, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.config;

import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import uk.ac.kingston.ims.common.config.ImsQueues;
import uk.ac.kingston.ims.common.events.EventRouting;

/** Broker topology owned by workflow-service. */
@Configuration
public class MessagingConfig {

    /**
     * @return the queue, its DLQ and the three bindings
     */
    @Bean
    public Declarables workflowQueue() {
        return ImsQueues.consumerQueue(EventRouting.WORKFLOW_QUEUE, EventRouting.WORKFLOW_DLQ,
                EventRouting.IMAGE_UPLOADED, EventRouting.REPORT_DRAFTED, EventRouting.REPORT_CONFIRMED);
    }
}
