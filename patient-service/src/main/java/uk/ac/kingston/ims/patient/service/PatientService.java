/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business interface of the patient service (CWK1
 *               IPatientAPI): register, read, search, update, deactivate
 *               and count patients.
 *  Design ref : CWK1 Fig. 2 (IPatientAPI), Table 12, TRD 7.4
 *  Traces to  : FR1, FR2, FR4, FR11, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import uk.ac.kingston.ims.patient.api.CreatePatientRequest;
import uk.ac.kingston.ims.patient.api.UpdatePatientRequest;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.domain.PatientStatus;

import java.util.Optional;

/** Program to this interface; {@link PatientServiceImpl} is the implementation. */
public interface PatientService {

    /**
     * Registers a patient and creates their login in auth-service. If the login
     * cannot be created the patient row is deleted again (compensation).
     *
     * @param request patient details and login
     * @return the saved patient (ID &gt;= 100000)
     * @throws uk.ac.kingston.ims.common.error.ConflictException           if the username is taken
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException if auth-service fails (502)
     */
    Patient createPatient(CreatePatientRequest request);

    /**
     * Reads one active patient, applying the ownership rule and auditing the read.
     *
     * @param patientId patient ID
     * @return the patient
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException if a patient asks for someone else (403, audited)
     * @throws uk.ac.kingston.ims.common.error.NotFoundException  if no active patient has that ID
     */
    Patient getPatient(long patientId);

    /**
     * Lists active patients, optionally filtered (FR13).
     *
     * @param query    name fragment (any case) or an exact numeric ID; blank for all
     * @param pageable page, size and sort
     * @return one page of patients
     */
    Page<Patient> searchPatients(String query, Pageable pageable);

    /**
     * @param patientId patient ID
     * @param request   new details
     * @return the updated patient
     * @throws uk.ac.kingston.ims.common.error.NotFoundException if no active patient has that ID
     */
    Patient updatePatient(long patientId, UpdatePatientRequest request);

    /**
     * "Deletes" a patient: disables their login, then marks the record INACTIVE.
     *
     * @param patientId patient ID
     * @throws uk.ac.kingston.ims.common.error.NotFoundException           if no active patient has that ID
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException if the login cannot be disabled
     */
    void deactivatePatient(long patientId);

    /**
     * @return number of ACTIVE patients (FR11)
     */
    long countActivePatients();

    /**
     * Existence check used by other services (e.g. imaging before upload).
     *
     * @param patientId patient ID
     * @return the patient's status, or empty if the ID is unknown
     */
    Optional<PatientStatus> findStatus(long patientId);
}
