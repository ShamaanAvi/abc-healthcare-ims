/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ConsoleMenu.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Prints the numbered menu, reads a choice, picks the command
 *               with a switch and runs it. Refuses commands that need a
 *               session before login, and turns ApiException into a short
 *               message (selection on the HTTP status).
 *  Design ref : TRD 13 (menu), CWK1 Fig. 2 (second client of the gateway)
 *  Traces to  : FR14, FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.io.PrintStream;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.commands.AddPatientCommand;
import uk.ac.kingston.ims.cli.commands.CliCommand;
import uk.ac.kingston.ims.cli.commands.CountPatientsCommand;
import uk.ac.kingston.ims.cli.commands.DeletePatientCommand;
import uk.ac.kingston.ims.cli.commands.ListPatientsCommand;
import uk.ac.kingston.ims.cli.commands.ListStaffCommand;
import uk.ac.kingston.ims.cli.commands.LoginCommand;
import uk.ac.kingston.ims.cli.commands.TotalCostCommand;
import uk.ac.kingston.ims.cli.commands.ViewHistoryCommand;

/**
 * The CLI main menu.
 */
public class ConsoleMenu {

    /** Menu title (TRD 13). */
    public static final String TITLE = "=== ABC Healthcare IMS (CLI) ===";
    /** Choice that leaves the program. */
    public static final String EXIT_CHOICE = "0";

    private final ApiClient api;
    private final Scanner in;
    private final PrintStream out;
    private final CliCommand login;
    private final CliCommand listPatients;
    private final CliCommand addPatient;
    private final CliCommand deletePatient;
    private final CliCommand countPatients;
    private final CliCommand totalCost;
    private final CliCommand viewHistory;
    private final CliCommand listStaff;

    /**
     * Creates the menu and its commands.
     *
     * @param api            client for the gateway
     * @param in             console input
     * @param out            console output
     * @param passwordReader how passwords are read
     */
    public ConsoleMenu(ApiClient api, Scanner in, PrintStream out, PasswordReader passwordReader) {
        this.api = api;
        this.in = in;
        this.out = out;
        this.login = new LoginCommand(out, passwordReader);
        this.listPatients = new ListPatientsCommand(out);
        this.addPatient = new AddPatientCommand(out, passwordReader);
        this.deletePatient = new DeletePatientCommand(out);
        this.countPatients = new CountPatientsCommand(out);
        this.totalCost = new TotalCostCommand(out);
        this.viewHistory = new ViewHistoryCommand(out);
        this.listStaff = new ListStaffCommand(out);
    }

    /**
     * Shows the menu until the user chooses 0 or input ends.
     */
    public void run() {
        while (true) {
            printMenu();
            String choice;
            try {
                choice = new ConsoleInput(in, out).line("Choose");
            } catch (NoSuchElementException ex) {
                break; // end of input (Ctrl+D / Ctrl+Z, or a piped script ran out)
            }
            if (EXIT_CHOICE.equals(choice)) {
                break;
            }
            if (choice.isEmpty()) {
                continue; // just Enter: show the menu again
            }
            CliCommand command = commandFor(choice);
            if (command == null) {
                out.println("Unknown option \"" + choice + "\". Enter a number from the menu.");
            } else if (!runCommand(command)) {
                break;
            }
        }
        out.println("Goodbye.");
    }

    /**
     * Maps a menu choice to its command.
     *
     * @param choice the text the user typed
     * @return the command, or {@code null} for an unknown choice
     */
    CliCommand commandFor(String choice) {
        return switch (choice) {
            case "1" -> login;
            case "2" -> listPatients;
            case "3" -> addPatient;
            case "4" -> deletePatient;
            case "5" -> countPatients;
            case "6" -> totalCost;
            case "7" -> viewHistory;
            case "8" -> listStaff;
            default -> null;
        };
    }

    /**
     * Returns the commands in menu order (item 1 first).
     *
     * @return the commands
     */
    List<CliCommand> commands() {
        return List.of(login, listPatients, addPatient, deletePatient, countPatients, totalCost, viewHistory,
                listStaff);
    }

    /**
     * Turns a failed call into a message for the user.
     *
     * @param ex the failure
     * @return the message, with field errors and the correlation ID where useful
     */
    static String describe(ApiException ex) {
        String message = switch (ex.status()) {
            case ApiException.NO_RESPONSE -> ex.getMessage() + ". Is the system running (docker compose up)?";
            case 400 -> "Invalid input: " + ex.getMessage() + fieldErrorText(ex.fieldErrors());
            case 401 -> "Not logged in or session expired: " + ex.getMessage() + ". Choose 1 to log in.";
            case 403 -> "Access denied: " + ex.getMessage();
            case 404 -> "Not found: " + ex.getMessage();
            case 409 -> "Conflict: " + ex.getMessage();
            default -> "Error " + ex.status() + ": " + ex.getMessage();
        };
        boolean serverSide = ex.status() >= 500;
        return serverSide && ex.correlationId() != null
                ? message + " (correlation ID " + ex.correlationId() + ")"
                : message;
    }

    private boolean runCommand(CliCommand command) {
        if (command.requiresLogin() && !api.isLoggedIn()) {
            out.println("Please log in first (option 1).");
            return true;
        }
        try {
            command.execute(api, in);
        } catch (ApiException ex) {
            out.println(describe(ex));
        } catch (NoSuchElementException ex) {
            return false; // input ended in the middle of a command
        }
        return true;
    }

    private void printMenu() {
        out.println();
        out.println(TITLE);
        out.println(api.session()
                .map(session -> "Logged in as " + session.username() + " (" + session.role() + ")")
                .orElse("Not logged in. API: " + api.baseUri()));
        List<CliCommand> items = commands();
        for (int index = 0; index < items.size(); index++) {
            out.println((index + 1) + ". " + items.get(index).label());
        }
        out.println(EXIT_CHOICE + ". Exit");
    }

    private static String fieldErrorText(Map<String, String> fieldErrors) {
        StringBuilder text = new StringBuilder();
        fieldErrors.forEach((field, error) -> text.append(System.lineSeparator())
                .append("  - ").append(field).append(": ").append(error));
        return text.toString();
    }
}
