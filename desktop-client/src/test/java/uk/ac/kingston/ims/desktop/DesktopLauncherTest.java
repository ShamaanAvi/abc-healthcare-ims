/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : DesktopLauncherTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests how the launcher picks the gateway address: default,
 *               IMS_API_URL, --api (wins), --help, and refusals.
 *  Design ref : TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DesktopLauncherTest {

    @Test
    void usesTheDefaultWhenNothingIsGiven() {
        assertThat(DesktopLauncher.gatewayAddress(new String[0], null)).isEqualTo(URI.create("http://localhost:8080"));
    }

    @Test
    void theEnvironmentVariableReplacesTheDefault_andTheOptionWins() {
        assertThat(DesktopLauncher.gatewayAddress(new String[0], "http://gateway:8080"))
                .isEqualTo(URI.create("http://gateway:8080"));
        assertThat(DesktopLauncher.gatewayAddress(new String[]{"--api", "https://ims.example"}, "http://gateway:8080"))
                .isEqualTo(URI.create("https://ims.example"));
        assertThat(DesktopLauncher.gatewayAddress(new String[]{"--api=http://other:8080"}, null))
                .isEqualTo(URI.create("http://other:8080"));
    }

    @Test
    void helpReturnsNull() {
        assertThat(DesktopLauncher.gatewayAddress(new String[]{"--help"}, null)).isNull();
    }

    @Test
    void rejectsUnknownOptionsAndNonHttpAddresses() {
        assertThatThrownBy(() -> DesktopLauncher.gatewayAddress(new String[]{"--verbose"}, null))
                .hasMessageContaining("Unknown option");
        assertThatThrownBy(() -> DesktopLauncher.gatewayAddress(new String[]{"--api", "ftp://x"}, null))
                .hasMessageContaining("http://");
    }
}
