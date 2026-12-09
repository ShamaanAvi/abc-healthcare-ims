/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BillingService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business operations of the billing service: charge each
 *               recorded task once, show a patient's account, the overall
 *               summary and the price list.
 *  Design ref : CWK1 Fig. 2 (IBillingAPI), TRD 7.9
 *  Traces to  : FR4, FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.service;

import uk.ac.kingston.ims.billing.domain.Charge;
import uk.ac.kingston.ims.billing.domain.PatientAccount;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;

import java.util.List;
import java.util.Optional;

/** Program to this interface; {@link BillingServiceImpl} implements it. */
public interface BillingService {

    /**
     * Charges a recorded task, unless it was charged before (FR10).
     *
     * @param event the workflow event
     * @return the new charge, or empty for a duplicate event
     * @throws IllegalArgumentException the event cannot be priced (unknown type or modality)
     */
    Optional<Charge> recordCharge(TaskRecordedEvent event);

    /**
     * @param patientId patient ID
     * @return the patient's charges and total; a PATIENT caller only their own
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException another patient's account
     */
    PatientAccount getPatientAccount(long patientId);

    /**
     * @return totals across all patients
     */
    BillingSummary getSummary();

    /**
     * @return one line per task type, priced by every strategy
     */
    List<TariffLine> getTariff();
}
