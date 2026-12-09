/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service (tests)
 *  File       : PatientTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the Patient entity: initial status, deactivation, conditions limit and inheritance from Person.
 *  Design ref : CWK1 Fig. 3
 *  Traces to  : FR1, FR2
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.domain;

import org.junit.jupiter.api.Test;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientTest {

    private static Patient newPatient() {
        return new Patient("Test Patient", new Address("1 Road", "Kingston", "KT1 1AA", "UK"),
                LocalDate.of(1990, 1, 1), "t@example.test", null, null);
    }

    @Test
    void newPatient_isActiveAndAPerson() {
        Patient patient = newPatient();
        assertThat(patient.isActive()).isTrue();
        assertThat(patient.getStatus()).isEqualTo(PatientStatus.ACTIVE);
        assertThat(patient).isInstanceOf(Person.class);
    }

    @Test
    void deactivate_setsInactive_andIsIdempotent() {
        Patient patient = newPatient();
        patient.deactivate();
        patient.deactivate();
        assertThat(patient.isActive()).isFalse();
        assertThat(patient.getStatus()).isEqualTo(PatientStatus.INACTIVE);
    }

    @Test
    void addCondition_ignoresBlankAndDuplicates() {
        Patient patient = newPatient();
        patient.addCondition("Asthma");
        patient.addCondition(" Asthma ");
        patient.addCondition("  ");
        assertThat(patient.getConditions()).containsExactly("Asthma");
    }

    @Test
    void addCondition_overLimit_throwsValidation() {
        Patient patient = newPatient();
        for (int index = 0; index < Patient.MAX_CONDITIONS; index++) {
            patient.addCondition("Condition " + index);
        }
        assertThatThrownBy(() -> patient.addCondition("One too many")).isInstanceOf(ValidationException.class);
    }

    @Test
    void updateDetails_replacesConditions() {
        Patient patient = newPatient();
        patient.addCondition("Old");
        patient.updateDetails("New Name", patient.getAddress(), patient.getDateOfBirth(), "n@example.test",
                "0123456", "9990000018", List.of("New"));
        assertThat(patient.getFullName()).isEqualTo("New Name");
        assertThat(patient.getConditions()).containsExactly("New");
    }
}
