/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : CreatePatientRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Body of POST /api/patients (admin registers a patient and their
 *               login).
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.time.LocalDate;
import java.util.List;

/**
 * New patient and login details.
 *
 * @param fullName    full name
 * @param address     postal address
 * @param dateOfBirth date of birth
 * @param email       email address
 * @param phone       phone number, may be {@code null}
 * @param nhsNumber   NHS number, may be {@code null}
 * @param conditions  known conditions, may be empty
 * @param username    login name for the patient
 * @param password    initial password
 */
public record CreatePatientRequest(String fullName, Address address, LocalDate dateOfBirth, String email,
                                   String phone, String nhsNumber, List<String> conditions,
                                   String username, String password) {

    /** Keeps personal details and the password out of anything that prints the record. */
    @Override
    public String toString() {
        return "CreatePatientRequest[username=" + username + "]";
    }
}
