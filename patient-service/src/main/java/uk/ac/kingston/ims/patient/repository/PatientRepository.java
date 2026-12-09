/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for patients (patient_db only):
 *               paged lists, case-insensitive name search and counts, all
 *               restricted by status so deleted patients stay hidden.
 *  Design ref : TRD 7.4, CWK1 Fig. 2 (database per service)
 *  Traces to  : FR2, FR11, FR13, C-4
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.domain.PatientStatus;

import java.util.Optional;

/** Repository pattern: persistence of {@link Patient}s. */
public interface PatientRepository extends JpaRepository<Patient, Long> {

    /**
     * @param status   ACTIVE for normal lists
     * @param pageable page and sort
     * @return one page of patients with that status
     */
    Page<Patient> findByStatus(PatientStatus status, Pageable pageable);

    /**
     * Name search (FR13): "ann" matches "Joanne Smith".
     *
     * @param status       ACTIVE for normal lists
     * @param nameFragment part of the name, any case
     * @param pageable     page and sort
     * @return one page of matching patients
     */
    Page<Patient> findByStatusAndFullNameContainingIgnoreCase(PatientStatus status, String nameFragment,
                                                              Pageable pageable);

    /**
     * @param id     patient ID
     * @param status required status
     * @return the patient if it exists with that status
     */
    Optional<Patient> findByIdAndStatus(Long id, PatientStatus status);

    /**
     * @param status ACTIVE for the admin dashboard count (FR11)
     * @return number of patients with that status
     */
    long countByStatus(PatientStatus status);
}
