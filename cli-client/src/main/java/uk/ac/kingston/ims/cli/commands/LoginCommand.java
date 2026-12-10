/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : LoginCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 1: asks for username and password, logs in through
 *               POST /api/auth/login and keeps the JWT in the ApiClient.
 *  Design ref : TRD 13, TRD 7.3 (POST /api/auth/login)
 *  Traces to  : FR4, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.ApiException;
import uk.ac.kingston.ims.cli.ConsoleInput;
import uk.ac.kingston.ims.cli.PasswordReader;
import uk.ac.kingston.ims.cli.model.LoginResponse;

/**
 * Logs in (any role; the server decides what each role may do).
 */
public class LoginCommand extends AbstractCommand {

    private static final int UNAUTHORIZED = 401;

    private final PasswordReader passwordReader;

    /**
     * Creates the command.
     *
     * @param out            where results are printed
     * @param passwordReader how the password is read
     */
    public LoginCommand(PrintStream out, PasswordReader passwordReader) {
        super(out);
        this.passwordReader = passwordReader;
    }

    @Override
    public String label() {
        return "Login";
    }

    @Override
    public boolean requiresLogin() {
        return false;
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        ConsoleInput input = input(in);
        String username = input.required("Username");
        String password = passwordReader.read("Password", input);
        api.logout(); // a failed login must not leave the previous session active
        LoginResponse session;
        try {
            session = api.login(username, password);
        } catch (ApiException ex) {
            if (ex.status() != UNAUTHORIZED) {
                throw ex; // the menu explains other failures (API down, 5xx)
            }
            out.println("Login failed: " + ex.getMessage() + ".");
            return;
        }
        out.println("Logged in as " + session.username() + " (" + session.role() + ")"
                + (session.personId() == null ? "" : ", ID " + session.personId()) + ".");
    }
}
