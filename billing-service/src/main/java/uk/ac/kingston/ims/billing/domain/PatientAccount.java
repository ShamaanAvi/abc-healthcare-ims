/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : PatientAccount.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Read model of a patient's bill: the patient's charges and
 *               their total. Built by the service layer, not stored
 *               (composition: an account aggregates charges).
 *  Design ref : CWK1 Fig. 3 (PatientAccount), TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Immutable; the charge list is copied on construction. */
public class PatientAccount {

    private static final int MONEY_SCALE = 2;

    private final long patientId;
    private final List<Charge> charges;

    /**
     * @param patientId patient ID
     * @param charges   the patient's charges
     */
    public PatientAccount(long patientId, List<Charge> charges) {
        this.patientId = patientId;
        this.charges = List.copyOf(charges);
    }

    /** @return patient ID */
    public long getPatientId() {
        return patientId;
    }

    /** @return the charges, unmodifiable */
    public List<Charge> getCharges() {
        return charges;
    }

    /**
     * @return sum of all charges in GBP; 0.00 when there are none
     */
    public BigDecimal getTotalCost() {
        return charges.stream()
                .map(Charge::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP); // Traces: FR10
    }
}
