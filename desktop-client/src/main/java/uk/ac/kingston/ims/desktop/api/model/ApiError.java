/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : ApiError.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The fields of the standard ApiError body that the client
 *               shows.
 *  Design ref : TRD 11 (error model)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

/**
 * Error body returned by the gateway and every service.
 *
 * @param status        HTTP status
 * @param message       readable message
 * @param correlationId ID to find the request in the logs
 */
public record ApiError(int status, String message, String correlationId) {
}
