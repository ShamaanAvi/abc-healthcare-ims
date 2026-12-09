/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : AuthenticatedUserTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for the patient ownership rule.
 *  Design ref : TRD Section 6
 *  Traces to  : FR4, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticatedUserTest {

    @ParameterizedTest
    @ValueSource(strings = {Roles.ADMIN, Roles.DOCTOR, Roles.RADIOLOGIST})
    void staff_canAccessAnyPatient(String staffRole) {
        AuthenticatedUser staff = new AuthenticatedUser(2L, "staff", staffRole, 500000L);

        assertThat(staff.canAccessPatient(100000L)).isTrue();
        assertThat(staff.canAccessPatient(100002L)).isTrue();
    }

    @Test
    void patient_canAccessOnlyOwnRecord() {
        AuthenticatedUser paul = new AuthenticatedUser(4L, "paul.patient", Roles.PATIENT, 100000L);

        assertThat(paul.canAccessPatient(100000L)).isTrue();
        assertThat(paul.canAccessPatient(100001L)).isFalse();
    }

    @Test
    void patientWithoutPersonId_canAccessNothing() {
        AuthenticatedUser broken = new AuthenticatedUser(9L, "x", Roles.PATIENT, null);

        assertThat(broken.canAccessPatient(100000L)).isFalse();
    }
}
