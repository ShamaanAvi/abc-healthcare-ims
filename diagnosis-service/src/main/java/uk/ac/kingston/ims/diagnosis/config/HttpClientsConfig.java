/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : HttpClientsConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the declarative ImagingClient (load-balanced
 *               through Eureka; TokenRelay added by ims-common).
 *  Design ref : TRD 8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;
import uk.ac.kingston.ims.diagnosis.client.ImagingClient;

/** Declarative HTTP clients (Spring Framework 7 HTTP Service registry). */
@Configuration
@ImportHttpServices(group = HttpClientsConfig.IMAGING_SERVICE, types = ImagingClient.class)
public class HttpClientsConfig {

    /** Eureka name of imaging-service; also the client group name. */
    public static final String IMAGING_SERVICE = "imaging-service";
}
