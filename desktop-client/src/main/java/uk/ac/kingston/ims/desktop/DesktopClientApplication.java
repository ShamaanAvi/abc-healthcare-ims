/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : DesktopClientApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : JavaFX application: opens the main window on the login
 *               screen, talking to the gateway address chosen by
 *               DesktopLauncher.
 *  Design ref : CWK1 Fig. 2 (clients of the same API), TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop;

import javafx.application.Application;
import javafx.stage.Stage;
import uk.ac.kingston.ims.desktop.api.HttpImsGateway;
import uk.ac.kingston.ims.desktop.ui.BackgroundCallRunner;
import uk.ac.kingston.ims.desktop.ui.MainWindow;

import java.net.URI;
import java.time.ZoneId;

/** The JavaFX entry point (started through {@link DesktopLauncher}). */
public class DesktopClientApplication extends Application {

    private static volatile URI gatewayAddress = URI.create(DesktopLauncher.DEFAULT_API);

    /**
     * Sets the gateway address before {@link Application#launch} (JavaFX creates this class itself).
     *
     * @param address gateway base address
     */
    static void useGateway(URI address) {
        gatewayAddress = address;
    }

    /**
     * Opens the window on the login screen.
     *
     * @param stage the primary stage from JavaFX
     */
    @Override
    public void start(Stage stage) {
        MainWindow window = new MainWindow(stage, new HttpImsGateway(gatewayAddress),
                new BackgroundCallRunner(), ZoneId.systemDefault());
        window.showLogin(null);
        stage.show();
    }
}
