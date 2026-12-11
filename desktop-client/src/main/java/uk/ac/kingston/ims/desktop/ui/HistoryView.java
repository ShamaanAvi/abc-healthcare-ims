/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : HistoryView.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : One patient's history: header, date-ordered table of
 *               images, tasks with charges and reports, the total cost, and
 *               a warning when the history is partial. Newest or oldest
 *               first. A patient sees only their own (the server refuses
 *               any other with 403, shown here as access denied).
 *  Design ref : CWK1 Fig. 6 (API composition), TRD 7.4, TRD 13a
 *  Traces to  : FR4, FR10, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import uk.ac.kingston.ims.desktop.api.model.HistoryEntry;
import uk.ac.kingston.ims.desktop.api.model.PatientHistory;
import uk.ac.kingston.ims.desktop.api.model.PatientSummary;

import java.util.function.Function;

/** History screen. */
public class HistoryView extends View {

    private final Long patientId;
    private final boolean canGoBack;
    private final Label header = new Label();
    private final CheckBox newestFirst = new CheckBox("Newest first");
    private final Button backButton = new Button("Back to patients");
    private final Label totalCost = new Label();
    private final Label warnings = new Label();
    private final TableView<HistoryEntry> table = new TableView<>();

    /**
     * @param window    the main window
     * @param patientId patient to show (a patient's own ID from the login)
     * @param canGoBack {@code true} for staff, who came from patient search
     */
    public HistoryView(MainWindow window, Long patientId, boolean canGoBack) {
        super(window);
        this.patientId = patientId;
        this.canGoBack = canGoBack;
    }

    @Override
    public String title() {
        return "Patient history";
    }

    @Override
    protected Parent build() {
        header.setId("patientHeader");
        header.getStyleClass().add("heading");
        newestFirst.setId("newestFirst");
        newestFirst.setOnAction(event -> load());
        backButton.setId("backButton");
        backButton.setVisible(canGoBack);
        backButton.setManaged(canGoBack);
        backButton.setOnAction(event -> window.showHome());
        totalCost.setId("totalCost");
        totalCost.getStyleClass().add("totals");
        warnings.setId("warnings");
        warnings.getStyleClass().add("warning");
        warnings.setWrapText(true);

        table.setId("historyTable");
        table.setPlaceholder(new Label("No history yet"));
        table.getColumns().add(column("Date", 140, entry -> Formats.dateTime(entry.timestamp(), window.zone())));
        table.getColumns().add(column("Type", 170, HistoryEntry::type));
        table.getColumns().add(column("Description", 420, HistoryEntry::description));
        TableColumn<HistoryEntry, String> amount = column("Amount", 100, entry -> entry.amount() == null
                ? Formats.NONE : Formats.money(entry.amount()));
        amount.setStyle("-fx-alignment: CENTER-RIGHT;");
        table.getColumns().add(amount);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(12, backButton, header, spacer, newestFirst);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox page = new VBox(12, top, table, totalCost, warnings, message);
        page.setPadding(new Insets(16));
        return page;
    }

    @Override
    public void onShown() {
        load();
    }

    /** Reads the history again in the chosen order. */
    public void load() {
        if (patientId == null) {
            showMessage("This account is not linked to a patient record.", true);
            return;
        }
        showMessage("Loading...", false);
        boolean newest = newestFirst.isSelected();
        window.call(() -> window.gateway().history(patientId, newest), // Traces: FR12 (date order)
                this::showHistory,
                error -> {
                    table.getItems().clear();
                    header.setText("Patient " + patientId);
                    totalCost.setText("");
                    warnings.setText("");
                    showMessage(error, true); // Traces: FR4 (403 for another patient's history)
                });
    }

    private void showHistory(PatientHistory history) {
        PatientSummary patient = history.patient();
        header.setText(patient == null ? "Patient " + patientId
                : "Patient " + patient.id() + ": " + patient.fullName()
                + " (born " + patient.dateOfBirth() + ", " + patient.status() + ")");
        table.setItems(FXCollections.observableArrayList(history.entries()));
        totalCost.setText("Total cost: " + Formats.money(history.totalCost())); // Traces: FR10
        warnings.setText(history.partial() && history.warnings() != null && !history.warnings().isEmpty()
                ? "Incomplete: " + String.join("; ", history.warnings())
                : "");
        showMessage(history.entries().size() + " entries", false);
    }

    private static <V> TableColumn<HistoryEntry, V> column(String heading, double width,
                                                           Function<HistoryEntry, V> value) {
        TableColumn<HistoryEntry, V> column = new TableColumn<>(heading);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        return column;
    }
}
