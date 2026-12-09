/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : RabbitReportEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Sends report events to ims.events. A broker failure is
 *               logged (IDs only) and does not undo the saved report: the
 *               report is the record, the event only drives timeline and
 *               billing (outbox pattern noted as future work).
 *  Design ref : TRD 9, TRD 16
 *  Traces to  : FR7, FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;

/** RabbitMQ implementation of {@link ReportEventPublisher}. */
@Component
public class RabbitReportEventPublisher implements ReportEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitReportEventPublisher.class);

    private final RabbitOperations rabbitOperations;

    /**
     * @param rabbitOperations Boot-configured RabbitTemplate (JSON converter from ims-common)
     */
    public RabbitReportEventPublisher(RabbitOperations rabbitOperations) {
        this.rabbitOperations = rabbitOperations;
    }

    @Override
    public void publishReportDrafted(ReportDraftedEvent event) {
        send(EventRouting.REPORT_DRAFTED, event, event.reportId(), event.eventId().toString());
    }

    @Override
    public void publishReportConfirmed(ReportConfirmedEvent event) {
        send(EventRouting.REPORT_CONFIRMED, event, event.reportId(), event.eventId().toString());
    }

    private void send(String routingKey, Object event, long reportId, String eventId) {
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, routingKey, event);
            log.info("event={} reportId={} eventId={}", routingKey, reportId, eventId);
        } catch (AmqpException brokerFailure) {
            log.error("Event NOT published event={} reportId={} eventId={} reason={}", routingKey, reportId, eventId,
                    brokerFailure.getMessage());
        }
    }
}
