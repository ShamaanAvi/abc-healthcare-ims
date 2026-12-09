/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway
 *  File       : ApiGatewayApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Starts the API gateway on port 8080: the single entry point
 *               used by the web client and the CLI client. Routes are in
 *               application.yml; cross-cutting filters are in ..filter.
 *  Design ref : CWK1 Fig. 2 (API gateway pattern), TRD 7.2
 *  Traces to  : FR4, FR14, S-3
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Gateway entry point. */
@SpringBootApplication
public class ApiGatewayApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
