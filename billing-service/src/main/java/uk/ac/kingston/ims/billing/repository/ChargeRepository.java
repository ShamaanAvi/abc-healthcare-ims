/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : ChargeRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for charges: a patient's charges,
 *               the idempotency check by task and the billing summary.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uk.ac.kingston.ims.billing.domain.Charge;

import java.math.BigDecimal;
import java.util.List;

/** Repository pattern: persistence of {@link Charge}s. */
public interface ChargeRepository extends JpaRepository<Charge, Long> {

    /**
     * @param taskId workflow task ID
     * @return {@code true} if the task is already charged
     */
    boolean existsByTaskId(Long taskId);

    /**
     * @param patientId patient ID
     * @return the patient's charges, oldest first
     */
    List<Charge> findByPatientIdOrderByCreatedAtAsc(Long patientId);

    /**
     * @return sum of every charge, or null when there are none
     */
    @Query("select sum(c.amount) from Charge c")
    BigDecimal sumAllAmounts();

    /**
     * @return number of patients with at least one charge
     */
    @Query("select count(distinct c.patientId) from Charge c")
    long countBilledPatients();
}
