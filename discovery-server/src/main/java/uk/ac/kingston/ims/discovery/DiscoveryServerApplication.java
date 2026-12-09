/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : discovery-server
 *  File       : DiscoveryServerApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Starts the Eureka service registry on port 8761. Services
 *               register by name so they can be found (and scaled) without
 *               fixed host names.
 *  Design ref : CWK1 Fig. 2 (service registry), TRD 7.1
 *  Traces to  : S-3, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/** Eureka server entry point. Dashboard: http://localhost:8761 */
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServerApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
