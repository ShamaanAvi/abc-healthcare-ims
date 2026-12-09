/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : BillingClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to billing-service: a patient's
 *               charges and total for the history.
 *  Design ref : CWK1 Fig. 2 (IBillingAPI), Fig. 6, TRD 7.4.1, TRD 8
 *  Traces to  : FR10, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** Client for {@code billing-service /api/billing}. */
@HttpExchange("/api/billing")
public interface BillingClient {

    /**
     * @param patientId patient ID
     * @return the patient's charges and total
     */
    @GetExchange("/patients/{id}")
    BillingAccountResponse getAccount(@PathVariable("id") long patientId);
}
