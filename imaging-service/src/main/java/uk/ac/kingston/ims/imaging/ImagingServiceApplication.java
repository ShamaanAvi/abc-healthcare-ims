/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImagingServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : imaging-service entry point.
 *  Design ref : TRD 7.6
 *  Traces to  : FR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** imaging-service entry point. */
@SpringBootApplication
public class ImagingServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(ImagingServiceApplication.class, args);
    }
}
