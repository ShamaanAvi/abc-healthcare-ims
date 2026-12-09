/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : MessagingConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declares audit.q (bound to audit.# so it receives the audit
 *               events of every service) and its dead-letter queue audit.dlq.
 *  Design ref : TRD 7.10, TRD 9
 *  Traces to  : FR15, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.config;

import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import uk.ac.kingston.ims.common.config.ImsQueues;
import uk.ac.kingston.ims.common.events.EventRouting;

/** Broker topology owned by audit-service. */
@Configuration
public class MessagingConfig {

    /**
     * @return the queue, its DLQ and the audit.# binding
     */
    @Bean
    public Declarables auditQueue() {
        return ImsQueues.consumerQueue(EventRouting.AUDIT_QUEUE, EventRouting.AUDIT_DLQ, EventRouting.AUDIT_ALL);
    }
}
