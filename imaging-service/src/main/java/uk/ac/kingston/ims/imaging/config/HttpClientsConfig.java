/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : HttpClientsConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the PatientClient HTTP interface in the group
 *               "patient-service" (load-balanced through Eureka; TokenRelay
 *               added by ims-common).
 *  Design ref : TRD 8
 *  Traces to  : S-5, FR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;
import uk.ac.kingston.ims.imaging.client.PatientClient;

/** Declarative HTTP clients (Spring Framework 7 HTTP Service registry). */
@Configuration
@ImportHttpServices(group = HttpClientsConfig.PATIENT_SERVICE, types = PatientClient.class)
public class HttpClientsConfig {

    /** Eureka name of patient-service; also the client group name. */
    public static final String PATIENT_SERVICE = "patient-service";
}
