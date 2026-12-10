/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : DeletePatientCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 4: shows the patient, asks for confirmation, then
 *               deactivates them through DELETE /api/patients/{id} (admin only).
 *  Design ref : TRD 13, TRD 7.4 (DELETE /api/patients/{id}), CWK1 Patient.deactivate()
 *  Traces to  : FR2, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.model.PatientResponse;

/**
 * Deletes (deactivates) a patient and disables their login (ADMIN).
 */
public class DeletePatientCommand extends AbstractCommand {

    private static final String PATH = "/api/patients/";

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public DeletePatientCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "Delete patient";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        long patientId = input.number("Patient ID", null);
        PatientResponse patient = api.get(PATH + patientId, PatientResponse.class); // 404 if unknown
        if (!input.confirm("Delete patient " + patient.id() + " " + patient.fullName() + "?")) {
            out.println("Cancelled.");
            return;
        }
        api.delete(PATH + patientId);
        out.println("Patient " + patientId + " deleted (deactivated, login disabled).");
    }
}
