/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationList.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : What a token verifier needs to know about disabled logins:
 *               is this user revoked, and is this instance's view current
 *               enough to answer at all. Implemented in memory and kept up to
 *               date from auth-service events.
 *  Design ref : ADR-P6, TRD Section 5 and 6
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

/**
 * Read side of the account revocation list used by {@link AccessTokenVerifier}.
 */
public interface RevocationList {

    /**
     * Tells whether tokens of this user must be refused.
     *
     * @param userId auth-service user ID (JWT {@code sub})
     * @return {@code true} if the account is disabled
     */
    boolean isRevoked(long userId);

    /**
     * Tells whether this instance's view is recent enough to be trusted.
     * When it is not, verifiers refuse every token (fail closed, ADR-P6).
     *
     * @return {@code true} if a snapshot arrived within the allowed staleness
     */
    boolean isCurrent();

    /**
     * A list that never revokes and is always current. Only for test profiles
     * with {@code ims.revocation.enabled=false}; logged as a warning at start.
     *
     * @return the no-op list
     */
    static RevocationList disabled() {
        return DisabledRevocationList.INSTANCE;
    }

    /** No-op implementation behind {@link #disabled()}. */
    enum DisabledRevocationList implements RevocationList {
        INSTANCE;

        @Override
        public boolean isRevoked(long userId) {
            return false;
        }

        @Override
        public boolean isCurrent() {
            return true;
        }
    }
}
