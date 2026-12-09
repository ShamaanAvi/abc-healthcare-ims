/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : HttpClientsConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the HTTP Service Client interfaces this service
 *               calls. Each group name is the Eureka service name, so calls
 *               go to http://<service> through the load balancer.
 *               Timeouts: spring.http.serviceclient.<group>.* in
 *               application.yml. Also provides the executor for the
 *               parallel history calls.
 *  Design ref : TRD Section 7.4.1 and 8, CWK1 Fig. 6
 *  Traces to  : S-5, FR1, FR2, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;
import uk.ac.kingston.ims.patient.client.AuthClient;
import uk.ac.kingston.ims.patient.client.BillingClient;
import uk.ac.kingston.ims.patient.client.DiagnosisClient;
import uk.ac.kingston.ims.patient.client.WorkflowClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Declarative HTTP clients (Spring Framework 7 HTTP Service registry). */
@Configuration
@ImportHttpServices(group = HttpClientsConfig.AUTH_SERVICE, types = AuthClient.class)
@ImportHttpServices(group = HttpClientsConfig.WORKFLOW_SERVICE, types = WorkflowClient.class)
@ImportHttpServices(group = HttpClientsConfig.DIAGNOSIS_SERVICE, types = DiagnosisClient.class)
@ImportHttpServices(group = HttpClientsConfig.BILLING_SERVICE, types = BillingClient.class)
public class HttpClientsConfig {

    /** Eureka name of auth-service; also the client group name. */
    public static final String AUTH_SERVICE = "auth-service";
    /** Eureka name of workflow-service. */
    public static final String WORKFLOW_SERVICE = "workflow-service";
    /** Eureka name of diagnosis-service. */
    public static final String DIAGNOSIS_SERVICE = "diagnosis-service";
    /** Eureka name of billing-service. */
    public static final String BILLING_SERVICE = "billing-service";

    /**
     * One virtual thread per downstream call: blocking HTTP calls are cheap
     * and the three history calls run at the same time (TRD 7.4.1).
     *
     * @return executor for the history calls
     */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService historyExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
