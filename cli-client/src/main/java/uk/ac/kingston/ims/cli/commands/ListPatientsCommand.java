/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ListPatientsCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 2: lists active patients a page at a time, with an
 *               optional name/ID search (GET /api/patients?q=&page=&size=).
 *  Design ref : TRD 13, TRD 7.4 (GET /api/patients)
 *  Traces to  : FR13, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import tools.jackson.core.type.TypeReference;
import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.TablePrinter;
import uk.ac.kingston.ims.cli.model.PageResponse;
import uk.ac.kingston.ims.cli.model.PatientResponse;

/**
 * Lists patients (staff roles).
 */
public class ListPatientsCommand extends AbstractCommand {

    /** Patients shown per page. */
    public static final int PAGE_SIZE = 15;

    private static final String PATH = "/api/patients";
    private static final TypeReference<PageResponse<PatientResponse>> PAGE_TYPE = new TypeReference<>() { };

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public ListPatientsCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "List patients";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        String search = input.optional("Search by name or ID");
        int page = 0;
        while (true) {
            PageResponse<PatientResponse> result = api.get(ApiClient.withQuery(PATH,
                    "q", search, "page", page, "size", PAGE_SIZE, "sort", "id,asc"), PAGE_TYPE);
            if (result.content().isEmpty()) {
                out.println(search == null ? "No patients registered." : "No patients match \"" + search + "\".");
                return;
            }
            TablePrinter table = new TablePrinter("ID", "Name", "Date of birth", "Email", "Status");
            result.content().forEach(patient -> table.addRow(patient.id(), patient.fullName(),
                    patient.dateOfBirth(), patient.email(), patient.status()));
            table.print(out);
            out.printf("Page %d of %d (%d patients)%n", result.page() + 1, result.totalPages(),
                    result.totalElements());
            if (!result.hasNext() || !input.line("Enter for the next page, q to stop").isEmpty()) {
                return;
            }
            page++;
        }
    }
}
