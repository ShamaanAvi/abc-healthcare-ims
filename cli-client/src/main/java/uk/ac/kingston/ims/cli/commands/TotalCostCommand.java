/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : TotalCostCommand.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Menu 6: prints the system-wide total cost from billing
 *               (GET /api/billing/summary).
 *  Design ref : TRD 13, TRD 7.9 (GET /api/billing/summary)
 *  Traces to  : FR11, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.commands;

import java.io.PrintStream;
import java.util.Scanner;

import uk.ac.kingston.ims.cli.ApiClient;
import uk.ac.kingston.ims.cli.TablePrinter;
import uk.ac.kingston.ims.cli.model.BillingSummaryResponse;

/**
 * Shows the total cost of all charges (ADMIN).
 */
public class TotalCostCommand extends AbstractCommand {

    private static final String PATH = "/api/billing/summary";

    /**
     * Creates the command.
     *
     * @param out where results are printed
     */
    public TotalCostCommand(PrintStream out) {
        super(out);
    }

    @Override
    public String label() {
        return "Total cost (billing summary)";
    }

    @Override
    public void execute(ApiClient api, Scanner in) {
        BillingSummaryResponse summary = api.get(PATH, BillingSummaryResponse.class);
        out.println("Total cost:      " + TablePrinter.money(summary.totalCost()));
        out.println("Patients billed: " + summary.patientsBilled());
        out.println("Charges:         " + summary.chargeCount());
    }
}
