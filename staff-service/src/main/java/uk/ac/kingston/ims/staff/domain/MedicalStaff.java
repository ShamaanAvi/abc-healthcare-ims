/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : MedicalStaff.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Abstract base for doctors and radiologists (single table medical_staff, discriminator staff_type). Staff IDs come from a sequence starting at 500000. Polymorphic canConfirmReports() decides who may confirm diagnostic reports.
 *  Design ref : CWK1 Fig. 3 (MedicalStaff), TRD 7.5
 *  Traces to  : FR3, FR9, C-1
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.time.LocalDate;

/**
 * Inheritance: {@link Person} &rarr; MedicalStaff (abstract) &rarr; {@link Doctor},
 * {@link Radiologist}. Polymorphism: {@link #canConfirmReports()}.
 */
@Entity
@Table(name = "medical_staff")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "staff_type", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class MedicalStaff extends Person {

    /** First staff ID; never overlaps the patient range (100000+). */
    public static final int STAFF_ID_START = 500000;

    @Id
    @SequenceGenerator(name = "staff_id_generator", sequenceName = "staff_id_seq",
            initialValue = STAFF_ID_START, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "staff_id_generator")
    private Long id; // Traces: FR3 (numeric staff ID >= 500000)

    @Column(name = "registration_number", nullable = false, unique = true, length = 20)
    private String registrationNumber;

    @Column(length = 60)
    private String department;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StaffStatus status;

    /** Required by JPA. */
    protected MedicalStaff() {
    }

    /**
     * @param fullName           full name
     * @param address            postal address, optional
     * @param dateOfBirth        date of birth, optional
     * @param email              work e-mail
     * @param phone              phone number
     * @param registrationNumber professional registration (e.g. GMC) number, unique
     * @param department         department, optional
     * @throws ValidationException if the registration number is blank (400)
     */
    protected MedicalStaff(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                           String registrationNumber, String department) {
        super(fullName, address, dateOfBirth, email, phone);
        if (registrationNumber == null || registrationNumber.isBlank()) {
            throw new ValidationException("registrationNumber is required");
        }
        this.registrationNumber = registrationNumber.trim();
        this.department = department;
        this.status = StaffStatus.ACTIVE;
    }

    /**
     * Polymorphic rule used by diagnosis-service: only staff who return
     * {@code true} may confirm a diagnostic report.
     *
     * @return whether this kind of staff may confirm reports
     */
    public abstract boolean canConfirmReports(); // Traces: FR9

    /**
     * @return the concrete staff type (also the login role)
     */
    public abstract StaffType getStaffType();

    /**
     * @return specialty (doctor) or sub-specialty (radiologist)
     */
    public abstract String getSpecialisation();

    /**
     * @param specialisation new specialty or sub-specialty
     */
    protected abstract void updateSpecialisation(String specialisation);

    /**
     * Updates editable fields (not the ID, type, registration number or status).
     *
     * @param fullName       full name
     * @param address        postal address
     * @param dateOfBirth    date of birth
     * @param email          e-mail
     * @param phone          phone
     * @param department     department
     * @param specialisation specialty or sub-specialty
     */
    public void updateDetails(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                              String department, String specialisation) {
        updatePersonalDetails(fullName, address, dateOfBirth, email, phone);
        this.department = department;
        updateSpecialisation(specialisation);
    }

    /** "Deletes" the staff member: hidden from lists and counts, data retained. Idempotent. */
    public void deactivate() {
        this.status = StaffStatus.INACTIVE;
    }

    /**
     * @return {@code true} while ACTIVE
     */
    public boolean isActive() {
        return status == StaffStatus.ACTIVE;
    }

    @Override
    public Long getId() {
        return id;
    }

    /**
     * @return professional registration number
     */
    public String getRegistrationNumber() {
        return registrationNumber;
    }

    /**
     * @return department, may be null
     */
    public String getDepartment() {
        return department;
    }

    /**
     * @return ACTIVE or INACTIVE
     */
    public StaffStatus getStatus() {
        return status;
    }
}
