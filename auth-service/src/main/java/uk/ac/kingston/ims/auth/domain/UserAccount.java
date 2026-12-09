/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : UserAccount.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : A login for one person (or the admin): username, BCrypt hash,
 *               role and the ID of the patient or staff record it belongs to.
 *               Encapsulated: no setters; state changes go through disable().
 *  Design ref : CWK1 Fig. 3 (UserAccount), TRD 7.3
 *  Traces to  : FR1, FR2, FR3, FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.ac.kingston.ims.common.error.ValidationException;

import java.time.Instant;
import java.util.Objects;

/** JPA entity for table {@code user_account}. */
@Entity
@Table(name = "user_account")
public class UserAccount {

    /** Longest username accepted (matches the column length). */
    public static final int MAX_USERNAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = MAX_USERNAME_LENGTH)
    private String username;

    /** BCrypt hash; the raw password is never stored (NFR1). */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Patient or staff ID; one login per person, so unique (nulls allowed for admin). */
    @Column(name = "person_id", unique = true)
    private Long personId;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected UserAccount() {
    }

    private UserAccount(String username, String passwordHash, Role role, Long personId) {
        this.username = Objects.requireNonNull(username, "username");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.role = Objects.requireNonNull(role, "role");
        this.personId = personId;
        this.enabled = true;
        this.createdAt = Instant.now();
    }

    /**
     * Creates a new, enabled account.
     *
     * @param username     unique login name
     * @param passwordHash BCrypt hash of the password (never the raw password)
     * @param role         account role
     * @param personId     patient or staff ID; must be {@code null} only for ADMIN
     * @return the new account (not yet saved)
     * @throws ValidationException if the personId rule for the role is broken
     */
    public static UserAccount create(String username, String passwordHash, Role role, Long personId) {
        if (role.requiresPersonId() && personId == null) {
            throw new ValidationException("Role " + role + " requires a personId"); // Traces: FR1, FR3
        }
        if (!role.requiresPersonId() && personId != null) {
            throw new ValidationException("Role " + role + " must not have a personId");
        }
        return new UserAccount(username, passwordHash, role, personId);
    }

    /**
     * Blocks future logins (used when a patient or staff member is deleted).
     * Existing tokens expire naturally within 60 minutes. Idempotent.
     */
    public void disable() {
        this.enabled = false;
    }

    /** @return database ID, {@code null} before the first save */
    public Long getId() {
        return id;
    }

    /** @return login name */
    public String getUsername() {
        return username;
    }

    /** @return BCrypt hash of the password */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** @return account role */
    public Role getRole() {
        return role;
    }

    /** @return patient or staff ID, {@code null} for ADMIN */
    public Long getPersonId() {
        return personId;
    }

    /** @return {@code true} if the account may log in */
    public boolean isEnabled() {
        return enabled;
    }

    /** @return when the account was created */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
