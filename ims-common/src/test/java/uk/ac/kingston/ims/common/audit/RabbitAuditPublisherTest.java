/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : RabbitAuditPublisherTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for RabbitAuditPublisher: exchange, routing key
 *               and that broker failures never reach the caller.
 *  Design ref : TRD Section 5 and 9
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.EventRouting;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitAuditPublisherTest {

    private final RabbitOperations rabbitOperations = mock(RabbitOperations.class);
    private final RabbitAuditPublisher publisher = new RabbitAuditPublisher(rabbitOperations);

    private final AuditEvent readEvent = AuditEvent.create(1L, "ADMIN", AuditAction.READ, "PATIENT",
            "100000", 100000L, "patient-service", AuditEvent.OUTCOME_SUCCESS);

    @Test
    void publish_sendsToImsEventsWithServiceRoutingKey() {
        publisher.publish(readEvent);

        verify(rabbitOperations).convertAndSend(EventRouting.EXCHANGE, "audit.patient-service", readEvent);
    }

    @Test
    void publish_brokerDown_doesNotThrow() {
        doThrow(new AmqpConnectException(new ConnectException("refused")))
                .when(rabbitOperations).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> publisher.publish(readEvent)).doesNotThrowAnyException();
    }
}
