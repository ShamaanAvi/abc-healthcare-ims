/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : RevocationMessagingConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Declares auth-service's private queue for revocation
 *               snapshot requests (exclusive, deleted with its connection;
 *               a request sent while auth is down is answered by the
 *               snapshot auth publishes when it starts) and switches on
 *               scheduling for the periodic snapshot.
 *  Design ref : ADR-P6, TRD Section 9
 *  Traces to  : NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.config;

import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.Base64UrlNamingStrategy;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import uk.ac.kingston.ims.common.events.EventRouting;

/** Messaging set-up for {@code RevocationSnapshotTrigger}. */
@Configuration
@EnableScheduling
public class RevocationMessagingConfig {

    /**
     * @return this auth-service instance's private request queue
     */
    @Bean
    public Queue revocationRequestQueue() {
        return new AnonymousQueue(new Base64UrlNamingStrategy("ims.revocation-requests.auth-service."));
    }

    /**
     * @param revocationRequestQueue the request queue
     * @param imsEventsExchange      the shared topic exchange (ims-common)
     * @return binding for {@code account.revocations.request}
     */
    @Bean
    public Binding revocationRequestBinding(Queue revocationRequestQueue, TopicExchange imsEventsExchange) {
        return BindingBuilder.bind(revocationRequestQueue).to(imsEventsExchange)
                .with(EventRouting.REVOCATION_SNAPSHOT_REQUEST);
    }
}
