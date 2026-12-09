/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : staff-service entry point.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** staff-service entry point. */
@SpringBootApplication
public class StaffServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(StaffServiceApplication.class, args);
    }
}
