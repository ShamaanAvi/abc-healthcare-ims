/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : PatientClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to patient-service, used to check
 *               that a patient exists and is active before a consultation is
 *               recorded. The caller's JWT is forwarded by TokenRelay.
 *  Design ref : CWK1 Fig. 2 (IPatientAPI), TRD 7.7, TRD 8
 *  Traces to  : FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Client for {@code patient-service /api/patients}. */
@HttpExchange("/api/patients")
public interface PatientClient {

    /**
     * @param patientId patient ID
     * @return whether the ID exists and is active
     */
    @GetExchange("/{id}/exists")
    PatientExistsResponse exists(@PathVariable("id") long patientId);
}
