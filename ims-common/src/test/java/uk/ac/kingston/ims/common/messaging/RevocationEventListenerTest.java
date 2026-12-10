/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationEventListenerTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Unit tests for the revocation consumer: events update the
 *               list, a (re)started consumer asks for a snapshot, other
 *               consumers are ignored, and a broker failure is tolerated.
 *  Design ref : ADR-P6
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.listener.AsyncConsumerStartedEvent;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import uk.ac.kingston.ims.common.events.AccountDisabledEvent;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.RevocationSnapshotRequest;
import uk.ac.kingston.ims.common.events.RevokedAccountsSnapshot;
import uk.ac.kingston.ims.common.security.InMemoryRevocationList;

import java.time.Clock;
import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RevocationEventListenerTest {

    private static final String QUEUE = "ims.revocation.test-service.abc";

    private final InMemoryRevocationList revocationList =
            new InMemoryRevocationList(Duration.ofSeconds(90), Clock.systemUTC());
    private final RabbitOperations rabbitOperations = mock(RabbitOperations.class);
    private final RevocationEventListener listener =
            new RevocationEventListener(revocationList, rabbitOperations, "test-service", QUEUE);

    @Test
    void accountDisabled_revokesThatUser() {
        listener.onAccountDisabled(AccountDisabledEvent.of(12L));

        assertThat(revocationList.isRevoked(12L)).isTrue();
    }

    @Test
    void snapshot_replacesListAndMakesItCurrent() {
        listener.onSnapshot(RevokedAccountsSnapshot.of(Set.of(3L, 4L)));

        assertThat(revocationList.isCurrent()).isTrue();
        assertThat(revocationList.isRevoked(3L)).isTrue();
    }

    @Test
    void ownConsumerStarted_requestsSnapshot() {
        listener.onConsumerStarted(new AsyncConsumerStartedEvent(container(QUEUE), new Object()));

        verify(rabbitOperations).convertAndSend(eq(EventRouting.EXCHANGE),
                eq(EventRouting.REVOCATION_SNAPSHOT_REQUEST),
                argThat((Object request) -> request instanceof RevocationSnapshotRequest snapshotRequest
                        && "test-service".equals(snapshotRequest.sourceService())));
    }

    @Test
    void otherConsumerStarted_isIgnored() {
        listener.onConsumerStarted(new AsyncConsumerStartedEvent(container("workflow.events.q"), new Object()));

        verify(rabbitOperations, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void brokerDownWhenRequesting_isOnlyLogged() {
        doThrow(new AmqpConnectException(new java.net.ConnectException("refused")))
                .when(rabbitOperations).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(listener::requestSnapshot).doesNotThrowAnyException();
    }

    private static SimpleMessageListenerContainer container(String queueName) {
        SimpleMessageListenerContainer container = new SimpleMessageListenerContainer();
        container.setQueueNames(queueName);
        return container;
    }
}
