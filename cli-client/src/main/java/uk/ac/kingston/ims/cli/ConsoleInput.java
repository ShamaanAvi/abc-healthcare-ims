/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ConsoleInput.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Prompt helpers shared by the commands: required text,
 *               optional text, whole numbers, dates and yes/no answers. Each
 *               re-asks until the input is valid. End of input throws
 *               NoSuchElementException so the menu can exit cleanly.
 *  Design ref : TRD 13
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.io.PrintStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Reads validated answers from the console.
 */
public final class ConsoleInput {

    /** Unicode byte order mark; dropped from the start of a line. */
    static final String BYTE_ORDER_MARK = "﻿";

    private final Scanner in;
    private final PrintStream out;

    /**
     * Creates the helper.
     *
     * @param in  where answers are read from
     * @param out where prompts are printed
     */
    public ConsoleInput(Scanner in, PrintStream out) {
        this.in = in;
        this.out = out;
    }

    /**
     * Prints a prompt and reads one trimmed line.
     *
     * @param prompt text shown before the cursor
     * @return the line, possibly empty
     * @throws NoSuchElementException at end of input
     */
    public String line(String prompt) {
        out.print(prompt + ": ");
        out.flush();
        if (!in.hasNextLine()) {
            throw new NoSuchElementException("End of input");
        }
        String text = in.nextLine();
        if (text.startsWith(BYTE_ORDER_MARK)) {
            text = text.substring(1); // Windows PowerShell adds a BOM to piped input
        }
        return text.strip();
    }

    /**
     * Reads a line that must not be empty.
     *
     * @param prompt text shown before the cursor
     * @return the non-empty line
     */
    public String required(String prompt) {
        while (true) {
            String value = line(prompt);
            if (!value.isEmpty()) {
                return value;
            }
            out.println("  A value is required.");
        }
    }

    /**
     * Reads an optional line.
     *
     * @param prompt text shown before the cursor
     * @return the line, or {@code null} if left empty
     */
    public String optional(String prompt) {
        String value = line(prompt + " (optional)");
        return value.isEmpty() ? null : value;
    }

    /**
     * Reads a whole number; an empty answer gives the default when there is one.
     *
     * @param prompt       text shown before the cursor
     * @param defaultValue value used for an empty answer, or {@code null} to require one
     * @return the number
     */
    public long number(String prompt, Long defaultValue) {
        String label = defaultValue == null ? prompt : prompt + " [" + defaultValue + "]";
        while (true) {
            String value = line(label);
            if (value.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException ex) {
                out.println("  Please enter a whole number.");
            }
        }
    }

    /**
     * Reads a date in ISO format (yyyy-MM-dd).
     *
     * @param prompt text shown before the cursor
     * @return the date
     */
    public LocalDate date(String prompt) {
        while (true) {
            String value = line(prompt + " (yyyy-mm-dd)");
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException ex) {
                out.println("  Please enter a date such as 1990-04-21.");
            }
        }
    }

    /**
     * Asks a yes/no question; anything other than y or yes counts as no.
     *
     * @param question question text
     * @return {@code true} for yes
     */
    public boolean confirm(String question) {
        String answer = line(question + " (y/N)").toLowerCase();
        return answer.equals("y") || answer.equals("yes");
    }
}
