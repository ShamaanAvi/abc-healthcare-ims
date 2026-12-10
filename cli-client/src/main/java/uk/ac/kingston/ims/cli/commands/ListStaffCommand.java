/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ListStaffCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 8: lists medical staff, optionally only doctors or
 *               radiologists (GET /api/staff?type=).
 *  Design ref : TRD 13, TRD 7.5 (GET /api/staff), CWK1 Fig. 3 (MedicalStaff)
 *  Traces to  : FR3, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Scanner;

import tools.jackson.core.type.TypeReference;
import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.TablePrinter;
import uk.ac.kingston.ims.cli.model.PageResponse;
import uk.ac.kingston.ims.cli.model.StaffResponse;

/**
 * Lists medical staff (ADMIN).
 */
public class ListStaffCommand extends AbstractCommand {

    /** Staff shown in one listing. */
    public static final int PAGE_SIZE = 50;

    private static final String PATH = "/api/staff";
    private static final TypeReference<PageResponse<StaffResponse>> PAGE_TYPE = new TypeReference<>() { };

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public ListStaffCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "List staff";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        String type = staffType(input.line("Type: D = doctors, R = radiologists, Enter = all"));
        PageResponse<StaffResponse> result = api.get(ApiClient.withQuery(PATH,
                "type", type, "page", 0, "size", PAGE_SIZE), PAGE_TYPE);
        if (result.content().isEmpty()) {
            out.println("No staff found.");
            return;
        }
        TablePrinter table = new TablePrinter("ID", "Type", "Name", "Registration", "Department", "Can confirm");
        result.content().forEach(staff -> table.addRow(staff.id(), staff.staffType(), staff.fullName(),
                staff.registrationNumber(), staff.department(), staff.canConfirmReports() ? "yes" : "no"));
        table.print(out);
        out.printf("%d of %d staff shown%n", result.content().size(), result.totalElements());
    }

    private static String staffType(String answer) {
        return switch (answer.toUpperCase(Locale.ROOT)) {
            case "D", "DOCTOR" -> "DOCTOR";
            case "R", "RADIOLOGIST" -> "RADIOLOGIST";
            default -> null; // all staff
        };
    }
}
