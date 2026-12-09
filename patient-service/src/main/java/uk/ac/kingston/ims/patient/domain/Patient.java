/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : Patient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : A registered patient. Extends Person; numeric IDs come from
 *               sequence patient_id_seq starting at 100000. Behaviour lives
 *               on the entity (addCondition, updateDetails, deactivate);
 *               there is no public setter for status.
 *  Design ref : CWK1 Fig. 3 (Patient), Table 13, TRD 7.4
 *  Traces to  : FR1, FR2, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** JPA entity for table {@code patient}. */
@Entity
@Table(name = "patient")
public class Patient extends Person {

    /** First patient ID; patients and staff never share an ID range. */
    public static final int PATIENT_ID_START = 100000;

    /** Upper bound on recorded conditions, keeps requests and rows small. */
    public static final int MAX_CONDITIONS = 20;

    @Id
    @SequenceGenerator(name = "patient_id_generator", sequenceName = "patient_id_seq",
            initialValue = PATIENT_ID_START, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "patient_id_generator")
    private Long id; // Traces: FR1 (numeric ID >= 100000)

    @Column(name = "nhs_number", length = 10)
    private String nhsNumber;

    /** Medical conditions. Clinical data: never logged. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "patient_condition", joinColumns = @JoinColumn(name = "patient_id"))
    @OrderColumn(name = "position")
    @Column(name = "condition_name", nullable = false, length = 100)
    private List<String> conditions = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PatientStatus status;

    /** Required by JPA. */
    protected Patient() {
    }

    /**
     * Creates an ACTIVE patient (ID assigned on save).
     *
     * @param fullName    full name
     * @param address     postal address
     * @param dateOfBirth date of birth
     * @param email       e-mail address
     * @param phone       phone number
     * @param nhsNumber   10-digit NHS number, optional
     */
    public Patient(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                   String nhsNumber) {
        super(fullName, address, dateOfBirth, email, phone);
        this.nhsNumber = nhsNumber;
        this.status = PatientStatus.ACTIVE;
    }

    @Override
    public Long getId() {
        return id;
    }

    /**
     * Records a medical condition; blank values and duplicates are ignored.
     *
     * @param condition condition name, e.g. "Asthma"
     * @throws ValidationException if {@link #MAX_CONDITIONS} would be exceeded (400)
     */
    public void addCondition(String condition) {
        if (condition == null || condition.isBlank()) {
            return;
        }
        String trimmed = condition.trim();
        if (conditions.contains(trimmed)) {
            return;
        }
        if (conditions.size() >= MAX_CONDITIONS) {
            throw new ValidationException("A patient can have at most " + MAX_CONDITIONS + " conditions");
        }
        conditions.add(trimmed);
    }

    /**
     * Updates all editable fields (not the ID or status).
     *
     * @param fullName    full name
     * @param address     postal address
     * @param dateOfBirth date of birth
     * @param email       e-mail address
     * @param phone       phone number
     * @param nhsNumber   NHS number
     * @param newConditions full replacement list of conditions
     */
    public void updateDetails(String fullName, Address address, LocalDate dateOfBirth, String email, String phone,
                              String nhsNumber, List<String> newConditions) {
        updatePersonalDetails(fullName, address, dateOfBirth, email, phone);
        this.nhsNumber = nhsNumber;
        this.conditions.clear();
        if (newConditions != null) {
            newConditions.forEach(this::addCondition);
        }
    }

    /**
     * "Deletes" the patient: hidden from lists and counts, data retained. Idempotent.
     */
    public void deactivate() {
        this.status = PatientStatus.INACTIVE; // Traces: FR2
    }

    /** @return {@code true} while the patient has not been deleted */
    public boolean isActive() {
        return status == PatientStatus.ACTIVE;
    }

    /** @return NHS number, may be {@code null} */
    public String getNhsNumber() {
        return nhsNumber;
    }

    /** @return read-only view of the conditions */
    public List<String> getConditions() {
        return Collections.unmodifiableList(conditions);
    }

    /** @return lifecycle status */
    public PatientStatus getStatus() {
        return status;
    }
}
