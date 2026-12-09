/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsHttpClientAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Adds TokenRelay to every HTTP Service Client group
 *               (@ImportHttpServices), so service-to-service calls carry the
 *               caller's JWT and correlation ID. Eureka load balancing is
 *               applied to the same groups by Spring Cloud
 *               (LoadBalancerRestClientHttpServiceGroupConfigurer): a group
 *               named "auth-service" calls http://auth-service via Eureka.
 *  Design ref : TRD Section 8 (HTTP interface clients)
 *  Traces to  : S-5, FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import uk.ac.kingston.ims.common.security.TokenRelay;

/** Token and correlation-ID propagation for declarative HTTP clients. */
@AutoConfiguration(after = ImsSecurityAutoConfiguration.class)
@ConditionalOnClass(RestClientHttpServiceGroupConfigurer.class)
@ConditionalOnBean(TokenRelay.class)
public class ImsHttpClientAutoConfiguration {

    /**
     * @param tokenRelay interceptor that forwards the caller's JWT
     * @return configurer applied to every HTTP service group's RestClient
     */
    @Bean
    public RestClientHttpServiceGroupConfigurer imsTokenRelayGroupConfigurer(TokenRelay tokenRelay) {
        return groups -> groups.forEachClient((group, clientBuilder) -> clientBuilder.requestInterceptor(tokenRelay));
    }
}
