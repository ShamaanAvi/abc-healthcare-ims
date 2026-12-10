/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : RabbitAccountEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : RabbitMQ adapter for AccountEventPublisher: sends
 *               account.disabled and account.revocations to the ims.events
 *               exchange. Broker failures are logged (IDs only) and reported
 *               to the caller; the periodic snapshot and the receivers'
 *               staleness limit cover a lost message (ADR-P6).
 *  Design ref : ADR-P6, TRD Section 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.AccountDisabledEvent;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.RevokedAccountsSnapshot;

import java.util.Set;

/** Publishes account events to RabbitMQ. */
@Component
public class RabbitAccountEventPublisher implements AccountEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitAccountEventPublisher.class);

    private final RabbitOperations rabbitOperations;

    /**
     * @param rabbitOperations template used to send messages
     */
    public RabbitAccountEventPublisher(RabbitOperations rabbitOperations) {
        this.rabbitOperations = rabbitOperations;
    }

    /** {@inheritDoc} */
    @Override
    public boolean publishAccountDisabled(long userId) {
        AccountDisabledEvent event = AccountDisabledEvent.of(userId);
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, EventRouting.ACCOUNT_DISABLED, event);
            log.info("event=AccountDisabled userId={} eventId={}", userId, event.eventId());
            return true;
        } catch (AmqpException brokerFailure) {
            log.warn("AccountDisabled event not published userId={} reason={} (next snapshot covers it)",
                    userId, brokerFailure.getMessage());
            return false;
        }
    }

    /** {@inheritDoc} */
    @Override
    public boolean publishSnapshot(Set<Long> disabledUserIds) {
        RevokedAccountsSnapshot snapshot = RevokedAccountsSnapshot.of(disabledUserIds);
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, EventRouting.REVOCATION_SNAPSHOT, snapshot);
            log.debug("event=RevokedAccountsSnapshot size={} eventId={}", disabledUserIds.size(), snapshot.eventId());
            return true;
        } catch (AmqpException brokerFailure) {
            log.warn("Revocation snapshot not published reason={}", brokerFailure.getMessage());
            return false;
        }
    }
}
