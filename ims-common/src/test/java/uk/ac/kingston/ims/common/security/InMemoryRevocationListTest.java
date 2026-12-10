/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : InMemoryRevocationListTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Unit tests for the revocation list: single revocations,
 *               snapshot replacement, and the staleness rule that makes
 *               verifiers fail closed.
 *  Design ref : ADR-P6
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRevocationListTest {

    private static final Duration MAX_STALENESS = Duration.ofSeconds(90);
    private static final Instant START = Instant.parse("2026-12-11T10:00:00Z");

    /** Clock whose time the test can move. */
    private static final class MovableClock extends Clock {
        private Instant now = START;

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }

    private final MovableClock clock = new MovableClock();
    private final InMemoryRevocationList list = new InMemoryRevocationList(MAX_STALENESS, clock);

    @Test
    void newList_isNotCurrentAndRevokesNobody() {
        assertThat(list.isCurrent()).isFalse();
        assertThat(list.isRevoked(7L)).isFalse();
    }

    @Test
    void singleRevocation_takesEffectButDoesNotMakeTheViewCurrent() {
        list.revoke(7L);

        assertThat(list.isRevoked(7L)).isTrue();
        assertThat(list.isRevoked(8L)).isFalse();
        assertThat(list.isCurrent()).isFalse();
    }

    @Test
    void snapshot_replacesTheSetAndMakesTheViewCurrent() {
        list.revoke(7L);
        list.revoke(9L);

        list.replaceAll(Set.of(9L, 11L));

        assertThat(list.isCurrent()).isTrue();
        assertThat(list.isRevoked(7L)).isFalse(); // not in the authoritative snapshot
        assertThat(list.isRevoked(9L)).isTrue();
        assertThat(list.isRevoked(11L)).isTrue();
        assertThat(list.size()).isEqualTo(2);
    }

    @Test
    void view_staysCurrentUpToTheLimitAndThenFailsClosed() {
        list.replaceAll(Set.of());

        clock.advance(MAX_STALENESS);
        assertThat(list.isCurrent()).isTrue();

        clock.advance(Duration.ofSeconds(1));
        assertThat(list.isCurrent()).isFalse();

        list.replaceAll(Set.of());
        assertThat(list.isCurrent()).isTrue();
    }

    @Test
    void disabledList_isAlwaysCurrentAndNeverRevokes() {
        RevocationList disabled = RevocationList.disabled();

        assertThat(disabled.isCurrent()).isTrue();
        assertThat(disabled.isRevoked(7L)).isFalse();
    }
}
