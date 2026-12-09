/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : ImsQueuesTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Checks the consumer queue declarations: durable queue with
 *               dead-letter arguments, its DLQ bound to ims.dlx, and one
 *               binding to ims.events per routing key.
 *  Design ref : TRD 9
 *  Traces to  : FR7, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import uk.ac.kingston.ims.common.events.EventRouting;

import static org.assertj.core.api.Assertions.assertThat;

class ImsQueuesTest {

    @Test
    void consumerQueue_hasDeadLetteringAndOneBindingPerKey() {
        Declarables declarables = ImsQueues.consumerQueue(EventRouting.WORKFLOW_QUEUE, EventRouting.WORKFLOW_DLQ,
                EventRouting.IMAGE_UPLOADED, EventRouting.REPORT_DRAFTED, EventRouting.REPORT_CONFIRMED);

        Queue queue = declarables.getDeclarablesByType(Queue.class).stream()
                .filter(candidate -> candidate.getName().equals(EventRouting.WORKFLOW_QUEUE)).findFirst().orElseThrow();
        assertThat(queue.isDurable()).isTrue();
        assertThat(queue.getArguments())
                .containsEntry("x-dead-letter-exchange", EventRouting.DEAD_LETTER_EXCHANGE)
                .containsEntry("x-dead-letter-routing-key", EventRouting.WORKFLOW_DLQ);

        assertThat(declarables.getDeclarablesByType(Binding.class))
                .extracting(Binding::getExchange, Binding::getRoutingKey)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(EventRouting.DEAD_LETTER_EXCHANGE, EventRouting.WORKFLOW_DLQ),
                        org.assertj.core.groups.Tuple.tuple(EventRouting.EXCHANGE, EventRouting.IMAGE_UPLOADED),
                        org.assertj.core.groups.Tuple.tuple(EventRouting.EXCHANGE, EventRouting.REPORT_DRAFTED),
                        org.assertj.core.groups.Tuple.tuple(EventRouting.EXCHANGE, EventRouting.REPORT_CONFIRMED));
    }
}
