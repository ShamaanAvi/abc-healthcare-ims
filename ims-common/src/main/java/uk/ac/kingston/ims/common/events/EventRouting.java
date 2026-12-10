/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : EventRouting.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Single source of truth for the RabbitMQ exchange names and
 *               routing keys used by every service, so publishers and
 *               consumers can never drift apart.
 *  Design ref : CWK1 Fig. 2 (message broker "ims.events"), Fig. 4 and 5,
 *               TRD Section 1 and 9
 *  Traces to  : FR7, FR10, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

/**
 * Constants for the asynchronous messaging contract.
 *
 * <pre>
 *   imaging   --image.uploaded-->     workflow
 *   diagnosis --report.drafted-->     workflow
 *   diagnosis --report.confirmed-->   workflow
 *   workflow  --task.recorded-->      billing
 *   all       --audit.&lt;service&gt;-->   audit
 * </pre>
 */
public final class EventRouting {

    /** Durable topic exchange that carries every domain and audit event. */
    public static final String EXCHANGE = "ims.events";

    /** Dead-letter exchange; each consumer queue routes failed messages here. */
    public static final String DEAD_LETTER_EXCHANGE = "ims.dlx";

    /** Routing key for {@link ImageUploadedEvent}. */
    public static final String IMAGE_UPLOADED = "image.uploaded";

    /** Routing key for {@link ReportDraftedEvent}. */
    public static final String REPORT_DRAFTED = "report.drafted";

    /** Routing key for {@link ReportConfirmedEvent}. */
    public static final String REPORT_CONFIRMED = "report.confirmed";

    /** Routing key for {@link TaskRecordedEvent}. */
    public static final String TASK_RECORDED = "task.recorded";

    /** Prefix for {@link AuditEvent} routing keys; the service name is appended. */
    /** Routing key of {@link AccountDisabledEvent} (ADR-P6). */
    public static final String ACCOUNT_DISABLED = "account.disabled";

    /** Routing key of {@link RevokedAccountsSnapshot} (ADR-P6). */
    public static final String REVOCATION_SNAPSHOT = "account.revocations";

    /** Routing key of {@link RevocationSnapshotRequest} (ADR-P6). */
    public static final String REVOCATION_SNAPSHOT_REQUEST = "account.revocations.request";

    public static final String AUDIT_PREFIX = "audit.";

    /** Binding pattern that matches the audit events of every service. */
    public static final String AUDIT_ALL = AUDIT_PREFIX + "#";

    /** workflow-service queue: image.uploaded, report.drafted, report.confirmed. */
    public static final String WORKFLOW_QUEUE = "workflow.events.q";

    /** Dead-letter queue of {@link #WORKFLOW_QUEUE}. */
    public static final String WORKFLOW_DLQ = "workflow.events.dlq";

    /** billing-service queue: task.recorded. */
    public static final String BILLING_QUEUE = "billing.tasks.q";

    /** Dead-letter queue of {@link #BILLING_QUEUE}. */
    public static final String BILLING_DLQ = "billing.tasks.dlq";

    /** audit-service queue: audit.#. */
    public static final String AUDIT_QUEUE = "audit.q";

    /** Dead-letter queue of {@link #AUDIT_QUEUE}. */
    public static final String AUDIT_DLQ = "audit.dlq";

    private EventRouting() {
        // constants only
    }

    /**
     * Builds the audit routing key for a service, e.g. {@code audit.patient-service}.
     *
     * @param sourceService the publishing service's name
     * @return the routing key to publish the audit event with
     */
    public static String auditRoutingKey(String sourceService) {
        return AUDIT_PREFIX + sourceService;
    }
}
