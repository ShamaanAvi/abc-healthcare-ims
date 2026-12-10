/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Outbound event port: announces drafted and confirmed reports
 *               (IDs and modality only, never findings) to the workflow.
 *  Design ref : CWK1 Fig. 5, TRD 7.8, TRD 9
 *  Traces to  : FR7, FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.messaging;

import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;

/** Program to this interface; {@link OutboxReportEventPublisher} stores them in the transactional outbox (ADR-P4). */
public interface ReportEventPublisher {

    /**
     * @param event routing key {@code report.drafted}
     */
    void publishReportDrafted(ReportDraftedEvent event);

    /**
     * @param event routing key {@code report.confirmed}
     */
    void publishReportConfirmed(ReportConfirmedEvent event);
}
