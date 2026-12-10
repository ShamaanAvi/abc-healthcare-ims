/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RabbitEventSenderTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the broker adapter without a broker: it refuses to
 *               start without publisher confirms and returns, it puts the
 *               stored JSON on the wire with the converter's type header,
 *               persistent delivery and the correlation ID, and an
 *               unreachable broker is reported as "not delivered". The
 *               confirm/return path against a real broker is covered by
 *               scripts/event-delivery-check.sh.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : FR7, FR10, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RabbitEventSenderTest {

    private static ConnectionFactory connectionFactory(boolean confirms, boolean returns) {
        ConnectionFactory factory = mock(ConnectionFactory.class);
        when(factory.isPublisherConfirms()).thenReturn(confirms);
        when(factory.isPublisherReturns()).thenReturn(returns);
        return factory;
    }

    @Test
    void withoutConfirmsOrReturns_refusesToStart() {
        assertThatThrownBy(() -> new RabbitEventSender(connectionFactory(false, true), Duration.ofSeconds(5)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("publisher-confirm-type");
        assertThatThrownBy(() -> new RabbitEventSender(connectionFactory(true, false), Duration.ofSeconds(5)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("publisher-returns");
    }

    @Test
    void toAmqp_sendsTheStoredJsonAsTheConverterWould() {
        OutboxMessage stored = OutboxTestDatabase.message("task.recorded");

        Message message = RabbitEventSender.toAmqp(stored);
        MessageProperties properties = message.getMessageProperties();

        assertThat(new String(message.getBody(), StandardCharsets.UTF_8)).isEqualTo(stored.payload());
        assertThat(properties.getContentType()).isEqualTo(MessageProperties.CONTENT_TYPE_JSON);
        assertThat(properties.getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(properties.getMessageId()).isEqualTo(stored.eventId().toString());
        assertThat((String) properties.getHeader(RabbitEventSender.TYPE_ID_HEADER)).isEqualTo(stored.eventType());
        assertThat((String) properties.getHeader(CorrelationId.HEADER)).isEqualTo("corr-1");
    }

    @Test
    void unreachableBroker_isNotDelivered() {
        ConnectionFactory factory = connectionFactory(true, true);
        when(factory.createConnection()).thenThrow(new AmqpConnectException(new ConnectException("Connection refused")));
        RabbitEventSender sender = new RabbitEventSender(factory, Duration.ofSeconds(1));

        assertThatThrownBy(() -> sender.send(OutboxTestDatabase.message("image.uploaded")))
                .isInstanceOf(EventNotDeliveredException.class)
                .hasMessageContaining("broker unreachable");
    }
}
