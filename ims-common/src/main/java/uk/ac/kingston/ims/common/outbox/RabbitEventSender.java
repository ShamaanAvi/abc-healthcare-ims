/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RabbitEventSender.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : EventSender for RabbitMQ. Sends the stored JSON unchanged
 *               (same __TypeId__ header the JSON converter writes, persistent
 *               delivery, event ID as message ID) on a mandatory template and
 *               waits for the publisher confirmation. Unreachable broker,
 *               timeout, nack and "no queue bound" all count as failures.
 *  Design ref : ADR-P4 (transactional outbox), Adapter pattern, TRD Section 9
 *  Traces to  : FR7, FR10, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publishes outbox events with publisher confirms and returns.
 */
public class RabbitEventSender implements EventSender {

    /** Header the Jackson message converter reads to pick the event class. */
    static final String TYPE_ID_HEADER = "__TypeId__";

    private final RabbitTemplate confirmingTemplate;
    private final Duration confirmTimeout;

    /**
     * @param connectionFactory broker connection; must have publisher confirms (correlated) and returns
     *                          enabled ({@code spring.rabbitmq.publisher-confirm-type: correlated},
     *                          {@code spring.rabbitmq.publisher-returns: true})
     * @param confirmTimeout    how long to wait for the broker's confirmation
     * @throws IllegalStateException if confirms or returns are not enabled (fail fast at start-up:
     *                               without them a lost message would look delivered)
     */
    public RabbitEventSender(ConnectionFactory connectionFactory, Duration confirmTimeout) {
        if (!connectionFactory.isPublisherConfirms() || !connectionFactory.isPublisherReturns()) {
            throw new IllegalStateException("The outbox needs spring.rabbitmq.publisher-confirm-type=correlated "
                    + "and spring.rabbitmq.publisher-returns=true (ADR-P4)");
        }
        this.confirmingTemplate = new RabbitTemplate(connectionFactory);
        this.confirmingTemplate.setMandatory(true); // unroutable messages come back instead of vanishing
        this.confirmTimeout = confirmTimeout;
    }

    @Override
    public void send(OutboxMessage outboxMessage) {
        CorrelationData confirmation = new CorrelationData(outboxMessage.eventId().toString());
        try {
            confirmingTemplate.send(EventRouting.EXCHANGE, outboxMessage.routingKey(), toAmqp(outboxMessage),
                    confirmation);
            CorrelationData.Confirm confirm = confirmation.getFuture()
                    .get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (confirmation.getReturned() != null) {
                throw new EventNotDeliveredException("unroutable: no queue bound for "
                        + outboxMessage.routingKey() + " (" + confirmation.getReturned().getReplyText() + ")");
            }
            if (!confirm.ack()) {
                throw new EventNotDeliveredException("broker refused the message: " + confirm.reason());
            }
        } catch (AmqpException brokerFailure) {
            throw new EventNotDeliveredException("broker unreachable: " + brokerFailure.getMessage(), brokerFailure);
        } catch (TimeoutException noConfirm) {
            throw new EventNotDeliveredException("no confirmation within " + confirmTimeout, noConfirm);
        } catch (ExecutionException confirmFailure) {
            throw new EventNotDeliveredException("confirmation failed: " + confirmFailure.getMessage(), confirmFailure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new EventNotDeliveredException("interrupted while waiting for the confirmation", interrupted);
        }
    }

    static Message toAmqp(OutboxMessage outboxMessage) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(outboxMessage.eventId().toString());
        properties.setHeader(TYPE_ID_HEADER, outboxMessage.eventType());
        if (outboxMessage.correlationId() != null) {
            properties.setHeader(CorrelationId.HEADER, outboxMessage.correlationId());
        }
        return new Message(outboxMessage.payload().getBytes(StandardCharsets.UTF_8), properties);
    }
}
