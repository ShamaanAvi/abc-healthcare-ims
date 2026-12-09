/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : CommonRabbitConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declares the shared "ims.events" topic exchange and the
 *               "ims.dlx" dead-letter exchange, and a Jackson 3 JSON message
 *               converter, for every service that has RabbitMQ on its
 *               classpath. Queues are declared by their consuming service.
 *  Design ref : CWK1 Fig. 2 (message broker), TRD Section 9
 *  Traces to  : FR7, FR10, FR15, C-4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.events.EventRouting;

/**
 * Shared broker topology and JSON serialisation for events.
 * Activated automatically when {@code spring-boot-starter-amqp} is present.
 */
@AutoConfiguration
@ConditionalOnClass(RabbitTemplate.class)
public class CommonRabbitConfig {

    /** Package whose classes may be deserialised from message type headers. */
    private static final String TRUSTED_EVENT_PACKAGE = "uk.ac.kingston.ims.common.events";

    /**
     * The topic exchange all events are published to.
     *
     * @return durable topic exchange {@value EventRouting#EXCHANGE}
     */
    @Bean
    public TopicExchange imsEventsExchange() {
        return ExchangeBuilder.topicExchange(EventRouting.EXCHANGE).durable(true).build();
    }

    /**
     * Exchange that receives messages a consumer could not process after retries.
     *
     * @return durable direct exchange {@value EventRouting#DEAD_LETTER_EXCHANGE}
     */
    @Bean
    public DirectExchange imsDeadLetterExchange() {
        return ExchangeBuilder.directExchange(EventRouting.DEAD_LETTER_EXCHANGE).durable(true).build();
    }

    /**
     * JSON converter used by RabbitTemplate and listeners (Boot picks it up).
     * Uses the application's Jackson 3 mapper when available.
     *
     * @param jsonMapper the Boot-configured mapper, if any
     * @return the message converter
     */
    @Bean
    @ConditionalOnMissingBean(MessageConverter.class)
    public MessageConverter imsJsonMessageConverter(ObjectProvider<JsonMapper> jsonMapper) {
        JsonMapper mapper = jsonMapper.getIfAvailable(JsonMapper::new);
        return new JacksonJsonMessageConverter(mapper, TRUSTED_EVENT_PACKAGE);
    }
}
