/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ApiErrorResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : The standard ApiError JSON every service and the gateway return.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.util.Map;

/**
 * Error body, read so the CLI can show the server message and field errors.
 *
 * @param status        HTTP status
 * @param error         reason phrase
 * @param message       readable message
 * @param path          request path
 * @param correlationId correlation ID to search the service logs with
 * @param fieldErrors   validation errors by field, may be {@code null}
 */
public record ApiErrorResponse(int status, String error, String message, String path, String correlationId,
                               Map<String, String> fieldErrors) {
}
