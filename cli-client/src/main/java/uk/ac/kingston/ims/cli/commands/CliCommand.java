/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : CliCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : The interface every menu item implements. ConsoleMenu only
 *               knows this type, so each command's execute() is chosen at
 *               run time (polymorphism, Command pattern).
 *  Design ref : TRD 13 (CliCommand { label(); execute(api, in); })
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;

/**
 * One action in the CLI menu.
 */
public interface CliCommand {

    /**
     * Returns the text shown for this command in the menu.
     *
     * @return the menu label
     */
    String label();

    /**
     * Runs the command: asks for any input, calls the API and prints the result.
     *
     * @param api client for the gateway, holding the session
     * @param in  console input
     * @throws uk.ac.kingston.ims.cli.ApiException if an API call fails (the menu prints it)
     */
    void execute(ApiClient api, Scanner in);

    /**
     * Tells whether the command needs a session. The menu refuses to run it before login.
     *
     * @return {@code true} by default; only login returns {@code false}
     */
    default boolean requiresLogin() {
        return true;
    }
}
