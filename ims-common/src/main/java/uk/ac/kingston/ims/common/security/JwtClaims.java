/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JwtClaims.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Names of the custom JWT claims, shared by the issuer
 *               (auth-service TokenIssuer) and the verifier (JwtService) so
 *               they cannot disagree.
 *  Design ref : TRD Section 6 (sub, username, role, personId, iat, exp)
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

/** Custom claim names. {@code sub} holds the numeric user ID. */
public final class JwtClaims {

    /** Login name of the user. */
    public static final String USERNAME = "username";
    /** One of {@link Roles#ALL}. */
    public static final String ROLE = "role";
    /** Patient ID or staff ID the account belongs to; absent for admin. */
    public static final String PERSON_ID = "personId";

    private JwtClaims() {
        // constants only
    }
}
