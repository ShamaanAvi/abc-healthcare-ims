/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BillingController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the billing service (/api/billing): a
 *               patient's account, the admin summary and the price list.
 *               Charges are only ever created from events, never by HTTP.
 *  Design ref : CWK1 Fig. 2 (IBillingAPI), Table 12, TRD 7.9
 *  Traces to  : FR4, FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.billing.service.BillingService;

import java.util.List;

/** {@code /api/billing}. Controllers never touch the repository. */
@RestController
@RequestMapping(BillingMapper.BASE_PATH)
public class BillingController {

    private final BillingService billingService;

    /**
     * @param billingService billing business logic
     */
    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * @param patientId patient ID
     * @return the patient's charges and total cost
     */
    @GetMapping("/patients/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','PATIENT')")
    @Operation(summary = "A patient's charges and total (ADMIN, DOCTOR; patient: own only)")
    public PatientAccountResponse patientAccount(@PathVariable long patientId) {
        return BillingMapper.toResponse(billingService.getPatientAccount(patientId));
    }

    /**
     * @return totals across all patients
     */
    @GetMapping("/summary")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Billing totals across all patients (ADMIN)")
    public BillingSummaryResponse summary() {
        return BillingMapper.toResponse(billingService.getSummary());
    }

    /**
     * @return the price list: base cost and price per modality for each task type
     */
    @GetMapping("/tariff")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Price list produced by the pricing strategies (any role)")
    public List<TariffLineResponse> tariff() {
        return billingService.getTariff().stream().map(BillingMapper::toResponse).toList();
    }
}
