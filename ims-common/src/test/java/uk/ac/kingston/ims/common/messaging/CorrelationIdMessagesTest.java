/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : CorrelationIdMessagesTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Unit tests for carrying the correlation ID over RabbitMQ:
 *               the header is stamped from the MDC on publish and bound to
 *               the MDC on receive (or generated when missing).
 *  Design ref : TRD 16
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import uk.ac.kingston.ims.common.web.CorrelationId;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdMessagesTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private static Message message() {
        return new Message(new byte[0], new MessageProperties());
    }

    @Test
    void publishCopiesTheMdcValueIntoTheHeader() {
        MDC.put(CorrelationId.MDC_KEY, "req-1");

        Message stamped = CorrelationIdMessages.stampOutgoing().postProcessMessage(message());

        assertThat((String) stamped.getMessageProperties().getHeader(CorrelationId.HEADER)).isEqualTo("req-1");
    }

    @Test
    void publishWithoutAnIdLeavesTheHeaderOut() {
        Message stamped = CorrelationIdMessages.stampOutgoing().postProcessMessage(message());

        assertThat(stamped.getMessageProperties().getHeaders()).doesNotContainKey(CorrelationId.HEADER);
    }

    @Test
    void receiveBindsTheHeaderToTheMdcAndReplacesAnOlderValue() {
        MDC.put(CorrelationId.MDC_KEY, "previous-message");
        Message incoming = message();
        incoming.getMessageProperties().setHeader(CorrelationId.HEADER, "req-2");

        CorrelationIdMessages.bindIncoming().postProcessMessage(incoming);

        assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("req-2");
    }

    @Test
    void receiveWithoutAHeaderGeneratesAFreshId() {
        MDC.put(CorrelationId.MDC_KEY, "previous-message");

        CorrelationIdMessages.bindIncoming().postProcessMessage(message());

        assertThat(MDC.get(CorrelationId.MDC_KEY)).startsWith(CorrelationIdMessages.GENERATED_PREFIX);
    }
}
