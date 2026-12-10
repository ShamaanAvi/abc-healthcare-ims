/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationEventListener.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Keeps this instance's InMemoryRevocationList up to date from
 *               auth-service events on a private, auto-deleted queue, and
 *               asks for a snapshot whenever its consumer (re)starts, so a
 *               new or reconnected instance is current within milliseconds.
 *  Design ref : ADR-P6, TRD Section 9 (Observer / publish-subscribe)
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.AsyncConsumerStartedEvent;
import org.springframework.context.event.EventListener;
import uk.ac.kingston.ims.common.events.AccountDisabledEvent;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.RevocationSnapshotRequest;
import uk.ac.kingston.ims.common.events.RevokedAccountsSnapshot;
import uk.ac.kingston.ims.common.security.InMemoryRevocationList;

import java.util.Arrays;

/**
 * Consumer of {@link AccountDisabledEvent} and {@link RevokedAccountsSnapshot}.
 */
@RabbitListener(id = RevocationEventListener.LISTENER_ID, queues = "#{@imsRevocationQueue.name}")
public class RevocationEventListener {

    /** Listener container ID (also used to recognise this consumer's start events). */
    public static final String LISTENER_ID = "imsRevocationListener";

    private static final Logger log = LoggerFactory.getLogger(RevocationEventListener.class);

    private final InMemoryRevocationList revocationList;
    private final RabbitOperations rabbitOperations;
    private final String serviceName;
    private final String queueName;

    /**
     * @param revocationList   the list to update
     * @param rabbitOperations template used to request snapshots
     * @param serviceName      this service's name, sent with snapshot requests
     * @param queueName        this instance's private queue (to recognise its consumer)
     */
    public RevocationEventListener(InMemoryRevocationList revocationList, RabbitOperations rabbitOperations,
                                   String serviceName, String queueName) {
        this.revocationList = revocationList;
        this.rabbitOperations = rabbitOperations;
        this.serviceName = serviceName;
        this.queueName = queueName;
    }

    /**
     * Adds one disabled account straight away.
     *
     * @param event the event from auth-service
     */
    @RabbitHandler
    public void onAccountDisabled(AccountDisabledEvent event) {
        revocationList.revoke(event.userId());
        log.info("Token revocation applied userId={} eventId={}", event.userId(), event.eventId());
    }

    /**
     * Replaces the list and marks this instance's view as current.
     *
     * @param snapshot the full set from auth-service
     */
    @RabbitHandler
    public void onSnapshot(RevokedAccountsSnapshot snapshot) {
        revocationList.replaceAll(snapshot.disabledUserIds());
        log.debug("Revocation snapshot applied size={} eventId={}", snapshot.disabledUserIds().size(),
                snapshot.eventId());
    }

    /**
     * When this instance's consumer starts (first start or after a broker
     * reconnect, when events may have been missed), ask for a snapshot.
     *
     * @param started Spring AMQP's consumer-started event
     */
    @EventListener
    public void onConsumerStarted(AsyncConsumerStartedEvent started) {
        if (!(started.getSource() instanceof AbstractMessageListenerContainer container)
                || !Arrays.asList(container.getQueueNames()).contains(queueName)) {
            return; // another listener in this service
        }
        requestSnapshot();
    }

    /**
     * Publishes a {@link RevocationSnapshotRequest}; a broker failure is only
     * logged (the periodic snapshot or the staleness limit covers it).
     */
    public void requestSnapshot() {
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, EventRouting.REVOCATION_SNAPSHOT_REQUEST,
                    RevocationSnapshotRequest.from(serviceName));
            log.info("Revocation snapshot requested service={}", serviceName);
        } catch (AmqpException brokerFailure) {
            log.warn("Revocation snapshot request not sent reason={}", brokerFailure.getMessage());
        }
    }
}
