/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : MessagingConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declares billing.tasks.q (bound to task.recorded) and its
 *               dead-letter queue billing.tasks.dlq.
 *  Design ref : TRD 7.9, TRD 9
 *  Traces to  : FR10, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.config;

import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import uk.ac.kingston.ims.common.config.ImsQueues;
import uk.ac.kingston.ims.common.events.EventRouting;

/** Broker topology owned by billing-service. */
@Configuration
public class MessagingConfig {

    /**
     * @return the queue, its DLQ and the binding
     */
    @Bean
    public Declarables billingQueue() {
        return ImsQueues.consumerQueue(EventRouting.BILLING_QUEUE, EventRouting.BILLING_DLQ,
                EventRouting.TASK_RECORDED);
    }
}
