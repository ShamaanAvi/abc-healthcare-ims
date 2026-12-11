/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : DesktopLiveTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Full-stack test of the desktop client: the real UI and HTTP
 *               client against the running gateway (headless). Admin sees
 *               the same totals as the API, searches patient 100000 and
 *               opens the £320.00 history; the seed patient sees only their
 *               own history without the draft report; the screens are saved
 *               as PNG under target/screenshots. Skipped unless
 *               -Dims.live.api=<gateway URL> is given.
 *  Design ref : Remediation R06 (option B), TRD 13a
 *  Traces to  : FR4, FR11, FR12, FR13, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import uk.ac.kingston.ims.desktop.api.HttpImsGateway;
import uk.ac.kingston.ims.desktop.api.model.AdminTotals;
import uk.ac.kingston.ims.desktop.api.model.HistoryEntry;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(ApplicationExtension.class)
@EnabledIfSystemProperty(named = "ims.live.api", matches = "https?://.+")
class DesktopLiveTest {

    @BeforeAll
    static void needsTextRendering() {
        HeadlessFx.assumeTextRenderingAvailable();
    }

    private static final Path SCREENSHOTS = Path.of("target", "screenshots");

    private HttpImsGateway gateway;
    private MainWindow window;
    private Stage stage;

    @Start
    void start(Stage primaryStage) {
        stage = primaryStage;
        gateway = new HttpImsGateway(URI.create(System.getProperty("ims.live.api")));
        window = new MainWindow(stage, gateway, new BackgroundCallRunner(), ZoneOffset.UTC);
        window.showLogin(null);
        stage.show();
    }

    private static void waitUntil(BooleanSupplier condition) throws Exception {
        WaitForAsyncUtils.waitFor(20, TimeUnit.SECONDS, condition::getAsBoolean);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static String text(FxRobot robot, String id) {
        return robot.lookup(id).queryAs(Label.class).getText();
    }

    @SuppressWarnings("unchecked")
    private static <T> TableView<T> table(FxRobot robot, String id) {
        return (TableView<T>) robot.lookup(id).queryAs(TableView.class);
    }

    private void logIn(FxRobot robot, String username, String password) throws Exception {
        robot.clickOn("#username").write(username);
        robot.clickOn("#password").write(password);
        robot.clickOn("#loginButton");
        waitUntil(() -> gateway.session().isPresent() && !(window.current() instanceof LoginView));
    }

    private void screenshot(FxRobot robot, String name) throws IOException {
        Files.createDirectories(SCREENSHOTS);
        WritableImage[] snapshot = new WritableImage[1];
        robot.interact(() -> snapshot[0] = stage.getScene().snapshot(null)); // must run on the FX thread
        ImageIO.write(SwingFXUtils.fromFXImage(snapshot[0], null), "png", SCREENSHOTS.resolve(name + ".png").toFile());
    }

    @Test
    void admin_totalsSearchAndHistory_matchTheApi(FxRobot robot) throws Exception {
        logIn(robot, "admin", "Admin@123");
        AdminTotals expected = gateway.adminTotals();
        waitUntil(() -> text(robot, "#adminTotals").startsWith("Active patients:")
                && !table(robot, "#patientTable").getItems().isEmpty());
        assertThat(text(robot, "#adminTotals")).isEqualTo("Active patients: " + expected.activePatients()
                + "     Total cost: " + Formats.money(expected.totalCost()));
        screenshot(robot, "desktop-admin-search");

        robot.clickOn("#searchField").write("100000");
        robot.clickOn("#searchButton");
        waitUntil(() -> table(robot, "#patientTable").getItems().size() == 1);
        robot.clickOn("Paul Demo-Patient");
        robot.clickOn("#historyButton");
        waitUntil(() -> text(robot, "#totalCost").startsWith("Total cost:"));

        assertThat(text(robot, "#patientHeader")).startsWith("Patient 100000: ");
        assertThat(text(robot, "#totalCost")).isEqualTo("Total cost: £320.00");
        screenshot(robot, "desktop-admin-history");
    }

    @Test
    void patient_seesOnlyTheirOwnHistory_withoutTheDraftReport(FxRobot robot) throws Exception {
        logIn(robot, "paul.patient", "Patient@123");
        waitUntil(() -> text(robot, "#totalCost").startsWith("Total cost:"));

        assertThat(window.current()).isInstanceOf(HistoryView.class);
        assertThat(text(robot, "#totalCost")).isEqualTo("Total cost: £320.00");
        TableView<HistoryEntry> history = table(robot, "#historyTable");
        assertThat(history.getItems()).hasSize(6)
                .noneSatisfy(entry -> assertThat(entry.description()).contains("DRAFT"));
        screenshot(robot, "desktop-patient-history");
    }
}
