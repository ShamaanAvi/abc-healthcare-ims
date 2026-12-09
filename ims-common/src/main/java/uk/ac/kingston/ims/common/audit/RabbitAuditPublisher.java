/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RabbitAuditPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : AuditPublisher that sends events to the "ims.events" exchange
 *               with routing key audit.<service>, for audit-service to store.
 *  Design ref : CWK1 Fig. 2, TRD Section 5 and 9
 *  Traces to  : FR15, C-4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.EventRouting;

/** RabbitMQ implementation of {@link AuditPublisher}. */
public class RabbitAuditPublisher implements AuditPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitAuditPublisher.class);

    private final RabbitOperations rabbitOperations;

    /**
     * @param rabbitOperations template used to send messages
     */
    public RabbitAuditPublisher(RabbitOperations rabbitOperations) {
        this.rabbitOperations = rabbitOperations;
    }

    /**
     * Sends the event; logs (IDs only) and swallows broker failures.
     *
     * @param event the event to publish
     */
    @Override
    public void publish(AuditEvent event) {
        String routingKey = EventRouting.auditRoutingKey(event.sourceService());
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, routingKey, event);
            log.info("event=Audit action={} resourceType={} resourceId={} patientId={} outcome={}",
                    event.action(), event.resourceType(), event.resourceId(), event.patientId(), event.outcome());
        } catch (AmqpException brokerFailure) {
            log.warn("Audit event not published eventId={} action={} reason={}",
                    event.eventId(), event.action(), brokerFailure.getMessage());
        }
    }
}
