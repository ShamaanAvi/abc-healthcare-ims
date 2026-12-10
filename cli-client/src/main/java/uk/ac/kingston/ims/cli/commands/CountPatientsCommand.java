/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : CountPatientsCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 5: prints the number of active patients
 *               (GET /api/patients/count).
 *  Design ref : TRD 13, TRD 7.4 (GET /api/patients/count)
 *  Traces to  : FR11, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.model.PatientCountResponse;

/**
 * Shows the active patient count (ADMIN).
 */
public class CountPatientsCommand extends AbstractCommand {

    private static final String PATH = "/api/patients/count";

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public CountPatientsCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "Count patients";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        PatientCountResponse count = api.get(PATH, PatientCountResponse.class);
        out.println("Active patients: " + count.activePatients());
    }
}
