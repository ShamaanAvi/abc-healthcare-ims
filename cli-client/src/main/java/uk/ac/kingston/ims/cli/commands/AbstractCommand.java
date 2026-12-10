/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : AbstractCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Base class for the menu commands: holds the output stream and
 *               builds the ConsoleInput used for prompts.
 *  Design ref : TRD 13 (abstract class + inheritance)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ConsoleInput;

/**
 * Shared state and helpers for every {@link CliCommand}.
 */
public abstract class AbstractCommand implements CliCommand {

    /** Where the command prints its results. */
    protected final PrintStream out;

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    protected AbstractCommand(PrintStream out) {
        this.out = out;
    }

    /**
     * Wraps the scanner in a prompt helper that prints to this command's stream.
     *
     * @param in console input
     * @return the prompt helper
     */
    protected ConsoleInput input(Scanner in) {
        return new ConsoleInput(in, out);
    }
}
