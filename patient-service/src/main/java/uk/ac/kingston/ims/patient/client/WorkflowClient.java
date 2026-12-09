/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : WorkflowClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to workflow-service: a patient's
 *               tasks for the history. The caller's JWT is forwarded by
 *               TokenRelay, so workflow applies its own access rules.
 *  Design ref : CWK1 Fig. 2 (IWorkflowAPI), Fig. 6, TRD 7.4.1, TRD 8
 *  Traces to  : FR8, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.util.List;

/** Client for {@code workflow-service /api/workflow/tasks}. */
@HttpExchange("/api/workflow/tasks")
public interface WorkflowClient {

    /**
     * @param patientId patient ID
     * @param order     {@code asc} or {@code desc}
     * @return the patient's tasks
     */
    @GetExchange
    List<WorkflowTaskResponse> getTasks(@RequestParam("patientId") long patientId,
                                        @RequestParam("order") String order);
}
