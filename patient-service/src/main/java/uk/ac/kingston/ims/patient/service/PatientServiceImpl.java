/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business rules for registering, updating, deactivating and
 *               counting patients; allocates numeric patient IDs (>= 100000);
 *               keeps patient records and auth-service logins consistent
 *               (compensation); enforces the ownership rule and audits
 *               access to patient data.
 *  Design ref : CWK1 Fig. 3 (Patient, Person, Address), Table 12, Table 13,
 *               TRD 7.4
 *  Traces to  : FR1, FR2, FR4, FR11, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.patient.api.CreatePatientRequest;
import uk.ac.kingston.ims.patient.api.PatientMapper;
import uk.ac.kingston.ims.patient.api.UpdatePatientRequest;
import uk.ac.kingston.ims.patient.client.AuthClient;
import uk.ac.kingston.ims.patient.client.CreateUserRequest;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.domain.PatientStatus;
import uk.ac.kingston.ims.patient.repository.PatientRepository;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Implementation of {@link PatientService}. Logs IDs only, never names or conditions. */
@Service
public class PatientServiceImpl implements PatientService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "patient-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "PATIENT";

    /** Resource ID recorded for the patients returned by a search. */
    static final String SEARCH_RESOURCE_ID = "search";

    /** A search term made only of digits is treated as a patient ID (FR13). */
    private static final Pattern NUMERIC_ID = Pattern.compile("\\d{1,18}");

    private static final Logger log = LoggerFactory.getLogger(PatientServiceImpl.class);

    private final PatientRepository patientRepository;
    private final AuthClient authClient;
    private final PatientAccessGuard patientAccessGuard;
    private final AuditPublisher auditPublisher;

    /**
     * @param patientRepository  patient persistence
     * @param authClient         HTTP client to auth-service
     * @param patientAccessGuard ownership rule with DENIED auditing
     * @param auditPublisher     audit event publisher
     */
    public PatientServiceImpl(PatientRepository patientRepository, AuthClient authClient,
                              PatientAccessGuard patientAccessGuard, AuditPublisher auditPublisher) {
        this.patientRepository = patientRepository;
        this.authClient = authClient;
        this.patientAccessGuard = patientAccessGuard;
        this.auditPublisher = auditPublisher;
    }

    /**
     * Not one transaction on purpose: the patient row is committed first so its
     * ID can be sent to auth-service; if that call fails the row is deleted
     * again (compensating action, a two-step saga).
     */
    @Override
    public Patient createPatient(CreatePatientRequest request) {
        Patient patient = patientRepository.save(PatientMapper.toEntity(request)); // Traces: FR1 (ID from sequence)
        long patientId = patient.getId();
        try {
            authClient.createUser(new CreateUserRequest(request.username(), request.password(),
                    CreateUserRequest.PATIENT_ROLE, patientId));
        } catch (RuntimeException authFailure) {
            patientRepository.delete(patient); // Traces: FR1 compensation
            log.warn("Patient creation compensated patientId={} reason={}", patientId, authFailure.getMessage());
            throw AuthClientErrors.translate(authFailure, "create the login");
        }
        audit(AuditAction.CREATE, patientId);
        log.info("Patient created patientId={}", patientId);
        return patient;
    }

    @Override
    @Transactional(readOnly = true)
    public Patient getPatient(long patientId) {
        // Ownership first, so a patient cannot even learn whether another ID exists
        patientAccessGuard.checkAccess(patientId, RESOURCE_TYPE, Long.toString(patientId)); // Traces: FR4
        Patient patient = findActive(patientId);
        audit(AuditAction.READ, patientId); // Traces: FR15
        return patient;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Patient> searchPatients(String query, Pageable pageable) {
        Page<Patient> result = findPatients(query, pageable);
        // Traces: FR15 (staff search: one READ per patient listed)
        patientAccessGuard.recordListRead(RESOURCE_TYPE, SEARCH_RESOURCE_ID,
                result.getContent().stream().map(Patient::getId).toList());
        return result;
    }

    private Page<Patient> findPatients(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return patientRepository.findByStatus(PatientStatus.ACTIVE, pageable);
        }
        String trimmed = query.trim();
        if (NUMERIC_ID.matcher(trimmed).matches()) { // Traces: FR13 (search by ID)
            List<Patient> match = patientRepository.findByIdAndStatus(Long.parseLong(trimmed), PatientStatus.ACTIVE)
                    .map(List::of).orElse(List.of());
            return new PageImpl<>(match, pageable, match.size());
        }
        return patientRepository.findByStatusAndFullNameContainingIgnoreCase(PatientStatus.ACTIVE, trimmed,
                pageable); // Traces: FR13 (search by name fragment)
    }

    @Override
    @Transactional
    public Patient updatePatient(long patientId, UpdatePatientRequest request) {
        Patient patient = findActive(patientId);
        patient.updateDetails(request.fullName(), PatientMapper.toAddress(request.address()),
                request.dateOfBirth(), request.email(), request.phone(), request.nhsNumber(),
                request.conditions());
        auditWithChange(AuditAction.UPDATE, patientId);
        log.info("Patient updated patientId={}", patientId);
        return patient;
    }

    /**
     * Disables the login before deactivating the record: if auth-service is down
     * nothing changes (502); a login that never existed (404) is not an error.
     */
    @Override
    public void deactivatePatient(long patientId) {
        Patient patient = findActive(patientId);
        try {
            authClient.disableUser(patientId); // Traces: FR2 (login disabled)
        } catch (RuntimeException authFailure) {
            if (!AuthClientErrors.isNotFound(authFailure)) {
                throw AuthClientErrors.translate(authFailure, "disable the login");
            }
            log.warn("No login to disable patientId={}", patientId);
        }
        patient.deactivate(); // Traces: FR2 (retained, hidden)
        patientRepository.save(patient);
        audit(AuditAction.DELETE, patientId);
        log.info("Patient deactivated patientId={}", patientId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countActivePatients() {
        return patientRepository.countByStatus(PatientStatus.ACTIVE); // Traces: FR11
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PatientStatus> findStatus(long patientId) {
        return patientRepository.findById(patientId).map(Patient::getStatus);
    }

    private Patient findActive(long patientId) {
        return patientRepository.findByIdAndStatus(patientId, PatientStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Patient " + patientId + " not found"));
    }

    private AuditEvent auditEvent(AuditAction action, long patientId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        return AuditEvent.create(caller == null ? null : caller.userId(), caller == null ? null : caller.role(),
                action, RESOURCE_TYPE, Long.toString(patientId), patientId, SERVICE_NAME,
                AuditEvent.OUTCOME_SUCCESS);
    }

    private void audit(AuditAction action, long patientId) {
        auditPublisher.publish(auditEvent(action, patientId));
    }

    /**
     * Stores the audit event in the outbox inside the current transaction (ADR-P4): it is sent
     * only if the change commits. Never call this from an afterCommit callback.
     */
    private void auditWithChange(AuditAction action, long patientId) {
        AuditEvent event = auditEvent(action, patientId);
        auditPublisher.publish(event);
    }
}
