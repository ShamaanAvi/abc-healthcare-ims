/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : PatientSearchView.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Patient search for staff and admin: search by name or ID,
 *               a table of matches, and "Open history" for the selected
 *               patient. The admin also sees the active-patient count and
 *               total cost.
 *  Design ref : CWK1 Table 12 (IPatientAPI), TRD 7.4, TRD 13a
 *  Traces to  : FR11, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import uk.ac.kingston.ims.desktop.api.model.PatientPage;
import uk.ac.kingston.ims.desktop.api.model.PatientSummary;

import java.util.function.Function;

/** Search screen for ADMIN, DOCTOR and RADIOLOGIST. */
public class PatientSearchView extends View {

    /** Matches shown per search. */
    public static final int PAGE_SIZE = 50;

    private final UserRole role;
    private final TextField searchField = new TextField();
    private final Button searchButton = new Button("Search");
    private final Button historyButton = new Button("Open history");
    private final Label adminTotals = new Label();
    private final TableView<PatientSummary> table = new TableView<>();

    /**
     * @param window the main window
     * @param role   signed-in role (decides whether the admin figures are shown)
     */
    public PatientSearchView(MainWindow window, UserRole role) {
        super(window);
        this.role = role;
    }

    @Override
    public String title() {
        return "Patients";
    }

    @Override
    protected Parent build() {
        searchField.setId("searchField");
        searchField.setPromptText("name or patient ID");
        searchField.setOnAction(event -> search());
        searchButton.setId("searchButton");
        searchButton.setOnAction(event -> search());
        historyButton.setId("historyButton");
        historyButton.setOnAction(event -> openSelected());
        historyButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        adminTotals.setId("adminTotals");
        adminTotals.getStyleClass().add("totals");
        adminTotals.setVisible(role.seesAdminTotals());
        adminTotals.setManaged(role.seesAdminTotals());

        table.setId("patientTable");
        table.setPlaceholder(new Label("No patients found"));
        table.getColumns().add(column("ID", 90, patient -> patient.id()));
        table.getColumns().add(column("Name", 280, patient -> patient.fullName()));
        table.getColumns().add(column("Date of birth", 130, patient -> patient.dateOfBirth()));
        table.getColumns().add(column("Status", 110, patient -> patient.status()));
        table.setRowFactory(view -> {
            TableRow<PatientSummary> row = new TableRow<>();
            row.setOnMouseClicked(click -> {
                if (click.getClickCount() == 2 && !row.isEmpty()) {
                    window.showHistory(row.getItem().id());
                }
            });
            return row;
        });

        HBox.setHgrow(searchField, Priority.ALWAYS);
        HBox searchBar = new HBox(8, searchField, searchButton, historyButton);
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox page = new VBox(12, adminTotals, searchBar, table, message);
        page.setPadding(new Insets(16));
        return page;
    }

    @Override
    public void onShown() {
        search();
        if (role.seesAdminTotals()) { // Traces: FR11 (patient count and total cost)
            window.call(() -> window.gateway().adminTotals(),
                    totals -> adminTotals.setText("Active patients: " + totals.activePatients()
                            + "     Total cost: " + Formats.money(totals.totalCost())),
                    error -> adminTotals.setText(error));
        }
    }

    /** Runs the search with the text in the search box (blank lists every patient). */
    public void search() {
        String query = searchField.getText();
        showMessage("Searching...", false);
        window.call(() -> window.gateway().searchPatients(query, 0, PAGE_SIZE), // Traces: FR13
                this::showResults,
                error -> {
                    table.getItems().clear();
                    showMessage(error, true);
                });
    }

    private void showResults(PatientPage page) {
        table.setItems(FXCollections.observableArrayList(page.content()));
        showMessage(page.totalElements() + " patient(s) found"
                + (page.totalElements() > page.content().size() ? ", first " + page.content().size() + " shown" : ""),
                false);
    }

    private void openSelected() {
        PatientSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            window.showHistory(selected.id());
        }
    }

    private static <V> TableColumn<PatientSummary, V> column(String heading, double width,
                                                             Function<PatientSummary, V> value) {
        TableColumn<PatientSummary, V> column = new TableColumn<>(heading);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        return column;
    }
}
