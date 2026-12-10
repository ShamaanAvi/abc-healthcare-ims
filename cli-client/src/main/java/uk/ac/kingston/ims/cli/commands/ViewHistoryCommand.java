/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ViewHistoryCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 7: prints a patient's date-ordered history and total
 *               cost (GET /api/patients/{id}/history). A patient login defaults to
 *               their own ID; any other ID is refused by the server (403, audited).
 *  Design ref : TRD 13, TRD 7.4 (GET /api/patients/{id}/history), CWK1 Fig. 6
 *  Traces to  : FR12, FR4, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.TablePrinter;
import uk.ac.kingston.ims.cli.model.LoginResponse;
import uk.ac.kingston.ims.cli.model.PatientHistoryResponse;

/**
 * Shows one patient's history (staff, or the patient themselves).
 */
public class ViewHistoryCommand extends AbstractCommand {

    private static final String PATIENT_ROLE = "PATIENT";

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public ViewHistoryCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "View patient history";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        Long ownId = api.session().filter(session -> PATIENT_ROLE.equals(session.role()))
                .map(LoginResponse::personId).orElse(null);
        long patientId = input.number("Patient ID", ownId);
        boolean newestFirst = input.confirm("Newest first?");
        PatientHistoryResponse history = api.get(ApiClient.withQuery("/api/patients/" + patientId + "/history",
                "order", newestFirst ? "desc" : "asc"), PatientHistoryResponse.class);

        out.println("Patient " + history.patient().id() + ": " + history.patient().fullName()
                + " (born " + history.patient().dateOfBirth() + ", " + history.patient().status() + ")");
        if (history.entries().isEmpty()) {
            out.println("No history yet.");
        } else {
            TablePrinter table = new TablePrinter("Date", "Type", "Description", "Amount").alignRight(3);
            history.entries().forEach(entry -> table.addRow(TablePrinter.dateTime(entry.timestamp()),
                    entry.type(), entry.description(), entry.amount() == null ? null : TablePrinter.money(entry.amount())));
            table.print(out);
        }
        out.println("Total cost: " + (history.totalCost() == null ? "not available" : TablePrinter.money(history.totalCost())));
        if (history.partial()) {
            out.println("Some information is missing:");
            history.warnings().forEach(warning -> out.println("  - " + warning));
        }
    }
}
