/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : patient-service entry point.
 *  Design ref : TRD 7.4
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** patient-service entry point. */
@SpringBootApplication
public class PatientServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(PatientServiceApplication.class, args);
    }
}
