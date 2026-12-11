/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : LoginView.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Login screen: username and password, sent to the gateway's
 *               login endpoint. A refused login stays on this screen with
 *               the server's message; success opens the role's first screen.
 *  Design ref : CWK1 Table 12 (IAuthAPI), TRD 13a
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** The first screen. */
public class LoginView extends View {

    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final Button loginButton = new Button("Log in");

    /**
     * @param window the main window
     */
    public LoginView(MainWindow window) {
        super(window);
    }

    @Override
    public String title() {
        return "Log in";
    }

    @Override
    protected Parent build() {
        username.setId("username");
        username.setPromptText("username");
        password.setId("password");
        password.setPromptText("password");
        loginButton.setId("loginButton");
        loginButton.setDefaultButton(true); // Enter logs in
        loginButton.setOnAction(event -> submit());

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.addRow(0, new Label("Username"), username);
        form.addRow(1, new Label("Password"), password);
        form.add(loginButton, 1, 2);

        Label heading = new Label("Sign in to the Image Management System");
        heading.getStyleClass().add("heading");
        VBox box = new VBox(16, heading, form, message);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(48));
        box.setMaxWidth(420);
        VBox page = new VBox(box);
        page.setAlignment(Pos.CENTER);
        return page;
    }

    private void submit() {
        String user = username.getText() == null ? "" : username.getText().trim();
        String pass = password.getText() == null ? "" : password.getText();
        if (user.isEmpty() || pass.isEmpty()) {
            showMessage("Enter your username and password.", true);
            return;
        }
        loginButton.setDisable(true);
        showMessage("Logging in...", false);
        // Not window.call(): here a 401 means wrong credentials, not an ended session.
        window.calls().run(() -> window.gateway().login(user, pass),
                session -> window.showHome(),
                failure -> {
                    loginButton.setDisable(false);
                    password.clear();
                    showMessage(failure.status() == 401
                            ? "Login failed: " + failure.getMessage()
                            : MainWindow.describe(failure), true);
                });
    }
}
