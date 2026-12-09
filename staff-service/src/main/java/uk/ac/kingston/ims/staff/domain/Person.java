/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : Person.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Abstract base for people: name, address (composition),
 *               date of birth and contact details. MedicalStaff extends it;
 *               this is the service's own copy (entities are never shared).
 *  Design ref : CWK1 Fig. 3 (Person, Address), TRD 7.5
 *  Traces to  : FR3, C-1
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.MappedSuperclass;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Inheritance: shared state and behaviour for people. Mapped as
 * {@code @MappedSuperclass}, so its columns live in each subclass's table.
 */
@MappedSuperclass
public abstract class Person {

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    /** Composition: a person has an address. */
    @Embedded
    private Address address;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 120)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected Person() {
    }

    /**
     * @param fullName    full name (required)
     * @param address     postal address
     * @param dateOfBirth date of birth
     * @param email       e-mail address
     * @param phone       phone number
     */
    protected Person(String fullName, Address address, LocalDate dateOfBirth, String email, String phone) {
        updatePersonalDetails(fullName, address, dateOfBirth, email, phone);
        this.createdAt = Instant.now();
    }

    /**
     * Each subclass owns its identifier and ID range (staff from 500000).
     *
     * @return the database ID, {@code null} before the first save
     */
    public abstract Long getId();

    /**
     * Replaces the personal details in one step.
     *
     * @param fullName    full name (required)
     * @param address     postal address
     * @param dateOfBirth date of birth
     * @param email       e-mail address
     * @param phone       phone number
     */
    protected final void updatePersonalDetails(String fullName, Address address, LocalDate dateOfBirth,
                                               String email, String phone) {
        this.fullName = Objects.requireNonNull(fullName, "fullName").trim();
        this.address = address;
        this.dateOfBirth = dateOfBirth;
        this.email = email;
        this.phone = phone;
    }

    /**
     * Name to show in user interfaces. Never written to logs (privacy).
     *
     * @return display name
     */
    public String getDisplayName() {
        return fullName;
    }

    /** @return full name */
    public String getFullName() {
        return fullName;
    }

    /** @return postal address, may be {@code null} */
    public Address getAddress() {
        return address;
    }

    /** @return date of birth, may be {@code null} */
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    /** @return e-mail address, may be {@code null} */
    public String getEmail() {
        return email;
    }

    /** @return phone number, may be {@code null} */
    public String getPhone() {
        return phone;
    }

    /** @return when the record was created */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
