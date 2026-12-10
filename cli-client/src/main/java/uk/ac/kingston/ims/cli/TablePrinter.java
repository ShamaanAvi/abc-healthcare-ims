/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : TablePrinter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Prints rows as a fixed-width text table with a header rule;
 *               sizes each column to its widest cell, truncates long cells and
 *               can right-align number columns. Also holds the CLI's money and
 *               date formats.
 *  Design ref : TRD 13
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Text table for console output.
 */
public final class TablePrinter {

    /** Longest cell printed before it is cut with "...". */
    public static final int MAX_CELL_WIDTH = 48;
    /** Text printed for a missing value. */
    public static final String EMPTY_CELL = "-";

    private static final String COLUMN_GAP = "  ";
    private static final String ELLIPSIS = "...";
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final List<String> headers;
    private final List<List<String>> rows = new ArrayList<>();
    private final Set<Integer> rightAligned = new HashSet<>();

    /**
     * Creates a table with the given column headers.
     *
     * @param headers column headers, left to right
     */
    public TablePrinter(String... headers) {
        this.headers = List.of(headers);
    }

    /**
     * Right-aligns a column (for amounts and counts).
     *
     * @param column zero-based column index
     * @return this table
     */
    public TablePrinter alignRight(int column) {
        rightAligned.add(column);
        return this;
    }

    /**
     * Adds a row. {@code null} cells print as {@value #EMPTY_CELL}; missing trailing cells are blank.
     *
     * @param cells cell values, converted with {@code toString}
     * @return this table
     * @throws IllegalArgumentException if there are more cells than columns
     */
    public TablePrinter addRow(Object... cells) {
        if (cells.length > headers.size()) {
            throw new IllegalArgumentException("Row has " + cells.length + " cells but the table has "
                    + headers.size() + " columns");
        }
        List<String> row = new ArrayList<>(Arrays.stream(cells).map(TablePrinter::cellText).toList());
        while (row.size() < headers.size()) {
            row.add("");
        }
        rows.add(row);
        return this;
    }

    /**
     * Returns the number of rows added.
     *
     * @return row count
     */
    public int rowCount() {
        return rows.size();
    }

    /**
     * Prints the header, a rule and every row.
     *
     * @param out stream to print to
     */
    public void print(PrintStream out) {
        int[] widths = columnWidths();
        out.println(formatRow(headers, widths));
        StringBuilder rule = new StringBuilder();
        for (int column = 0; column < widths.length; column++) {
            if (column > 0) {
                rule.append(COLUMN_GAP);
            }
            rule.append("-".repeat(widths[column]));
        }
        out.println(rule);
        rows.forEach(row -> out.println(formatRow(row, widths)));
    }

    /**
     * Formats an amount in pounds sterling, for example {@code £252.00}.
     *
     * @param amount amount in GBP, may be {@code null}
     * @return the formatted amount, or {@value #EMPTY_CELL}
     */
    public static String money(BigDecimal amount) {
        return amount == null ? EMPTY_CELL : "£" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Formats an instant as local date and time, for example {@code 2026-12-10 14:05}.
     *
     * @param instant instant, may be {@code null}
     * @return the formatted time, or {@value #EMPTY_CELL}
     */
    public static String dateTime(Instant instant) {
        return instant == null ? EMPTY_CELL : DATE_TIME.format(instant);
    }

    private int[] columnWidths() {
        int[] widths = headers.stream().mapToInt(String::length).toArray();
        for (List<String> row : rows) {
            for (int column = 0; column < widths.length; column++) {
                widths[column] = Math.max(widths[column], row.get(column).length());
            }
        }
        return widths;
    }

    private String formatRow(List<String> cells, int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int column = 0; column < widths.length; column++) {
            if (column > 0) {
                line.append(COLUMN_GAP);
            }
            String format = rightAligned.contains(column) ? "%" + widths[column] + "s" : "%-" + widths[column] + "s";
            line.append(String.format(format, cells.get(column)));
        }
        return line.toString().stripTrailing();
    }

    private static String cellText(Object value) {
        if (value == null) {
            return EMPTY_CELL;
        }
        String text = value.toString().replaceAll("\\s+", " ").strip();
        if (text.length() > MAX_CELL_WIDTH) {
            return text.substring(0, MAX_CELL_WIDTH - ELLIPSIS.length()) + ELLIPSIS;
        }
        return text;
    }
}
