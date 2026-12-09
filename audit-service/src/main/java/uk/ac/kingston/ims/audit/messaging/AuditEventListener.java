/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditEventListener.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Consumes audit.q (audit events of every service). A
 *               malformed event is rejected without requeue and ends in
 *               audit.dlq; other failures are retried 3 times first.
 *  Design ref : CWK1 Fig. 2 (Observer / pub-sub), TRD 7.10, TRD 9
 *  Traces to  : FR15, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.audit.service.AuditService;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.EventRouting;

/** Inbound event adapter: delegates to {@link AuditService#record}. */
@Component
public class AuditEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);

    private final AuditService auditService;

    /**
     * @param auditService storing logic
     */
    public AuditEventListener(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * @param event audit.&lt;service&gt;
     */
    @RabbitListener(queues = EventRouting.AUDIT_QUEUE)
    public void onAuditEvent(AuditEvent event) {
        try {
            auditService.record(event);
        } catch (DataIntegrityViolationException duplicate) { // unique event_id: concurrent copy
            log.info("Duplicate audit event ignored eventId={} (concurrent delivery)", event.eventId());
        } catch (IllegalArgumentException malformed) { // retrying cannot fix bad data
            throw new AmqpRejectAndDontRequeueException("Malformed audit event " + event.eventId(), malformed);
        }
    }
}
