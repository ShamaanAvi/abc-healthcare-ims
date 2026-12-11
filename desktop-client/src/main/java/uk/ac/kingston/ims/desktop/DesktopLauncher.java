/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : DesktopLauncher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Main class of desktop-client.jar. Chooses the gateway
 *               address (--api, else IMS_API_URL, else localhost:8080), then
 *               starts JavaFX. A plain main class (not the Application
 *               subclass) lets the shaded jar start JavaFX from the class
 *               path.
 *  Design ref : TRD 13a (same options as the CLI, TRD 13)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop;

import javafx.application.Application;

import java.net.URI;
import java.util.Locale;

/** Starts the desktop client: {@code java -jar desktop-client.jar [--api URL]}. */
public final class DesktopLauncher {

    /** Gateway address when nothing else is given. */
    public static final String DEFAULT_API = "http://localhost:8080";
    /** Environment variable that replaces the default address. */
    public static final String API_ENVIRONMENT_VARIABLE = "IMS_API_URL";
    /** Command-line option that wins over the environment variable. */
    public static final String API_OPTION = "--api";

    private DesktopLauncher() {
        // entry point only
    }

    /**
     * @param args {@code --api URL} (optional) or {@code --help}
     */
    public static void main(String[] args) {
        URI address;
        try {
            address = gatewayAddress(args, System.getenv(API_ENVIRONMENT_VARIABLE));
        } catch (IllegalArgumentException badArguments) {
            System.err.println(badArguments.getMessage());
            System.err.println("Usage: java -jar desktop-client.jar [--api http://localhost:8080]");
            System.exit(2);
            return;
        }
        if (address == null) {
            System.out.println("Usage: java -jar desktop-client.jar [--api http://localhost:8080]");
            return;
        }
        DesktopClientApplication.useGateway(address);
        Application.launch(DesktopClientApplication.class);
    }

    /**
     * Works out the gateway address.
     *
     * @param args        command-line arguments
     * @param environment value of {@value #API_ENVIRONMENT_VARIABLE}, may be {@code null}
     * @return the address, or {@code null} when help was asked for
     * @throws IllegalArgumentException for an unknown option or a non-HTTP address
     */
    static URI gatewayAddress(String[] args, String environment) {
        String chosen = environment == null || environment.isBlank() ? DEFAULT_API : environment.trim();
        for (int index = 0; index < args.length; index++) {
            String argument = args[index];
            if ("--help".equals(argument) || "-h".equals(argument)) {
                return null;
            } else if (API_OPTION.equals(argument) && index + 1 < args.length) {
                chosen = args[++index];
            } else if (argument.startsWith(API_OPTION + "=")) {
                chosen = argument.substring(API_OPTION.length() + 1);
            } else {
                throw new IllegalArgumentException("Unknown option: " + argument);
            }
        }
        String lower = chosen.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw new IllegalArgumentException("The API address must start with http:// or https://: " + chosen);
        }
        return URI.create(chosen);
    }
}
