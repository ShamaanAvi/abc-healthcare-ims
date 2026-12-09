/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service (tests)
 *  File       : StaffServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of StaffFactory and StaffServiceImpl with mocks:
 *               factory selection, login role, compensation, duplicate
 *               registration number, deactivation and counts.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.staff.api.CreateStaffRequest;
import uk.ac.kingston.ims.staff.client.AuthClient;
import uk.ac.kingston.ims.staff.client.CreateUserRequest;
import uk.ac.kingston.ims.staff.domain.Doctor;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.Radiologist;
import uk.ac.kingston.ims.staff.domain.StaffStatus;
import uk.ac.kingston.ims.staff.domain.StaffType;
import uk.ac.kingston.ims.staff.repository.MedicalStaffRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StaffServiceImplTest {

    private static final long NEW_STAFF_ID = 500009L;

    private final MedicalStaffRepository repository = mock(MedicalStaffRepository.class);
    private final AuthClient authClient = mock(AuthClient.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);

    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StaffServiceImpl(repository, authClient, auditPublisher);
        when(repository.save(any(MedicalStaff.class))).thenAnswer(invocation -> {
            MedicalStaff staff = invocation.getArgument(0);
            if (staff.getId() == null) {
                ReflectionTestUtils.setField(staff, "id", NEW_STAFF_ID);
            }
            return staff;
        });
    }

    private static CreateStaffRequest request(StaffType type) {
        return new CreateStaffRequest(type, "New Staff", null, null, "s@example.test", null, "GMC9", "Dept",
                "Speciality", "new.staff", "Secret@123");
    }

    @Test
    void factory_selectsSubclassFromStaffType() {
        assertThat(StaffFactory.create(request(StaffType.DOCTOR))).isInstanceOf(Doctor.class);
        assertThat(StaffFactory.create(request(StaffType.RADIOLOGIST))).isInstanceOf(Radiologist.class);
    }

    @Test
    void createStaff_radiologist_createsLoginWithRadiologistRole() {
        MedicalStaff created = service.createStaff(request(StaffType.RADIOLOGIST));

        assertThat(created.getId()).isEqualTo(NEW_STAFF_ID);
        assertThat(created.canConfirmReports()).isFalse();
        ArgumentCaptor<CreateUserRequest> login = ArgumentCaptor.forClass(CreateUserRequest.class);
        verify(authClient).createUser(login.capture());
        assertThat(login.getValue().role()).isEqualTo("RADIOLOGIST");
        assertThat(login.getValue().personId()).isEqualTo(NEW_STAFF_ID);
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo(AuditAction.CREATE.name());
        assertThat(audit.getValue().patientId()).isNull();
    }

    @Test
    void createStaff_duplicateRegistrationNumber_isConflictWithoutSaving() {
        when(repository.existsByRegistrationNumber("GMC9")).thenReturn(true);

        assertThatThrownBy(() -> service.createStaff(request(StaffType.DOCTOR)))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
        verify(authClient, never()).createUser(any());
    }

    @Test
    void createStaff_usernameTaken_compensatesAndReturnsConflict() {
        when(authClient.createUser(any())).thenThrow(
                HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null, null, null));

        assertThatThrownBy(() -> service.createStaff(request(StaffType.DOCTOR)))
                .isInstanceOf(ConflictException.class);
        verify(repository).delete(any(MedicalStaff.class));
    }

    @Test
    void createStaff_authDown_compensatesAndReturns502() {
        when(authClient.createUser(any())).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> service.createStaff(request(StaffType.DOCTOR)))
                .isInstanceOf(DownstreamServiceException.class);
        verify(repository).delete(any(MedicalStaff.class));
    }

    @Test
    void deactivateStaff_disablesLoginThenMarksInactive() {
        Doctor doctor = new Doctor("D", null, null, "d@example.test", null, "GMC1", null, null);
        ReflectionTestUtils.setField(doctor, "id", 500000L);
        when(repository.findByIdAndStatus(500000L, StaffStatus.ACTIVE)).thenReturn(Optional.of(doctor));

        service.deactivateStaff(500000L);

        verify(authClient).disableUser(500000L);
        assertThat(doctor.isActive()).isFalse();
    }

    @Test
    void deactivateStaff_authDown_leavesStaffActive() {
        Doctor doctor = new Doctor("D", null, null, "d@example.test", null, "GMC1", null, null);
        when(repository.findByIdAndStatus(500000L, StaffStatus.ACTIVE)).thenReturn(Optional.of(doctor));
        doThrow(new ResourceAccessException("down")).when(authClient).disableUser(anyLong());

        assertThatThrownBy(() -> service.deactivateStaff(500000L))
                .isInstanceOf(DownstreamServiceException.class);
        assertThat(doctor.isActive()).isTrue();
    }

    @Test
    void countStaff_countsEachTypeAndTotal() {
        when(repository.countByStatusAndType(StaffStatus.ACTIVE, Doctor.class)).thenReturn(2L);
        when(repository.countByStatusAndType(StaffStatus.ACTIVE, Radiologist.class)).thenReturn(3L);

        StaffCount count = service.countStaff();

        assertThat(count.doctors()).isEqualTo(2L);
        assertThat(count.radiologists()).isEqualTo(3L);
        assertThat(count.total()).isEqualTo(5L);
    }
}
