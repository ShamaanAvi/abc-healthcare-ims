/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : GatewayException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : A failed API call: the HTTP status (0 when nothing
 *               answered), the server's message and the correlation ID.
 *  Design ref : TRD 11 (error model), TRD 13a
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api;

/** A call to the gateway that did not succeed. */
public class GatewayException extends RuntimeException {

    /** Status used when the gateway could not be reached at all. */
    public static final int NO_RESPONSE = 0;
    /** Status of a rejected, expired or revoked token. */
    public static final int UNAUTHORIZED = 401;

    private final int status;
    private final String correlationId;

    /**
     * @param status        HTTP status, or {@link #NO_RESPONSE}
     * @param message       message to show the user
     * @param correlationId request ID for the logs, may be {@code null}
     */
    public GatewayException(int status, String message, String correlationId) {
        super(message);
        this.status = status;
        this.correlationId = correlationId;
    }

    /**
     * @return HTTP status, or {@link #NO_RESPONSE}
     */
    public int status() {
        return status;
    }

    /**
     * @return request ID for the logs, may be {@code null}
     */
    public String correlationId() {
        return correlationId;
    }
}
