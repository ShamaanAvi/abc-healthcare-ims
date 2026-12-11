/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : View.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Base class of the desktop client's screens (login, patient
 *               search, history). MainWindow shows any View the same way;
 *               each subclass builds its own controls and loads its data.
 *  Design ref : TRD 13a (screens), CLAUDE.md OO features (abstract class,
 *               polymorphism)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.scene.Parent;
import javafx.scene.control.Label;

/**
 * A screen of the desktop client. Built once, when first shown.
 */
public abstract class View {

    /** Style class of the one-line message area every screen has. */
    public static final String MESSAGE_STYLE = "message";

    protected final MainWindow window;
    protected final Label message = new Label();
    private Parent root;

    /**
     * @param window the window that shows this screen and runs its API calls
     */
    protected View(MainWindow window) {
        this.window = window;
        message.setId("message");
        message.getStyleClass().add(MESSAGE_STYLE);
        message.setWrapText(true);
    }

    /**
     * @return the window title for this screen
     */
    public abstract String title();

    /**
     * Builds the screen's controls. Called once.
     *
     * @return the root node
     */
    protected abstract Parent build();

    /** Loads the screen's data. Called each time the screen is shown; does nothing by default. */
    public void onShown() {
        // screens without data to load keep the default
    }

    /**
     * @return the root node, built on first use
     */
    public final Parent root() {
        if (root == null) {
            root = build();
        }
        return root;
    }

    /**
     * Shows a message in the screen's message area.
     *
     * @param text  the message, or {@code null} to clear it
     * @param error {@code true} to show it as an error
     */
    public void showMessage(String text, boolean error) {
        message.setText(text == null ? "" : text);
        message.getStyleClass().remove("error");
        if (error) {
            message.getStyleClass().add("error");
        }
    }
}
