/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AuthServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business rules for login (BCrypt check, disabled accounts,
 *               LOGIN audit) and for creating/disabling logins on behalf of
 *               patient-service and staff-service. Announces disabled
 *               logins (event after commit, plus periodic snapshots) so
 *               tokens they already hold are refused (ADR-P6).
 *  Design ref : CWK1 Fig. 2 (IAuthAPI), Fig. 3 (UserAccount), TRD 7.3, ADR-P6
 *  Traces to  : FR1, FR2, FR3, FR4, FR15, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import uk.ac.kingston.ims.auth.domain.Role;
import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.auth.messaging.AccountEventPublisher;
import uk.ac.kingston.ims.auth.repository.UserAccountRepository;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.error.UnauthorizedException;
import uk.ac.kingston.ims.common.events.AfterCommit;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

import java.util.Optional;
import java.util.Set;

/** Implementation of {@link AuthService}. Logs IDs only, never usernames (privacy). */
@Service
public class AuthServiceImpl implements AuthService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "auth-service";
    /** {@code resourceType} used in audit events about logins. */
    public static final String RESOURCE_TYPE = "USER_ACCOUNT";

    /** Same message for unknown user and wrong password, so usernames cannot be probed. */
    static final String INVALID_CREDENTIALS = "Invalid username or password";
    static final String ACCOUNT_DISABLED = "Account is disabled";

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;
    private final AuditPublisher auditPublisher;
    private final AccountEventPublisher accountEventPublisher;
    /** Compared against when the username is unknown, so both paths take the same time. */
    private final String dummyPasswordHash;

    /**
     * @param userAccountRepository account persistence
     * @param passwordEncoder       BCrypt encoder
     * @param tokenIssuer           JWT issuer
     * @param auditPublisher        audit event publisher (RabbitMQ)
     * @param accountEventPublisher revocation events (ADR-P6)
     */
    public AuthServiceImpl(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                           TokenIssuer tokenIssuer, AuditPublisher auditPublisher,
                           AccountEventPublisher accountEventPublisher) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.auditPublisher = auditPublisher;
        this.accountEventPublisher = accountEventPublisher;
        this.dummyPasswordHash = passwordEncoder.encode("timing-equaliser-not-a-password");
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public AuthenticationResult login(String username, String password) {
        Optional<UserAccount> found = userAccountRepository.findByUsername(username);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, dummyPasswordHash);
            audit(null, null, AuditAction.LOGIN, null, null, AuditEvent.OUTCOME_FAILURE);
            log.info("Login failed reason=unknown-user");
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        UserAccount account = found.get();
        if (!passwordEncoder.matches(password, account.getPasswordHash())) { // Traces: NFR1
            audit(account.getId(), account.getRole().name(), AuditAction.LOGIN, account.getId(),
                    patientIdOf(account), AuditEvent.OUTCOME_FAILURE);
            log.info("Login failed userId={} reason=bad-password", account.getId());
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        if (!account.isEnabled()) { // Traces: FR2 (deleted patient can no longer log in)
            audit(account.getId(), account.getRole().name(), AuditAction.LOGIN, account.getId(),
                    patientIdOf(account), AuditEvent.OUTCOME_DENIED);
            log.info("Login refused userId={} reason=disabled", account.getId());
            throw new UnauthorizedException(ACCOUNT_DISABLED);
        }
        IssuedToken token = tokenIssuer.issue(account);
        audit(account.getId(), account.getRole().name(), AuditAction.LOGIN, account.getId(),
                patientIdOf(account), AuditEvent.OUTCOME_SUCCESS);
        log.info("Login succeeded userId={} role={}", account.getId(), account.getRole());
        return new AuthenticationResult(account, token);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public UserAccount getAccount(long userId) {
        return userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public UserAccount createUser(String username, String rawPassword, Role role, Long personId) {
        if (userAccountRepository.existsByUsername(username)) {
            throw new ConflictException("Username is already taken");
        }
        if (personId != null && userAccountRepository.existsByPersonId(personId)) {
            throw new ConflictException("Person " + personId + " already has a login");
        }
        UserAccount account = UserAccount.create(username, passwordEncoder.encode(rawPassword), role, personId);
        try {
            account = userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            // Two requests raced past the checks above; the unique constraints decide.
            throw new ConflictException("Username or person already has a login");
        }
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        auditAfterCommit(caller, AuditAction.CREATE, account);
        log.info("Account created userId={} role={} personId={}", account.getId(), role, personId);
        return account;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void disableByPersonId(long personId) {
        UserAccount account = userAccountRepository.findByPersonId(personId)
                .orElseThrow(() -> new NotFoundException("No login found for person " + personId));
        account.disable();
        auditAfterCommit(CurrentUser.optional().orElse(null), AuditAction.UPDATE, account);
        long userId = account.getId();
        // Traces: FR2, FR3 - tokens already issued to this login stop working (ADR-P6).
        // After commit, so a rolled-back disable never revokes anyone.
        AfterCommit.run(() -> accountEventPublisher.publishAccountDisabled(userId));
        log.info("Account disabled userId={} personId={}", userId, personId);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public boolean publishRevocationSnapshot() {
        Set<Long> disabledUserIds;
        try {
            disabledUserIds = userAccountRepository.findDisabledUserIds();
        } catch (DataAccessException databaseFailure) {
            // Receivers go stale and fail closed after ims.revocation.max-staleness (ADR-P6)
            log.warn("Revocation snapshot skipped: accounts unreadable reason={}", databaseFailure.getMessage());
            return false;
        }
        return accountEventPublisher.publishSnapshot(disabledUserIds);
    }

    private static Long patientIdOf(UserAccount account) {
        return account.getRole() == Role.PATIENT ? account.getPersonId() : null;
    }

    private void audit(Long actorId, String actorRole, AuditAction action, Long accountId, Long patientId,
                       String outcome) {
        auditPublisher.publish(AuditEvent.create(actorId, actorRole, action, RESOURCE_TYPE,
                accountId == null ? null : accountId.toString(), patientId, SERVICE_NAME, outcome));
    }

    /** Publishes only once the transaction has committed (ADR-P4), never for rolled-back changes. */
    private void auditAfterCommit(AuthenticatedUser caller, AuditAction action, UserAccount account) {
        AuditEvent event = AuditEvent.create(caller == null ? null : caller.userId(),
                caller == null ? null : caller.role(), action, RESOURCE_TYPE, account.getId().toString(),
                patientIdOf(account), SERVICE_NAME, AuditEvent.OUTCOME_SUCCESS);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditPublisher.publish(event);
                }
            });
        } else {
            auditPublisher.publish(event);
        }
    }
}
