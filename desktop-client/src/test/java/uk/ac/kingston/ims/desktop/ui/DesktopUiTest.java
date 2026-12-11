/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : DesktopUiTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Headless UI tests (TestFX + Monocle) of the desktop client
 *               against a fake gateway: each role's first screen, admin
 *               totals, search and history, sort order, partial-history
 *               warning, and the error policy (wrong password, 401 back to
 *               login, 403 access denied, unreachable gateway).
 *  Design ref : TRD 13a, Remediation R06
 *  Traces to  : FR4, FR10, FR11, FR12, FR13, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import uk.ac.kingston.ims.desktop.api.GatewayException;
import uk.ac.kingston.ims.desktop.api.model.HistoryEntry;

import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(ApplicationExtension.class)
class DesktopUiTest {

    @BeforeAll
    static void needsTextRendering() {
        HeadlessFx.assumeTextRenderingAvailable();
    }

    private FakeGateway gateway;
    private MainWindow window;

    @Start
    void start(Stage stage) {
        gateway = new FakeGateway();
        window = new MainWindow(stage, gateway, new SameThreadCallRunner(), ZoneOffset.UTC);
        window.showLogin(null);
        stage.show();
    }

    private static void logIn(FxRobot robot, String username, String password) {
        robot.clickOn("#username").write(username);
        robot.clickOn("#password").write(password);
        robot.clickOn("#loginButton");
    }

    private static String text(FxRobot robot, String id) {
        return robot.lookup(id).queryAs(Label.class).getText();
    }

    @SuppressWarnings("unchecked")
    private static <T> TableView<T> table(FxRobot robot, String id) {
        return (TableView<T>) robot.lookup(id).queryAs(TableView.class);
    }

    @Test
    void patient_goesStraightToTheirOwnHistory_withTotal(FxRobot robot) {
        logIn(robot, "paul.patient", "Patient@123");

        assertThat(window.current()).isInstanceOf(HistoryView.class);
        assertThat(text(robot, "#patientHeader")).isEqualTo("Patient 100000: Paul Demo-Patient (born 1980-04-12, ACTIVE)");
        assertThat(table(robot, "#historyTable").getItems()).hasSize(3);
        assertThat(text(robot, "#totalCost")).isEqualTo("Total cost: £100.00");
        assertThat(robot.lookup("#backButton").queryAs(Node.class).isVisible()).isFalse();
        assertThat(text(robot, "#signedInAs")).isEqualTo("Logged in as paul.patient (PATIENT)");
    }

    @Test
    void newestFirst_asksTheServerForDescendingOrder(FxRobot robot) {
        logIn(robot, "paul.patient", "Patient@123");
        robot.clickOn("#newestFirst");

        assertThat(gateway.lastNewestFirst).isTrue();
        TableView<HistoryEntry> history = table(robot, "#historyTable");
        assertThat(history.getItems().getFirst().type()).isEqualTo("REPORT");
    }

    @Test
    void admin_seesTotals_searchesAndOpensAHistory(FxRobot robot) {
        logIn(robot, "admin", "Admin@123");

        assertThat(window.current()).isInstanceOf(PatientSearchView.class);
        assertThat(text(robot, "#adminTotals")).isEqualTo("Active patients: 23     Total cost: £4604.00");
        assertThat(table(robot, "#patientTable").getItems()).hasSize(1);

        robot.clickOn("#searchField").write("Nobody");
        robot.clickOn("#searchButton");
        assertThat(table(robot, "#patientTable").getItems()).isEmpty();

        robot.doubleClickOn("#searchField").eraseText(6).write("Paul");
        robot.clickOn("#searchButton");
        robot.clickOn("Paul Demo-Patient");
        robot.clickOn("#historyButton");
        assertThat(window.current()).isInstanceOf(HistoryView.class);
        assertThat(robot.lookup("#backButton").queryAs(Node.class).isVisible()).isTrue();

        robot.clickOn("#backButton");
        assertThat(window.current()).isInstanceOf(PatientSearchView.class);
    }

    @Test
    void doctor_doesNotSeeAdminTotals(FxRobot robot) {
        logIn(robot, "dana.doctor", "Doctor@123");

        assertThat(window.current()).isInstanceOf(PatientSearchView.class);
        assertThat(robot.lookup("#adminTotals").queryAs(Node.class).isVisible()).isFalse();
    }

    @Test
    void wrongPassword_staysOnLoginWithTheServerMessage(FxRobot robot) {
        logIn(robot, "admin", "wrong-password");

        assertThat(window.current()).isInstanceOf(LoginView.class);
        assertThat(text(robot, "#message")).isEqualTo("Login failed: Invalid username or password");
    }

    @Test
    void emptyFields_areCheckedBeforeCallingTheServer(FxRobot robot) {
        robot.clickOn("#loginButton");

        assertThat(text(robot, "#message")).isEqualTo("Enter your username and password.");
        assertThat(gateway.session).isNull();
    }

    @Test
    void revokedOrExpiredToken_endsTheSessionAndReturnsToLogin(FxRobot robot) {
        logIn(robot, "paul.patient", "Patient@123");
        gateway.nextHistoryFailure = new GatewayException(401, "Token has been revoked", "test");

        robot.clickOn("#newestFirst");

        assertThat(window.current()).isInstanceOf(LoginView.class);
        assertThat(text(robot, "#message"))
                .isEqualTo("Your session has ended (Token has been revoked). Please log in again.");
        assertThat(text(robot, "#signedInAs")).isEqualTo("Not logged in");
    }

    @Test
    void refusedHistory_showsAccessDenied(FxRobot robot) {
        gateway.nextHistoryFailure = new GatewayException(403, "You may only access your own patient records", "test");
        logIn(robot, "paul.patient", "Patient@123");

        assertThat(text(robot, "#message")).isEqualTo("Access denied: You may only access your own patient records");
        assertThat(table(robot, "#historyTable").getItems()).isEmpty();
    }

    @Test
    void partialHistory_showsTheWarning(FxRobot robot) {
        gateway.partialHistory = true;
        logIn(robot, "paul.patient", "Patient@123");

        assertThat(text(robot, "#warnings")).isEqualTo("Incomplete: billing-service did not answer");
    }

    @Test
    void unreachableGateway_isExplained(FxRobot robot) {
        gateway.nextLoginFailure = new GatewayException(GatewayException.NO_RESPONSE,
                "Cannot reach the API at http://localhost:8080 (ConnectException)", null);
        logIn(robot, "admin", "Admin@123");

        assertThat(text(robot, "#message")).isEqualTo(
                "Cannot reach the API at http://localhost:8080 (ConnectException). Is the system running (docker compose up)?");
    }

    @Test
    void logout_returnsToLogin(FxRobot robot) {
        logIn(robot, "admin", "Admin@123");
        robot.clickOn("#logoutButton");

        assertThat(window.current()).isInstanceOf(LoginView.class);
        assertThat(gateway.session).isNull();
    }
}
