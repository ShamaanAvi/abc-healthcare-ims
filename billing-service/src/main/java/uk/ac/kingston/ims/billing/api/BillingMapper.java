/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BillingMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Maps billing domain objects to response DTOs.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import uk.ac.kingston.ims.billing.domain.Charge;
import uk.ac.kingston.ims.billing.domain.PatientAccount;
import uk.ac.kingston.ims.billing.service.BillingSummary;
import uk.ac.kingston.ims.billing.service.TariffLine;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Domain to DTO mapping; keeps JPA types out of the JSON contract. */
public final class BillingMapper {

    /** Base path of the billing API. */
    public static final String BASE_PATH = "/api/billing";

    private BillingMapper() {
        // static helper only
    }

    /**
     * @param charge the entity
     * @return its JSON view
     */
    public static ChargeResponse toResponse(Charge charge) {
        return new ChargeResponse(charge.getId(), charge.getTaskId(), charge.getTaskType().name(),
                charge.getModality() == null ? null : charge.getModality().name(), charge.getAmount(),
                charge.getCreatedAt());
    }

    /**
     * @param account the read model
     * @return its JSON view
     */
    public static PatientAccountResponse toResponse(PatientAccount account) {
        return new PatientAccountResponse(account.getPatientId(),
                account.getCharges().stream().map(BillingMapper::toResponse).toList(), account.getTotalCost());
    }

    /**
     * @param summary the totals
     * @return their JSON view
     */
    public static BillingSummaryResponse toResponse(BillingSummary summary) {
        return new BillingSummaryResponse(summary.totalCost(), summary.patientsBilled(), summary.chargeCount());
    }

    /**
     * @param line one price-list row
     * @return its JSON view
     */
    public static TariffLineResponse toResponse(TariffLine line) {
        Map<String, BigDecimal> prices = new LinkedHashMap<>();
        line.priceByModality().forEach((modality, price) -> prices.put(modality.name(), price));
        return new TariffLineResponse(line.taskType().name(), line.baseCost(), prices);
    }
}
