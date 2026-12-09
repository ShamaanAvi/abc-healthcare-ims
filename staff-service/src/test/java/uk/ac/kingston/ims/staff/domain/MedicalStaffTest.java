/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service (tests)
 *  File       : MedicalStaffTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the MedicalStaff hierarchy: polymorphic
 *               canConfirmReports(), staff type, specialisation, soft delete
 *               and the required registration number.
 *  Design ref : CWK1 Fig. 3 (MedicalStaff, Doctor, Radiologist)
 *  Traces to  : FR3, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

import org.junit.jupiter.api.Test;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MedicalStaffTest {

    private static Doctor doctor() {
        return new Doctor("Test Doctor", null, null, "d@example.test", null, "GMC1", "Oncology", "Oncology");
    }

    private static Radiologist radiologist() {
        return new Radiologist("Test Radiologist", null, null, "r@example.test", null, "GMC2", "Radiology",
                "Neuroradiology");
    }

    @Test
    void canConfirmReports_isPolymorphic() {
        List<MedicalStaff> staff = List.of(doctor(), radiologist());

        // Same call, different behaviour chosen at runtime by the subclass
        assertThat(staff).extracting(MedicalStaff::canConfirmReports).containsExactly(true, false);
        assertThat(staff).extracting(MedicalStaff::getStaffType)
                .containsExactly(StaffType.DOCTOR, StaffType.RADIOLOGIST);
        assertThat(staff).extracting(MedicalStaff::getSpecialisation).containsExactly("Oncology", "Neuroradiology");
    }

    @Test
    void staffAreActivePeople_untilDeactivated() {
        Doctor doctor = doctor();
        assertThat(doctor).isInstanceOf(Person.class);
        assertThat(doctor.isActive()).isTrue();

        doctor.deactivate();

        assertThat(doctor.isActive()).isFalse();
        assertThat(doctor.getStatus()).isEqualTo(StaffStatus.INACTIVE);
    }

    @Test
    void updateDetails_changesSubclassSpecialisation() {
        Radiologist radiologist = radiologist();
        radiologist.updateDetails("Renamed", null, null, "new@example.test", null, "Imaging", "Thoracic");
        assertThat(radiologist.getSubSpecialty()).isEqualTo("Thoracic");
        assertThat(radiologist.getDepartment()).isEqualTo("Imaging");
        assertThat(radiologist.getRegistrationNumber()).isEqualTo("GMC2");
    }

    @Test
    void blankRegistrationNumber_isRejected() {
        assertThatThrownBy(() -> new Doctor("X", null, null, "x@example.test", null, " ", null, null))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void staffType_mapsToEntityClass() {
        assertThat(StaffType.DOCTOR.entityClass()).isEqualTo(Doctor.class);
        assertThat(StaffType.RADIOLOGIST.entityClass()).isEqualTo(Radiologist.class);
    }
}
