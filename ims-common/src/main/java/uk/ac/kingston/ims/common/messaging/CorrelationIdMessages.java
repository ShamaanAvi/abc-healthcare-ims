/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : CorrelationIdMessages.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Carries the correlation ID across RabbitMQ. Outgoing
 *               messages get the X-Correlation-Id header from the MDC;
 *               incoming messages put it back into the MDC, so the log
 *               lines of a consumer share the ID of the HTTP request that
 *               caused the event.
 *  Design ref : TRD 16 (correlation ID as an AMQP header), TRD 9
 *  Traces to  : NFR-Q2, FR7, FR10, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.messaging;

import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.util.UUID;

/**
 * The two message post-processors used by {@code CommonRabbitConfig}.
 */
public final class CorrelationIdMessages {

    /** Prefix for an ID made up for a message that arrived without one. */
    public static final String GENERATED_PREFIX = "amqp-";

    private CorrelationIdMessages() {
        // static helpers only
    }

    /**
     * Before publishing: copies the current correlation ID (if any) into the message header.
     *
     * @return the post-processor for {@code RabbitTemplate.addBeforePublishPostProcessors}
     */
    public static MessagePostProcessor stampOutgoing() {
        return message -> {
            String correlationId = MDC.get(CorrelationId.MDC_KEY);
            if (correlationId != null && !correlationId.isBlank()) {
                message.getMessageProperties().setHeader(CorrelationId.HEADER, correlationId);
            }
            return message;
        };
    }

    /**
     * After receiving, on the listener thread: binds the header value to the MDC, or a new
     * {@value #GENERATED_PREFIX} ID when the header is missing. Each delivery replaces the
     * previous value, so an ID never carries over to an unrelated message.
     *
     * @return the post-processor for a listener container's {@code afterReceivePostProcessors}
     */
    public static MessagePostProcessor bindIncoming() {
        return message -> {
            MDC.put(CorrelationId.MDC_KEY, correlationIdOf(message));
            return message;
        };
    }

    /**
     * Reads the correlation ID header of a message.
     *
     * @param message the received message
     * @return the header value, or a new generated ID if it is missing or blank
     */
    static String correlationIdOf(Message message) {
        Object header = message.getMessageProperties().getHeader(CorrelationId.HEADER);
        if (header != null && !header.toString().isBlank()) {
            return header.toString();
        }
        return GENERATED_PREFIX + UUID.randomUUID();
    }
}
