/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : MainWindow.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The desktop client's single window: a top bar (who is
 *               logged in, log out) above the current screen. Chooses the
 *               first screen by role, runs API calls in the background and
 *               applies one error policy: a 401 ends the session and goes
 *               back to login; other failures are shown on the screen.
 *  Design ref : TRD 13a, ADR-P6 (revoked sessions)
 *  Traces to  : FR4, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import uk.ac.kingston.ims.desktop.api.GatewayException;
import uk.ac.kingston.ims.desktop.api.ImsGateway;
import uk.ac.kingston.ims.desktop.api.model.Session;

import java.net.URL;
import java.time.ZoneId;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Navigation and error handling for the desktop client. */
public class MainWindow {

    /** Application name shown in every title. */
    public static final String APP_TITLE = "ABC Healthcare IMS";
    /** Login-screen message after the server rejected the token (expired, revoked or account disabled). */
    public static final String SESSION_ENDED = "Your session has ended (%s). Please log in again.";

    private static final double WIDTH = 960;
    private static final double HEIGHT = 640;

    private final Stage stage;
    private final ImsGateway gateway;
    private final CallRunner calls;
    private final ZoneId zone;
    private final BorderPane frame = new BorderPane();
    private final Label signedInAs = new Label();
    private final Button logoutButton = new Button("Log out");
    private View current;

    /**
     * @param stage   the primary stage
     * @param gateway API access
     * @param calls   how API calls run in the background
     * @param zone    time zone used to show timestamps
     */
    public MainWindow(Stage stage, ImsGateway gateway, CallRunner calls, ZoneId zone) {
        this.stage = stage;
        this.gateway = gateway;
        this.calls = calls;
        this.zone = zone;
        signedInAs.setId("signedInAs");
        logoutButton.setId("logoutButton");
        logoutButton.setOnAction(event -> logout());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topBar = new HBox(12, new Label(APP_TITLE), spacer, signedInAs, logoutButton);
        topBar.getStyleClass().add("top-bar");
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(8, 12, 8, 12));
        frame.setTop(topBar);
        Scene scene = new Scene(frame, WIDTH, HEIGHT);
        URL css = MainWindow.class.getResource("desktop.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        stage.setScene(scene);
    }

    /**
     * Shows the login screen.
     *
     * @param notice message to show on it, or {@code null}
     */
    public void showLogin(String notice) {
        LoginView login = new LoginView(this);
        show(login);
        if (notice != null) {
            login.showMessage(notice, true);
        }
    }

    /**
     * Shows the first screen for the signed-in role: a patient goes straight to their own
     * history, staff and admin to patient search.
     */
    public void showHome() {
        Session session = gateway.session().orElse(null);
        if (session == null) {
            showLogin(null);
            return;
        }
        UserRole role = UserRole.from(session.role());
        switch (role) { // Traces: FR4 (each role starts where it may work)
            case PATIENT -> show(new HistoryView(this, session.personId(), false));
            case ADMIN, DOCTOR, RADIOLOGIST -> show(new PatientSearchView(this, role));
        }
    }

    /**
     * Opens a patient's history from patient search.
     *
     * @param patientId patient to show
     */
    public void showHistory(long patientId) {
        show(new HistoryView(this, patientId, true));
    }

    /** Forgets the session and returns to login. */
    public void logout() {
        gateway.logout();
        showLogin(null);
    }

    /**
     * Runs an API call in the background. A 401 ends the session and returns to login;
     * any other failure goes to {@code onError} as a readable sentence.
     *
     * @param work      the blocking call
     * @param onSuccess receives the result on the FX thread
     * @param onError   receives the error text on the FX thread
     * @param <T>       result type
     */
    public <T> void call(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        calls.run(work, onSuccess, failure -> {
            if (failure.status() == GatewayException.UNAUTHORIZED) { // Traces: FR4 (revoked or expired token)
                gateway.logout();
                showLogin(String.format(SESSION_ENDED, failure.getMessage()));
            } else {
                onError.accept(describe(failure));
            }
        });
    }

    /**
     * Turns a failure into the sentence shown to the user.
     *
     * @param failure the failed call
     * @return text naming the cause, by HTTP status
     */
    public static String describe(GatewayException failure) {
        String detail = failure.getMessage();
        return switch (failure.status()) {
            case GatewayException.NO_RESPONSE -> detail + ". Is the system running (docker compose up)?";
            case 403 -> "Access denied: " + detail;
            case 404 -> "Not found: " + detail;
            case 503 -> "Service unavailable: " + detail + ". Try again shortly.";
            default -> failure.status() > 0
                    ? "Error " + failure.status() + ": " + detail
                    : detail;
        };
    }

    /**
     * @return API access for the screens
     */
    public ImsGateway gateway() {
        return gateway;
    }

    /**
     * @return how API calls run (the login screen handles its own 401)
     */
    public CallRunner calls() {
        return calls;
    }

    /**
     * @return time zone for timestamps
     */
    public ZoneId zone() {
        return zone;
    }

    /**
     * @return the screen on show
     */
    public View current() {
        return current;
    }

    private void show(View view) {
        current = view;
        Session session = gateway.session().orElse(null);
        boolean signedIn = session != null;
        signedInAs.setText(signedIn ? "Logged in as " + session.username() + " (" + session.role() + ")" : "Not logged in");
        logoutButton.setVisible(signedIn);
        frame.setCenter(view.root());
        stage.setTitle(APP_TITLE + " - " + view.title());
        view.onShown();
    }
}
