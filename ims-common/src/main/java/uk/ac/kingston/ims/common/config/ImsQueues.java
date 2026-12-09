/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsQueues.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Builds the declarations every consumer service needs: a
 *               durable queue bound to ims.events, dead-lettering to ims.dlx,
 *               and its dead-letter queue. One place, so all consumers behave
 *               the same (retry 3 times, then park the message in the DLQ).
 *  Design ref : TRD 9 (queues, DLX, DLQ)
 *  Traces to  : FR7, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import uk.ac.kingston.ims.common.events.EventRouting;

import java.util.ArrayList;
import java.util.List;

/** Static helper; services expose the result as a {@code Declarables} bean. */
public final class ImsQueues {

    private ImsQueues() {
        // static helper only
    }

    /**
     * Declares {@code queueName} (durable, dead-lettering to {@code ims.dlx} with
     * routing key {@code deadLetterQueueName}), the dead-letter queue and its
     * binding, and one binding of the queue to {@code ims.events} per routing key.
     *
     * @param queueName           e.g. {@link EventRouting#BILLING_QUEUE}
     * @param deadLetterQueueName e.g. {@link EventRouting#BILLING_DLQ}
     * @param routingKeys         keys or patterns on {@code ims.events}
     * @return everything RabbitAdmin should declare
     */
    public static Declarables consumerQueue(String queueName, String deadLetterQueueName, String... routingKeys) {
        TopicExchange events = ExchangeBuilder.topicExchange(EventRouting.EXCHANGE).durable(true).build();
        DirectExchange deadLetters = ExchangeBuilder.directExchange(EventRouting.DEAD_LETTER_EXCHANGE)
                .durable(true).build();
        Queue queue = QueueBuilder.durable(queueName)
                .deadLetterExchange(EventRouting.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(deadLetterQueueName)
                .build();
        Queue deadLetterQueue = QueueBuilder.durable(deadLetterQueueName).build();

        List<Declarable> declarables = new ArrayList<>(List.of(queue, deadLetterQueue,
                BindingBuilder.bind(deadLetterQueue).to(deadLetters).with(deadLetterQueueName)));
        for (String routingKey : routingKeys) {
            Binding binding = BindingBuilder.bind(queue).to(events).with(routingKey);
            declarables.add(binding);
        }
        return new Declarables(declarables);
    }
}
