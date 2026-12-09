/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : audit-service entry point.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** audit-service entry point. */
@SpringBootApplication
public class AuditServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(AuditServiceApplication.class, args);
    }
}
