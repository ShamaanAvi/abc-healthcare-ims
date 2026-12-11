/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : HeadlessFx.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Skips the JavaFX UI tests, with a clear reason, on a Linux
 *               machine without the libraries JavaFX needs to draw text
 *               (Pango, as in a slim JDK container). Desktops and
 *               scripts/desktop-client-test.sh have them, so the tests run.
 *  Design ref : TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import org.junit.jupiter.api.Assumptions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Environment check for the headless UI tests. */
final class HeadlessFx {

    private static final String PANGO = "libpangoft2-1.0.so.0";
    private static final List<String> LIBRARY_DIRECTORIES = List.of(
            "/usr/lib/x86_64-linux-gnu", "/usr/lib/aarch64-linux-gnu", "/usr/lib64", "/usr/lib", "/lib64", "/lib");

    private HeadlessFx() {
        // static check only
    }

    /** Skips the calling test class when JavaFX cannot draw text on this machine. */
    static void assumeTextRenderingAvailable() {
        boolean linux = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
        boolean pangoPresent = LIBRARY_DIRECTORIES.stream().anyMatch(dir -> Files.exists(Path.of(dir, PANGO)));
        Assumptions.assumeTrue(!linux || pangoPresent,
                "JavaFX needs Pango, FreeType and Fontconfig to draw text; none found, so the UI tests are "
                        + "skipped. Run scripts/desktop-client-test.sh to run them in a container that has them.");
    }
}
