/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : RevocationSnapshotTrigger.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Inbound adapter that asks AuthService for a revocation
 *               snapshot every ims.revocation.snapshot-interval (30 s, first
 *               run at start-up) and whenever another instance's revocation
 *               consumer (re)starts and publishes a RevocationSnapshotRequest.
 *  Design ref : ADR-P6, TRD Section 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.auth.service.AuthService;
import uk.ac.kingston.ims.common.events.RevocationSnapshotRequest;

/** Decides when revocation snapshots are published; AuthService does the work. */
@Component
public class RevocationSnapshotTrigger {

    private static final Logger log = LoggerFactory.getLogger(RevocationSnapshotTrigger.class);

    private final AuthService authService;

    /**
     * @param authService publishes the snapshot
     */
    public RevocationSnapshotTrigger(AuthService authService) {
        this.authService = authService;
    }

    /** Periodic snapshot; the first one goes out as soon as the service starts. */
    @Scheduled(initialDelay = 0, fixedDelayString = "${ims.revocation.snapshot-interval:30s}")
    public void onSchedule() {
        authService.publishRevocationSnapshot();
    }

    /**
     * Answers an instance whose revocation consumer has just (re)started.
     *
     * @param request the request (its source is only logged)
     */
    @RabbitListener(queues = "#{@revocationRequestQueue.name}")
    public void onSnapshotRequest(RevocationSnapshotRequest request) {
        log.debug("Revocation snapshot requested by service={}", request.sourceService());
        authService.publishRevocationSnapshot();
    }
}
