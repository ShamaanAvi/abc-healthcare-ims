/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : workflow-service entry point.
 *  Design ref : TRD 7.7
 *  Traces to  : FR7, FR8
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** workflow-service entry point. */
@SpringBootApplication
public class WorkflowServiceApplication {

    /**
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(WorkflowServiceApplication.class, args);
    }
}
