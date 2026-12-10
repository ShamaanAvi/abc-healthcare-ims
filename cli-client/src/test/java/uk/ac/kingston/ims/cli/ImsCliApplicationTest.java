/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ImsCliApplicationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Tests for the --api option, the IMS_API_URL fallback and
 *               rejected addresses.
 *  Design ref : TRD 13, TRD 15 (testing)
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ImsCliApplicationTest {

    @Test
    void usesTheDefaultWhenNothingIsGiven() {
        assertThat(ImsCliApplication.apiAddress(new String[0], null)).isEqualTo(ImsCliApplication.DEFAULT_API);
    }

    @Test
    void theEnvironmentVariableReplacesTheDefaultAndTheOptionWins() {
        assertThat(ImsCliApplication.apiAddress(new String[0], "http://gateway:8080")).isEqualTo("http://gateway:8080");
        assertThat(ImsCliApplication.apiAddress(new String[] {"--api", "http://a:1"}, "http://gateway:8080"))
                .isEqualTo("http://a:1");
        assertThat(ImsCliApplication.apiAddress(new String[] {"--api=https://b"}, null)).isEqualTo("https://b");
    }

    @Test
    void helpReturnsNull() {
        assertThat(ImsCliApplication.apiAddress(new String[] {"--help"}, null)).isNull();
    }

    @Test
    void rejectsUnknownOptionsAndNonHttpAddresses() {
        assertThatThrownBy(() -> ImsCliApplication.apiAddress(new String[] {"--verbose"}, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("--verbose");
        assertThatThrownBy(() -> ImsCliApplication.apiAddress(new String[] {"--api"}, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImsCliApplication.apiAddress(new String[] {"--api", "ftp://x"}, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("http://");
        assertThatThrownBy(() -> ImsCliApplication.apiAddress(new String[] {"--api", "localhost:8080"}, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
