/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service (tests)
 *  File       : AuthServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests (Mockito) for AuthServiceImpl: login success and
 *               failures with their audit outcomes, duplicate username or
 *               person (409), password hashing, disabling logins.
 *  Design ref : TRD 7.3 and 15, IMPLEMENTATION_PLAN 2.3
 *  Traces to  : FR1, FR2, FR3, FR4, FR15, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import uk.ac.kingston.ims.auth.domain.Role;
import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.auth.messaging.AccountEventPublisher;
import uk.ac.kingston.ims.auth.repository.UserAccountRepository;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.error.UnauthorizedException;
import uk.ac.kingston.ims.common.events.AuditEvent;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    /** Low BCrypt cost keeps the unit tests fast. */
    private static final int TEST_BCRYPT_STRENGTH = 4;

    private final UserAccountRepository repository = mock(UserAccountRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(TEST_BCRYPT_STRENGTH);
    private final TokenIssuer tokenIssuer = mock(TokenIssuer.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);
    private final AccountEventPublisher accountEventPublisher = mock(AccountEventPublisher.class);

    private AuthServiceImpl authService;
    private UserAccount paul;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(repository, passwordEncoder, tokenIssuer, auditPublisher,
                accountEventPublisher);
        paul = account("paul.patient", "Patient@123", Role.PATIENT, 100000L, 4L);
        when(tokenIssuer.issue(any())).thenReturn(new IssuedToken("jwt", Instant.now()));
    }

    @Test
    void login_correctPassword_issuesTokenAndAuditsSuccess() {
        when(repository.findByUsername("paul.patient")).thenReturn(Optional.of(paul));

        AuthenticationResult result = authService.login("paul.patient", "Patient@123");

        assertThat(result.token().token()).isEqualTo("jwt");
        assertThat(result.account()).isSameAs(paul);
        AuditEvent audit = capturedAudit();
        assertThat(audit.action()).isEqualTo("LOGIN");
        assertThat(audit.outcome()).isEqualTo(AuditEvent.OUTCOME_SUCCESS);
        assertThat(audit.actorId()).isEqualTo(4L);
        assertThat(audit.patientId()).isEqualTo(100000L);
    }

    @Test
    void login_wrongPassword_is401AndAuditsFailure() {
        when(repository.findByUsername("paul.patient")).thenReturn(Optional.of(paul));

        assertThatThrownBy(() -> authService.login("paul.patient", "wrong-password"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");
        assertThat(capturedAudit().outcome()).isEqualTo(AuditEvent.OUTCOME_FAILURE);
        verify(tokenIssuer, never()).issue(any());
    }

    @Test
    void login_unknownUser_givesSameMessageAsWrongPassword() {
        when(repository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("nobody", "whatever"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");
        AuditEvent audit = capturedAudit();
        assertThat(audit.outcome()).isEqualTo(AuditEvent.OUTCOME_FAILURE);
        assertThat(audit.resourceId()).isNull(); // the typed username is never recorded
    }

    @Test
    void login_disabledAccount_isRefused() {
        paul.disable();
        when(repository.findByUsername("paul.patient")).thenReturn(Optional.of(paul));

        assertThatThrownBy(() -> authService.login("paul.patient", "Patient@123"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Account is disabled");
        assertThat(capturedAudit().outcome()).isEqualTo(AuditEvent.OUTCOME_DENIED);
        verify(tokenIssuer, never()).issue(any());
    }

    @Test
    void createUser_storesBcryptHashNotRawPassword() {
        when(repository.saveAndFlush(any())).thenAnswer(call -> withId(call.getArgument(0), 10L));

        UserAccount created = authService.createUser("grace.hopper", "Secret@123", Role.PATIENT, 100003L);

        assertThat(created.getPasswordHash()).isNotEqualTo("Secret@123").startsWith("$2");
        assertThat(passwordEncoder.matches("Secret@123", created.getPasswordHash())).isTrue();
        assertThat(capturedAudit().action()).isEqualTo("CREATE");
    }

    @Test
    void createUser_duplicateUsername_is409() {
        when(repository.existsByUsername("paul.patient")).thenReturn(true);

        assertThatThrownBy(() -> authService.createUser("paul.patient", "Secret@123", Role.PATIENT, 100009L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Username is already taken");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createUser_personAlreadyHasLogin_is409() {
        when(repository.existsByPersonId(100000L)).thenReturn(true);

        assertThatThrownBy(() -> authService.createUser("paul2", "Secret@123", Role.PATIENT, 100000L))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void disableByPersonId_disablesAccount() {
        when(repository.findByPersonId(100000L)).thenReturn(Optional.of(paul));

        authService.disableByPersonId(100000L);

        assertThat(paul.isEnabled()).isFalse();
        assertThat(capturedAudit().action()).isEqualTo("UPDATE");
    }

    @Test
    void disableByPersonId_unknownPerson_is404() {
        when(repository.findByPersonId(999999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.disableByPersonId(999999L)).isInstanceOf(NotFoundException.class);
        verify(accountEventPublisher, never()).publishAccountDisabled(anyLong());
    }

    @Test
    void disableByPersonId_announcesTheDisabledUserSoOldTokensAreRefused() {
        when(repository.findByPersonId(100000L)).thenReturn(Optional.of(paul));

        authService.disableByPersonId(100000L);

        verify(accountEventPublisher).publishAccountDisabled(4L); // user ID, not the patient ID
    }

    @Test
    void disableByPersonId_brokerDown_stillDisablesTheLogin() {
        when(repository.findByPersonId(100000L)).thenReturn(Optional.of(paul));
        when(accountEventPublisher.publishAccountDisabled(4L)).thenReturn(false);

        authService.disableByPersonId(100000L);

        assertThat(paul.isEnabled()).isFalse(); // the periodic snapshot carries the revocation later
    }

    @Test
    void publishRevocationSnapshot_sendsEveryDisabledUserId() {
        when(repository.findDisabledUserIds()).thenReturn(Set.of(4L, 9L));
        when(accountEventPublisher.publishSnapshot(Set.of(4L, 9L))).thenReturn(true);

        assertThat(authService.publishRevocationSnapshot()).isTrue();
        verify(accountEventPublisher).publishSnapshot(Set.of(4L, 9L));
    }

    @Test
    void publishRevocationSnapshot_databaseDown_publishesNothing() {
        when(repository.findDisabledUserIds()).thenThrow(new DataAccessResourceFailureException("db down"));

        assertThat(authService.publishRevocationSnapshot()).isFalse();
        verify(accountEventPublisher, never()).publishSnapshot(anySet());
    }

    private AuditEvent capturedAudit() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(captor.capture());
        return captor.getValue();
    }

    private UserAccount account(String username, String rawPassword, Role role, Long personId, long id) {
        return withId(UserAccount.create(username, passwordEncoder.encode(rawPassword), role, personId), id);
    }

    private static UserAccount withId(UserAccount account, long id) {
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
