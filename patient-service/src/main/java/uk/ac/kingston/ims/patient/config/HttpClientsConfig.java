/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : HttpClientsConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the HTTP Service Client interfaces this service
 *               calls. The group name is the Eureka service name, so calls
 *               go to http://auth-service through the load balancer.
 *               Timeouts: spring.http.serviceclient.auth-service.* in
 *               application.yml.
 *  Design ref : TRD Section 8
 *  Traces to  : S-5, FR1, FR2
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;
import uk.ac.kingston.ims.patient.client.AuthClient;

/** Declarative HTTP clients (Spring Framework 7 HTTP Service registry). */
@Configuration
@ImportHttpServices(group = HttpClientsConfig.AUTH_SERVICE, types = AuthClient.class)
public class HttpClientsConfig {

    /** Eureka name of auth-service; also the client group name. */
    public static final String AUTH_SERVICE = "auth-service";
}
