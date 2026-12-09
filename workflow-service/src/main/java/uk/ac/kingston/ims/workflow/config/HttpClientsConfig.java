/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : HttpClientsConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the declarative PatientClient (load-balanced through
 *               Eureka; TokenRelay added by ims-common).
 *  Design ref : TRD 8
 *  Traces to  : FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;
import uk.ac.kingston.ims.workflow.client.PatientClient;

/** Declarative HTTP clients (Spring Framework 7 HTTP Service registry). */
@Configuration
@ImportHttpServices(group = HttpClientsConfig.PATIENT_SERVICE, types = PatientClient.class)
public class HttpClientsConfig {

    /** Eureka name of patient-service; also the client group name. */
    public static final String PATIENT_SERVICE = "patient-service";
}
