/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsRevocationAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Gives every service and the gateway an AccessTokenVerifier
 *               backed by an event-driven revocation list: a private,
 *               auto-deleted queue bound to account.disabled and
 *               account.revocations, and the listener that fills the list.
 *               ims.revocation.enabled=false (broker-less test profiles only)
 *               swaps in a no-op list and logs a warning.
 *  Design ref : ADR-P6, TRD Section 5 (auto-configuration), Section 9
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.Base64UrlNamingStrategy;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.messaging.RevocationEventListener;
import uk.ac.kingston.ims.common.security.AccessTokenVerifier;
import uk.ac.kingston.ims.common.security.InMemoryRevocationList;
import uk.ac.kingston.ims.common.security.JwtService;
import uk.ac.kingston.ims.common.security.RevocationList;
import uk.ac.kingston.ims.common.security.RevocationProperties;

import java.time.Clock;

/**
 * Wires token revocation (ADR-P6) into any application that has ims-common.
 */
@AutoConfiguration(after = {ImsJwtAutoConfiguration.class, CommonRabbitConfig.class},
        before = ImsSecurityAutoConfiguration.class)
@EnableConfigurationProperties(RevocationProperties.class)
public class ImsRevocationAutoConfiguration {

    /** Property that switches revocation off (test profiles only). */
    static final String ENABLED_PROPERTY = "ims.revocation.enabled";

    private static final Logger log = LoggerFactory.getLogger(ImsRevocationAutoConfiguration.class);

    /**
     * The verifier used by the servlet filter and the gateway filter.
     *
     * @param jwtService     token parser
     * @param revocationList disabled-account state
     * @return the verifier
     */
    @Bean
    @ConditionalOnMissingBean
    public AccessTokenVerifier accessTokenVerifier(JwtService jwtService, RevocationList revocationList) {
        return new AccessTokenVerifier(jwtService, revocationList);
    }

    /** Normal mode: revocation list kept current from auth-service events. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RabbitTemplate.class)
    @ConditionalOnProperty(name = ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
    static class EventDrivenRevocation {

        /**
         * @param properties staleness limit
         * @param clock      optional application clock
         * @return the in-memory list (not current until the first snapshot)
         */
        @Bean
        @ConditionalOnMissingBean(RevocationList.class)
        InMemoryRevocationList imsRevocationList(RevocationProperties properties, ObjectProvider<Clock> clock) {
            return new InMemoryRevocationList(properties.maxStaleness(), clock.getIfAvailable(Clock::systemUTC));
        }

        /**
         * This instance's private queue: exclusive, non-durable, deleted with
         * its connection. Every instance gets every revocation event.
         *
         * @param environment for the service name used in the queue name
         * @return the queue
         */
        @Bean
        Queue imsRevocationQueue(Environment environment) {
            String service = environment.getProperty("spring.application.name", "ims");
            return new AnonymousQueue(new Base64UrlNamingStrategy("ims.revocation." + service + "."));
        }

        /**
         * @param imsRevocationQueue the private queue
         * @return bindings for account.disabled and account.revocations
         */
        @Bean
        Declarables imsRevocationBindings(Queue imsRevocationQueue) {
            TopicExchange events = ExchangeBuilder.topicExchange(EventRouting.EXCHANGE).durable(true).build();
            return new Declarables(
                    BindingBuilder.bind(imsRevocationQueue).to(events).with(EventRouting.ACCOUNT_DISABLED),
                    BindingBuilder.bind(imsRevocationQueue).to(events).with(EventRouting.REVOCATION_SNAPSHOT));
        }

        /**
         * @param imsRevocationList the list to fill
         * @param rabbitOperations  template for snapshot requests
         * @param environment       for the service name
         * @param imsRevocationQueue the private queue
         * @return the listener
         */
        @Bean
        RevocationEventListener imsRevocationEventListener(InMemoryRevocationList imsRevocationList,
                                                           RabbitOperations rabbitOperations,
                                                           Environment environment, Queue imsRevocationQueue) {
            return new RevocationEventListener(imsRevocationList, rabbitOperations,
                    environment.getProperty("spring.application.name", "ims"), imsRevocationQueue.getName());
        }
    }

    /** Test mode: no broker, no revocation. Never set in docker-compose. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = ENABLED_PROPERTY, havingValue = "false")
    static class DisabledRevocation {

        /**
         * @return the no-op list
         */
        @Bean
        @ConditionalOnMissingBean
        RevocationList imsDisabledRevocationList() {
            log.warn("Token revocation is DISABLED ({}=false): disabled accounts keep working until their "
                    + "tokens expire. Only for broker-less tests.", ENABLED_PROPERTY);
            return RevocationList.disabled();
        }
    }
}
