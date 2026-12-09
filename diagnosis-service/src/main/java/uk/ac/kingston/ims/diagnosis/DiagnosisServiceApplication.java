/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : DiagnosisServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : diagnosis-service entry point.
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** diagnosis-service entry point. */
@SpringBootApplication
public class DiagnosisServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(DiagnosisServiceApplication.class, args);
    }
}
