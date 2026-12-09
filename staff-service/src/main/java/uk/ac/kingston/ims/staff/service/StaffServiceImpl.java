/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business rules for doctors and radiologists: unique
 *               registration numbers, login creation in auth-service with
 *               compensation, soft delete with login disable, counts by
 *               type. Logs IDs only.
 *  Design ref : CWK1 Fig. 3, TRD 7.5
 *  Traces to  : FR3, FR11, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.staff.api.CreateStaffRequest;
import uk.ac.kingston.ims.staff.api.StaffMapper;
import uk.ac.kingston.ims.staff.api.UpdateStaffRequest;
import uk.ac.kingston.ims.staff.client.AuthClient;
import uk.ac.kingston.ims.staff.client.CreateUserRequest;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.StaffStatus;
import uk.ac.kingston.ims.staff.domain.StaffType;
import uk.ac.kingston.ims.staff.repository.MedicalStaffRepository;

/** Implementation of {@link StaffService}. */
@Service
public class StaffServiceImpl implements StaffService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "staff-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "STAFF";

    private static final Logger log = LoggerFactory.getLogger(StaffServiceImpl.class);

    private final MedicalStaffRepository staffRepository;
    private final AuthClient authClient;
    private final AuditPublisher auditPublisher;

    /**
     * @param staffRepository staff persistence
     * @param authClient      HTTP client to auth-service
     * @param auditPublisher  audit event publisher
     */
    public StaffServiceImpl(MedicalStaffRepository staffRepository, AuthClient authClient,
                            AuditPublisher auditPublisher) {
        this.staffRepository = staffRepository;
        this.authClient = authClient;
        this.auditPublisher = auditPublisher;
    }

    /**
     * Two steps with a compensating delete, like patient registration: the
     * row is committed first so its ID can be sent to auth-service.
     */
    @Override
    public MedicalStaff createStaff(CreateStaffRequest request) {
        if (staffRepository.existsByRegistrationNumber(request.registrationNumber().trim())) {
            throw new ConflictException("Registration number is already registered");
        }
        MedicalStaff staff = staffRepository.save(StaffFactory.create(request)); // Traces: FR3
        long staffId = staff.getId();
        try {
            authClient.createUser(new CreateUserRequest(request.username(), request.password(),
                    staff.getStaffType().name(), staffId)); // login role = staff type
        } catch (RuntimeException authFailure) {
            staffRepository.delete(staff); // Traces: FR3 compensation
            log.warn("Staff creation compensated staffId={} reason={}", staffId, authFailure.getMessage());
            throw AuthClientErrors.translate(authFailure, "create the login");
        }
        audit(AuditAction.CREATE, staffId);
        log.info("Staff created staffId={} type={}", staffId, staff.getStaffType());
        return staff;
    }

    @Override
    @Transactional(readOnly = true)
    public MedicalStaff getStaff(long staffId) {
        return findActive(staffId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MedicalStaff> listStaff(StaffType staffType, Pageable pageable) {
        if (staffType == null) {
            return staffRepository.findByStatus(StaffStatus.ACTIVE, pageable);
        }
        return staffRepository.findByStatusAndType(StaffStatus.ACTIVE, staffType.entityClass(), pageable);
    }

    @Override
    @Transactional
    public MedicalStaff updateStaff(long staffId, UpdateStaffRequest request) {
        MedicalStaff staff = findActive(staffId);
        staff.updateDetails(request.fullName(), StaffMapper.toAddress(request.address()), request.dateOfBirth(),
                request.email(), request.phone(), request.department(), request.specialisation());
        auditAfterCommit(AuditAction.UPDATE, staffId);
        log.info("Staff updated staffId={}", staffId);
        return staff;
    }

    /**
     * Disables the login before deactivating the record: if auth-service is
     * down nothing changes (502); a login that never existed (404) is not an error.
     */
    @Override
    public void deactivateStaff(long staffId) {
        MedicalStaff staff = findActive(staffId);
        try {
            authClient.disableUser(staffId);
        } catch (RuntimeException authFailure) {
            if (!AuthClientErrors.isNotFound(authFailure)) {
                throw AuthClientErrors.translate(authFailure, "disable the login");
            }
            log.warn("No login to disable staffId={}", staffId);
        }
        staff.deactivate(); // Traces: FR3 (retained, hidden)
        staffRepository.save(staff);
        audit(AuditAction.DELETE, staffId);
        log.info("Staff deactivated staffId={}", staffId);
    }

    @Override
    @Transactional(readOnly = true)
    public StaffCount countStaff() {
        return new StaffCount( // Traces: FR11
                staffRepository.countByStatusAndType(StaffStatus.ACTIVE, StaffType.DOCTOR.entityClass()),
                staffRepository.countByStatusAndType(StaffStatus.ACTIVE, StaffType.RADIOLOGIST.entityClass()));
    }

    private MedicalStaff findActive(long staffId) {
        return staffRepository.findByIdAndStatus(staffId, StaffStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Staff member " + staffId + " not found"));
    }

    private AuditEvent auditEvent(AuditAction action, long staffId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        return AuditEvent.create(caller == null ? null : caller.userId(), caller == null ? null : caller.role(),
                action, RESOURCE_TYPE, Long.toString(staffId), null, SERVICE_NAME, AuditEvent.OUTCOME_SUCCESS);
    }

    private void audit(AuditAction action, long staffId) {
        auditPublisher.publish(auditEvent(action, staffId));
    }

    /** Inside a transaction, publish only after commit (ADR-P4). */
    private void auditAfterCommit(AuditAction action, long staffId) {
        AuditEvent event = auditEvent(action, staffId);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            auditPublisher.publish(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                auditPublisher.publish(event);
            }
        });
    }
}
