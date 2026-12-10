/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : AddPatientCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 3: asks for the patient's details and login, then
 *               registers them through POST /api/patients (admin only). Validation
 *               errors come back as ApiError field errors and the menu prints them.
 *  Design ref : TRD 13, TRD 7.4 (POST /api/patients), CWK1 Fig. 3 (Patient, Address)
 *  Traces to  : FR1, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.PasswordReader;
import uk.ac.kingston.ims.cli.model.Address;
import uk.ac.kingston.ims.cli.model.CreatePatientRequest;
import uk.ac.kingston.ims.cli.model.PatientResponse;

/**
 * Registers a patient and their login (ADMIN).
 */
public class AddPatientCommand extends AbstractCommand {

    private static final String PATH = "/api/patients";

    private final PasswordReader passwordReader;

    /**
     * Creates the command.
     *
     * @param out            where results are printed
     * @param passwordReader how the new login's password is read
     */
    public AddPatientCommand(PrintStream out, PasswordReader passwordReader) {
        super(out);
        this.passwordReader = passwordReader;
    }

    @Override
    public String label() {
        return "Add patient";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        String fullName = input.required("Full name");
        Address address = new Address(input.required("Address line 1"), input.required("City"),
                input.required("Postcode"), input.required("Country"));
        CreatePatientRequest request = new CreatePatientRequest(fullName, address,
                input.date("Date of birth"), input.required("Email"), input.optional("Phone"),
                input.optional("NHS number"), conditions(input.optional("Conditions, comma separated")),
                input.required("Login username"), passwordReader.read("Login password", input));
        PatientResponse created = api.post(PATH, request, PatientResponse.class);
        out.println("Registered patient " + created.id() + " with login " + request.username() + ".");
    }

    private static List<String> conditions(String commaSeparated) {
        if (commaSeparated == null) {
            return List.of();
        }
        return Arrays.stream(commaSeparated.split(",")).map(String::strip).filter(text -> !text.isEmpty()).toList();
    }
}
