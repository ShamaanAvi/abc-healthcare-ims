/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : TablePrinterTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Unit tests for TablePrinter: column widths, missing values,
 *               truncation, right alignment and the money/date formats.
 *  Design ref : TRD 13, TRD 15 (testing)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class TablePrinterTest {

    private static String render(TablePrinter table) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        table.print(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void sizesColumnsToTheWidestCellAndPrintsARule() {
        String text = render(new TablePrinter("ID", "Name").addRow(100000, "Paul Patient").addRow(7, "Al"));

        assertThat(text.lines()).containsExactly(
                "ID      Name",
                "------  ------------",
                "100000  Paul Patient",
                "7       Al");
    }

    @Test
    void printsMissingValuesAsDashAndPadsShortRows() {
        String text = render(new TablePrinter("A", "B", "C").addRow("x", null));

        assertThat(text.lines().toList().get(2)).isEqualTo("x  -");
    }

    @Test
    void truncatesLongCellsAndFlattensLineBreaks() {
        String text = render(new TablePrinter("Text").addRow("line one\nline two " + "z".repeat(80)));

        String row = text.lines().toList().get(2);
        assertThat(row).hasSize(TablePrinter.MAX_CELL_WIDTH).startsWith("line one line two").endsWith("...");
    }

    @Test
    void rightAlignsChosenColumns() {
        String text = render(new TablePrinter("Item", "Amount").alignRight(1)
                .addRow("Upload", "£36.00").addRow("Review", "£144.00"));

        assertThat(text.lines().toList()).contains("Upload   £36.00", "Review  £144.00");
    }

    @Test
    void rejectsRowsWiderThanTheHeader() {
        assertThatThrownBy(() -> new TablePrinter("Only").addRow("a", "b"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void formatsMoneyWithTwoDecimals() {
        assertThat(TablePrinter.money(new BigDecimal("252"))).isEqualTo("£252.00");
        assertThat(TablePrinter.money(new BigDecimal("36.005"))).isEqualTo("£36.01");
        assertThat(TablePrinter.money(null)).isEqualTo(TablePrinter.EMPTY_CELL);
        assertThat(TablePrinter.dateTime(null)).isEqualTo(TablePrinter.EMPTY_CELL);
    }
}
