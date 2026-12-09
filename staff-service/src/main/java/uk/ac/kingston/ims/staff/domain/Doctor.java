/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : Doctor.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Concrete MedicalStaff with a specialty. Doctors confirm reports (FR9).
 *  Design ref : CWK1 Fig. 3 (Doctor), TRD 7.5
 *  Traces to  : FR3, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDate;

/** Row of {@code medical_staff} with {@code staff_type = 'DOCTOR'}. */
@Entity
@DiscriminatorValue("DOCTOR")
public class Doctor extends MedicalStaff {

    @Column(name = "specialty", length = 60)
    private String specialty;

    /** Required by JPA. */
    protected Doctor() {
    }

    /**
     * @param fullName           full name
     * @param address            postal address, optional
     * @param dateOfBirth        date of birth, optional
     * @param email              work e-mail
     * @param phone              phone number
     * @param registrationNumber professional registration number
     * @param department         department, optional
     * @param specialty          e.g. "Oncology"
     */
    public Doctor(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                  String registrationNumber, String department, String specialty) {
        super(fullName, address, dateOfBirth, email, phone, registrationNumber, department);
        this.specialty = specialty;
    }

    /** {@inheritDoc} Doctors confirm reports (FR9). */
    @Override
    public boolean canConfirmReports() {
        return true; // Traces: FR9
    }

    @Override
    public StaffType getStaffType() {
        return StaffType.DOCTOR;
    }

    @Override
    public String getSpecialisation() {
        return specialty;
    }

    @Override
    protected void updateSpecialisation(String specialisation) {
        this.specialty = specialisation;
    }

    /**
     * @return the specialty
     */
    public String getSpecialty() {
        return specialty;
    }
}
