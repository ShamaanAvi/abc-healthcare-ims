/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxAuditPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : AuditPublisher that buffers audit events durably in the
 *               service's outbox, so a broker outage delays audit records
 *               instead of losing them. A change's audit event commits with
 *               the change; a refusal or failure (action DENIED or outcome
 *               not SUCCESS), or an event raised outside a read-write
 *               transaction, is stored in its own transaction so it
 *               survives the rollback of the refused request. If even the
 *               local write fails, the exception propagates and the request
 *               fails (fail closed): no protected action is served without
 *               its audit record.
 *  Design ref : ADR-P4 (transactional outbox), CWK1 Table 12 (audit)
 *  Traces to  : FR15, NFR2, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.outbox.EventOutbox;

import java.util.List;

/**
 * Audit events through the transactional outbox.
 */
public class OutboxAuditPublisher implements AuditPublisher {

    private final EventOutbox outbox;
    private final TransactionOperations newTransaction;

    /**
     * @param outbox         the service's outbox
     * @param newTransaction runs work in a new transaction (propagation REQUIRES_NEW)
     */
    public OutboxAuditPublisher(EventOutbox outbox, TransactionOperations newTransaction) {
        this.outbox = outbox;
        this.newTransaction = newTransaction;
    }

    /**
     * Stores the event for delivery to audit-service.
     *
     * @param event the event to publish
     * @throws RuntimeException if the event cannot be stored (the request then fails)
     */
    @Override
    public void publish(AuditEvent event) {
        String routingKey = EventRouting.auditRoutingKey(event.sourceService());
        if (joinsCurrentChange(event)) {
            outbox.enqueue(routingKey, event.eventId(), event); // commits or rolls back with the change
            return;
        }
        newTransaction.executeWithoutResult(status -> outbox.enqueue(routingKey, event.eventId(), event));
    }

    /**
     * Stores several read or denial events in one new transaction (e.g. one per patient in a
     * list result), so a large list costs one commit, not one per patient.
     *
     * @param events the events to publish
     * @throws RuntimeException if the events cannot be stored (none are kept; the request fails)
     */
    @Override
    public void publishAll(List<AuditEvent> events) {
        if (events.stream().anyMatch(OutboxAuditPublisher::joinsCurrentChange)) {
            events.forEach(this::publish); // successful changes keep their own commit rule
            return;
        }
        newTransaction.executeWithoutResult(status -> events.forEach(event ->
                outbox.enqueue(EventRouting.auditRoutingKey(event.sourceService()), event.eventId(), event)));
    }

    /**
     * Only a successful change joins the caller's transaction. A denial or failure is evidence
     * of the refusal itself and must survive the rollback that usually follows it.
     */
    private static boolean joinsCurrentChange(AuditEvent event) {
        return !AuditAction.DENIED.name().equals(event.action())
                && AuditEvent.OUTCOME_SUCCESS.equals(event.outcome())
                && TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isCurrentTransactionReadOnly();
    }
}
