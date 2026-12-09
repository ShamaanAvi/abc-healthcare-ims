/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service (tests)
 *  File       : UserAccountTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for UserAccount invariants: personId rules per
 *               role, new accounts enabled, disable() idempotent.
 *  Design ref : CWK1 Fig. 3 (UserAccount), TRD 7.3
 *  Traces to  : FR1, FR2, FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import uk.ac.kingston.ims.common.error.ValidationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccountTest {

    @Test
    void create_admin_isEnabledWithoutPersonId() {
        UserAccount admin = UserAccount.create("admin", "$2a$hash", Role.ADMIN, null);

        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.getPersonId()).isNull();
        assertThat(admin.getCreatedAt()).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"DOCTOR", "RADIOLOGIST", "PATIENT"})
    void create_personRoleWithoutPersonId_isRejected(Role role) {
        assertThatThrownBy(() -> UserAccount.create("someone", "$2a$hash", role, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("requires a personId");
    }

    @Test
    void create_adminWithPersonId_isRejected() {
        assertThatThrownBy(() -> UserAccount.create("admin2", "$2a$hash", Role.ADMIN, 100000L))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void disable_blocksLoginAndIsIdempotent() {
        UserAccount patient = UserAccount.create("paul.patient", "$2a$hash", Role.PATIENT, 100000L);

        patient.disable();
        patient.disable();

        assertThat(patient.isEnabled()).isFalse();
    }
}
