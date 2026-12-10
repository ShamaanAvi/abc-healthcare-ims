/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PasswordReader.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Interface for reading a password. The system version hides
 *               the typed characters when a real terminal is attached and
 *               falls back to a plain line when input is piped (scripts,
 *               tests).
 *  Design ref : TRD 13; program to interfaces (CLAUDE.md rule 4)
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.io.Console;

/**
 * Reads a password from the user.
 */
@FunctionalInterface
public interface PasswordReader {

    /**
     * Reads a password.
     *
     * @param prompt text shown before the cursor
     * @param input  console input used when no terminal is attached
     * @return the password, possibly empty
     */
    String read(String prompt, ConsoleInput input);

    /**
     * Returns the reader for this process: hidden input on a terminal, a plain line otherwise.
     *
     * @return the reader
     */
    static PasswordReader system() {
        return (prompt, input) -> {
            Console console = System.console();
            if (console == null) {
                return input.line(prompt);
            }
            char[] password = console.readPassword("%s: ", prompt);
            return password == null ? "" : new String(password);
        };
    }
}
