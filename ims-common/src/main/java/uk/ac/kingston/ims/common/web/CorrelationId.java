/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : CorrelationId.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Header and logging-context names for the request correlation
 *               ID that the gateway creates and every service logs and
 *               forwards. Plain constants, usable from servlet and reactive
 *               code alike.
 *  Design ref : TRD Section 16 (observability)
 *  Traces to  : NFR-Q2 (correlationId in ApiError), S-3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.web;

/** Names used to carry one ID across a request's journey through the services. */
public final class CorrelationId {

    /** HTTP header (and AMQP header) carrying the correlation ID. */
    public static final String HEADER = "X-Correlation-Id";

    /** SLF4J MDC key; log patterns print it with {@code %X{correlationId}}. */
    public static final String MDC_KEY = "correlationId";

    private CorrelationId() {
        // constants only
    }
}
