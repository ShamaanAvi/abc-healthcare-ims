/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : Radiologist.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Concrete MedicalStaff with a subSpecialty. Radiologists draft reports; a doctor confirms them (FR9).
 *  Design ref : CWK1 Fig. 3 (Radiologist), TRD 7.5
 *  Traces to  : FR3, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDate;

/** Row of {@code medical_staff} with {@code staff_type = 'RADIOLOGIST'}. */
@Entity
@DiscriminatorValue("RADIOLOGIST")
public class Radiologist extends MedicalStaff {

    @Column(name = "sub_specialty", length = 60)
    private String subSpecialty;

    /** Required by JPA. */
    protected Radiologist() {
    }

    /**
     * @param fullName           full name
     * @param address            postal address, optional
     * @param dateOfBirth        date of birth, optional
     * @param email              work e-mail
     * @param phone              phone number
     * @param registrationNumber professional registration number
     * @param department         department, optional
     * @param subSpecialty       e.g. "Neuroradiology"
     */
    public Radiologist(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                       String registrationNumber, String department, String subSpecialty) {
        super(fullName, address, dateOfBirth, email, phone, registrationNumber, department);
        this.subSpecialty = subSpecialty;
    }

    /** {@inheritDoc} Radiologists draft reports; a doctor confirms them (FR9). */
    @Override
    public boolean canConfirmReports() {
        return false; // Traces: FR9
    }

    @Override
    public StaffType getStaffType() {
        return StaffType.RADIOLOGIST;
    }

    @Override
    public String getSpecialisation() {
        return subSpecialty;
    }

    @Override
    protected void updateSpecialisation(String specialisation) {
        this.subSpecialty = specialisation;
    }

    /**
     * @return the subSpecialty
     */
    public String getSubSpecialty() {
        return subSpecialty;
    }
}
