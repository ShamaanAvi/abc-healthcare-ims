/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : OutboxReportEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : ReportEventPublisher that stores ReportDraftedEvent and
 *               ReportConfirmedEvent in the service's transactional outbox,
 *               in the same transaction as the report change. The relay
 *               sends them once committed, retrying until RabbitMQ confirms.
 *               Replaces the direct RabbitReportEventPublisher (Phase 8R R03).
 *  Design ref : CWK1 Fig. 4 and 5, ADR-P4, TRD 9
 *  Traces to  : FR7, FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.outbox.EventOutbox;

/** Outbox implementation of {@link ReportEventPublisher}. */
@Component
public class OutboxReportEventPublisher implements ReportEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxReportEventPublisher.class);

    private final EventOutbox outbox;

    /**
     * @param outbox the service's transactional outbox (ims-common)
     */
    public OutboxReportEventPublisher(EventOutbox outbox) {
        this.outbox = outbox;
    }

    /**
     * Must be called inside the transaction that saves the draft.
     */
    @Override
    public void publishReportDrafted(ReportDraftedEvent event) {
        outbox.enqueue(EventRouting.REPORT_DRAFTED, event.eventId(), event); // Traces: FR7, ADR-P4
        log.info("event={} stored reportId={} eventId={}", EventRouting.REPORT_DRAFTED, event.reportId(),
                event.eventId());
    }

    /**
     * Must be called inside the transaction that confirms the report.
     */
    @Override
    public void publishReportConfirmed(ReportConfirmedEvent event) {
        outbox.enqueue(EventRouting.REPORT_CONFIRMED, event.eventId(), event); // Traces: FR7, ADR-P4
        log.info("event={} stored reportId={} eventId={}", EventRouting.REPORT_CONFIRMED, event.reportId(),
                event.eventId());
    }
}
