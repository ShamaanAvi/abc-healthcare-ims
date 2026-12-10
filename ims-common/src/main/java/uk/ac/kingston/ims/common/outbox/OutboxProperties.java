/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxProperties.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Settings of the transactional outbox (ims.outbox.*): relay
 *               interval, batch size, confirmation timeout, retry backoff,
 *               failure alerting and retention of sent events.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Outbox settings. Every value has a default, so services need no configuration.
 *
 * @param pollInterval          relay run interval when no commit wakes it (default 1 s)
 * @param batchSize             rows locked and sent per transaction (default 50)
 * @param confirmTimeout        wait for the broker's publisher confirmation (default 5 s)
 * @param initialBackoff        wait after the first failed attempt; doubles each time (default 1 s)
 * @param maxBackoff            longest wait between attempts (default 60 s)
 * @param alertAfterAttempts    failed attempts after which each failure logs at ERROR (default 5)
 * @param backlogWarnAge        an unsent event older than this is reported at ERROR (default 2 min)
 * @param backlogReportInterval how often the backlog report may repeat (default 1 min)
 * @param retention             sent events kept for this long, for diagnosis (default 7 days)
 * @param cleanupInterval       how often old sent events are deleted (default 1 h)
 */
@ConfigurationProperties(prefix = "ims.outbox")
public record OutboxProperties(@DefaultValue("1s") Duration pollInterval,
                               @DefaultValue("50") int batchSize,
                               @DefaultValue("5s") Duration confirmTimeout,
                               @DefaultValue("1s") Duration initialBackoff,
                               @DefaultValue("60s") Duration maxBackoff,
                               @DefaultValue("5") int alertAfterAttempts,
                               @DefaultValue("2m") Duration backlogWarnAge,
                               @DefaultValue("1m") Duration backlogReportInterval,
                               @DefaultValue("7d") Duration retention,
                               @DefaultValue("1h") Duration cleanupInterval) {
}
