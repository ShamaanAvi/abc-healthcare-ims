/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service (tests)
 *  File       : PatientAccountTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the account read model: total of charges,
 *               0.00 when empty, charge list cannot be changed.
 *  Design ref : TRD 7.9, TRD 15
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientAccountTest {

    private static Charge charge(long taskId, ImageModality modality, String amount) {
        return Charge.forTask(taskId, 100000L, TaskType.IMAGE_UPLOAD, modality, new BigDecimal(amount),
                Instant.parse("2026-12-01T09:00:00Z"));
    }

    @Test
    void totalIsSumOfCharges() {
        PatientAccount account = new PatientAccount(100000L, List.of(
                charge(1, ImageModality.XRAY, "20.00"), charge(2, ImageModality.CT, "36.00"),
                charge(3, null, "60.00")));

        assertThat(account.getTotalCost()).isEqualTo(new BigDecimal("116.00"));
    }

    @Test
    void emptyAccountTotalsZeroPoundsZeroPence() {
        assertThat(new PatientAccount(100000L, List.of()).getTotalCost()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void chargesAreCopiedAndUnmodifiable() {
        List<Charge> charges = new ArrayList<>(List.of(charge(1, ImageModality.XRAY, "20.00")));
        PatientAccount account = new PatientAccount(100000L, charges);
        charges.add(charge(2, ImageModality.XRAY, "80.00"));

        assertThat(account.getCharges()).hasSize(1);
        assertThatThrownBy(() -> account.getCharges().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
