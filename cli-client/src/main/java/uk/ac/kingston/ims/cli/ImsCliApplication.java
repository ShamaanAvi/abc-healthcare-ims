/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ImsCliApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Entry point of the console client. Reads --api (or the
 *               IMS_API_URL environment variable, default
 *               http://localhost:8080), builds the ApiClient and runs the
 *               ConsoleMenu.
 *  Design ref : TRD 13 (java -jar cli-client.jar --api http://localhost:8080)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.net.URI;
import java.nio.charset.Charset;
import java.util.Scanner;

/**
 * Starts the CLI.
 */
public final class ImsCliApplication {

    /** Gateway address used when none is given. */
    public static final String DEFAULT_API = "http://localhost:8080";
    /** Environment variable that can hold the gateway address. */
    public static final String API_ENV = "IMS_API_URL";

    private static final String API_OPTION = "--api";
    private static final String USAGE = """
            Usage: java -jar cli-client.jar [--api <gateway-url>]
              --api   API gateway address (default: $IMS_API_URL or %s)
              --help  show this text""".formatted(DEFAULT_API);

    private ImsCliApplication() {
    }

    /**
     * Runs the CLI.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        String api;
        try {
            api = apiAddress(args, System.getenv(API_ENV));
        } catch (IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }
        if (api == null) {
            System.out.println(USAGE);
            return;
        }
        Scanner in = new Scanner(System.in, consoleCharset());
        new ConsoleMenu(new ApiClient(URI.create(api)), in, System.out, PasswordReader.system()).run();
    }

    /**
     * Works out the gateway address from the arguments and environment.
     *
     * @param args        command-line arguments
     * @param environment value of {@value #API_ENV}, may be {@code null}
     * @return the address, or {@code null} if help was asked for
     * @throws IllegalArgumentException for an unknown option or an address that is not http(s)
     */
    static String apiAddress(String[] args, String environment) {
        String api = environment == null || environment.isBlank() ? DEFAULT_API : environment.strip();
        for (int index = 0; index < args.length; index++) {
            String arg = args[index];
            if (arg.equals("--help") || arg.equals("-h")) {
                return null;
            } else if (arg.equals(API_OPTION) && index + 1 < args.length) {
                api = args[++index];
            } else if (arg.startsWith(API_OPTION + "=")) {
                api = arg.substring(API_OPTION.length() + 1);
            } else {
                throw new IllegalArgumentException("Unknown or incomplete option: " + arg);
            }
        }
        URI uri;
        try {
            uri = URI.create(api);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Not a valid address: " + api, ex);
        }
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
            throw new IllegalArgumentException("The API address must start with http:// or https://, got: " + api);
        }
        return api;
    }

    private static Charset consoleCharset() {
        return System.console() != null ? System.console().charset() : Charset.defaultCharset();
    }
}
