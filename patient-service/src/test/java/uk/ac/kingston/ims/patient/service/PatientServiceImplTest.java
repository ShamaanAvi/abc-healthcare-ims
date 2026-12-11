/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service (tests)
 *  File       : PatientServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of PatientServiceImpl with mocks: create, compensation on auth failure, deactivation, ownership denial and search selection.
 *  Design ref : TRD 7.4
 *  Traces to  : FR1, FR2, FR4, FR11, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.patient.api.AddressRequest;
import uk.ac.kingston.ims.patient.api.CreatePatientRequest;
import uk.ac.kingston.ims.patient.client.AuthClient;
import uk.ac.kingston.ims.patient.client.CreateUserRequest;
import uk.ac.kingston.ims.patient.domain.Address;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.domain.PatientStatus;
import uk.ac.kingston.ims.patient.repository.PatientRepository;
import uk.ac.kingston.ims.patient.support.TestTokens;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PatientServiceImplTest {

    private static final long NEW_PATIENT_ID = 100007L;

    private final PatientRepository repository = mock(PatientRepository.class);
    private final AuthClient authClient = mock(AuthClient.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);
    private final PatientAccessGuard guard = new PatientAccessGuard(auditPublisher, "patient-service");

    private PatientServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PatientServiceImpl(repository, authClient, guard, auditPublisher);
        TestTokens.signIn(new AuthenticatedUser(1L, "admin", Roles.ADMIN, null));
        when(repository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            if (patient.getId() == null) {
                ReflectionTestUtils.setField(patient, "id", NEW_PATIENT_ID);
            }
            return patient;
        });
    }

    @AfterEach
    void tearDown() {
        TestTokens.signOut();
    }

    private static CreatePatientRequest createRequest() {
        return new CreatePatientRequest("New Patient", new AddressRequest("1 Road", "Kingston", "KT1 1AA", "UK"),
                LocalDate.of(1990, 1, 1), "n@example.test", null, null, List.of("Asthma"),
                "new.patient", "Secret@123");
    }

    private static Patient storedPatient(long patientId) {
        Patient patient = new Patient("Stored", new Address("1 Road", "Kingston", "KT1 1AA", "UK"),
                LocalDate.of(1990, 1, 1), "s@example.test", null, null);
        ReflectionTestUtils.setField(patient, "id", patientId);
        return patient;
    }

    private AuditEvent lastAudit() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher, org.mockito.Mockito.atLeastOnce()).publish(captor.capture());
        return captor.getValue();
    }

    @Test
    void createPatient_savesThenCreatesPatientLogin_andAudits() {
        Patient created = service.createPatient(createRequest());

        assertThat(created.getId()).isEqualTo(NEW_PATIENT_ID);
        assertThat(created.getConditions()).containsExactly("Asthma");
        ArgumentCaptor<CreateUserRequest> login = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(authClient).createUser(login.capture());
        assertThat(login.getValue().role()).isEqualTo(Roles.PATIENT);
        assertThat(login.getValue().personId()).isEqualTo(NEW_PATIENT_ID);
        assertThat(lastAudit().action()).isEqualTo(AuditAction.CREATE.name());
        verify(repository, never()).delete(any());
    }

    @Test
    void createPatient_usernameTaken_deletesPatientAndReturnsConflict() {
        when(authClient.createUser(any())).thenThrow(
                HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null, null, null));

        assertThatThrownBy(() -> service.createPatient(createRequest())).isInstanceOf(ConflictException.class);

        verify(repository).delete(any(Patient.class)); // compensation
        verify(auditPublisher, never()).publish(any());
    }

    @Test
    void createPatient_authDown_deletesPatientAndReturns502() {
        when(authClient.createUser(any())).thenThrow(new ResourceAccessException("connection refused"));

        assertThatThrownBy(() -> service.createPatient(createRequest()))
                .isInstanceOf(DownstreamServiceException.class);

        verify(repository).delete(any(Patient.class));
    }

    @Test
    void deactivatePatient_disablesLoginThenMarksInactive() {
        Patient patient = storedPatient(100001L);
        when(repository.findByIdAndStatus(100001L, PatientStatus.ACTIVE)).thenReturn(Optional.of(patient));

        service.deactivatePatient(100001L);

        verify(authClient).disableUser(100001L);
        assertThat(patient.getStatus()).isEqualTo(PatientStatus.INACTIVE);
        verify(repository).save(patient);
        assertThat(lastAudit().action()).isEqualTo(AuditAction.DELETE.name());
    }

    @Test
    void deactivatePatient_authDown_leavesPatientActive() {
        Patient patient = storedPatient(100001L);
        when(repository.findByIdAndStatus(100001L, PatientStatus.ACTIVE)).thenReturn(Optional.of(patient));
        doThrow(new ResourceAccessException("down")).when(authClient).disableUser(anyLong());

        assertThatThrownBy(() -> service.deactivatePatient(100001L))
                .isInstanceOf(DownstreamServiceException.class);
        assertThat(patient.isActive()).isTrue();
        verify(repository, never()).save(any());
    }

    @Test
    void deactivatePatient_noLogin_stillDeactivates() {
        Patient patient = storedPatient(100001L);
        when(repository.findByIdAndStatus(100001L, PatientStatus.ACTIVE)).thenReturn(Optional.of(patient));
        doThrow(HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", null, null, null))
                .when(authClient).disableUser(anyLong());

        service.deactivatePatient(100001L);

        assertThat(patient.isActive()).isFalse();
    }

    @Test
    void getPatient_patientReadingOtherPatient_isForbiddenAndAuditedDenied() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));

        assertThatThrownBy(() -> service.getPatient(100001L)).isInstanceOf(ForbiddenException.class);

        AuditEvent denied = lastAudit();
        assertThat(denied.action()).isEqualTo(AuditAction.DENIED.name());
        assertThat(denied.outcome()).isEqualTo(AuditEvent.OUTCOME_DENIED);
        assertThat(denied.patientId()).isEqualTo(100001L);
        verify(repository, never()).findByIdAndStatus(anyLong(), any());
    }

    @Test
    void getPatient_patientReadingOwnRecord_isAllowedAndAuditedRead() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));
        when(repository.findByIdAndStatus(100000L, PatientStatus.ACTIVE))
                .thenReturn(Optional.of(storedPatient(100000L)));

        assertThat(service.getPatient(100000L).getId()).isEqualTo(100000L);
        assertThat(lastAudit().action()).isEqualTo(AuditAction.READ.name());
    }

    @Test
    void getPatient_unknown_isNotFound() {
        when(repository.findByIdAndStatus(anyLong(), any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getPatient(999999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void searchPatients_numericQuery_looksUpById() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(repository.findByIdAndStatus(100002L, PatientStatus.ACTIVE))
                .thenReturn(Optional.of(storedPatient(100002L)));

        Page<Patient> page = service.searchPatients(" 100002 ", pageable);

        assertThat(page.getContent()).extracting(Patient::getId).containsExactly(100002L);
        verify(repository, never()).findByStatusAndFullNameContainingIgnoreCase(any(), any(), any());
        verify(auditPublisher).publishAll(argThat(events -> events.size() == 1
                && "READ".equals(events.get(0).action()) && "search".equals(events.get(0).resourceId())
                && Long.valueOf(100002L).equals(events.get(0).patientId())));
    }

    @Test
    void searchPatients_textQuery_searchesByName() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(repository.findByStatusAndFullNameContainingIgnoreCase(eq(PatientStatus.ACTIVE), eq("pri"), any()))
                .thenReturn(Page.empty());

        service.searchPatients("pri", pageable);

        verify(repository).findByStatusAndFullNameContainingIgnoreCase(PatientStatus.ACTIVE, "pri", pageable);
    }

    @Test
    void countActivePatients_countsOnlyActive() {
        when(repository.countByStatus(PatientStatus.ACTIVE)).thenReturn(3L);
        assertThat(service.countActivePatients()).isEqualTo(3L);
    }
}
