/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : InMemoryRevocationList.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Thread-safe in-memory set of disabled user IDs. Single
 *               AccountDisabledEvents add to it; RevokedAccountsSnapshots
 *               replace it and mark the view as current. Not current before
 *               the first snapshot or when the last one is older than the
 *               allowed staleness (fail closed).
 *  Design ref : ADR-P6, TRD Section 5 and 6
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Revocation list held in memory by each gateway and service instance.
 */
public class InMemoryRevocationList implements RevocationList {

    private final Set<Long> revokedUserIds = ConcurrentHashMap.newKeySet();
    private final Duration maxStaleness;
    private final Clock clock;
    /** When the last snapshot arrived; {@code null} until the first one. */
    private volatile Instant lastSnapshotAt;

    /**
     * @param maxStaleness how old the last snapshot may be before the view is not current
     * @param clock        time source (a fixed clock in tests)
     */
    public InMemoryRevocationList(Duration maxStaleness, Clock clock) {
        this.maxStaleness = Objects.requireNonNull(maxStaleness, "maxStaleness");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** {@inheritDoc} */
    @Override
    public boolean isRevoked(long userId) {
        return revokedUserIds.contains(userId);
    }

    /** {@inheritDoc} */
    @Override
    public boolean isCurrent() {
        Instant snapshotAt = lastSnapshotAt;
        return snapshotAt != null && !clock.instant().isAfter(snapshotAt.plus(maxStaleness));
    }

    /**
     * Adds one disabled user (from an AccountDisabledEvent). Does not make the
     * view current: only a full snapshot proves nothing was missed.
     *
     * @param userId the disabled user's ID
     */
    public void revoke(long userId) {
        revokedUserIds.add(userId);
    }

    /**
     * Replaces the whole set with a snapshot and marks the view current.
     * Users are added before stale ones are removed, so no revoked user is
     * briefly missing while the set is swapped.
     *
     * @param disabledUserIds every disabled user ID according to auth-service
     */
    public void replaceAll(Set<Long> disabledUserIds) {
        revokedUserIds.addAll(disabledUserIds);
        revokedUserIds.retainAll(disabledUserIds);
        lastSnapshotAt = clock.instant();
    }

    /**
     * @return number of revoked users currently held (for logs and tests)
     */
    public int size() {
        return revokedUserIds.size();
    }
}
