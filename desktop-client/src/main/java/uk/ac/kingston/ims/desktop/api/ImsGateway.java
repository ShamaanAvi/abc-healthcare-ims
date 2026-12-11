/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : ImsGateway.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The calls the desktop client makes to the IMS API. The UI
 *               depends only on this interface, so tests swap in a fake and
 *               the real implementation talks HTTP to the API gateway.
 *  Design ref : CWK1 Fig. 2 (client to API gateway), TRD 13a
 *  Traces to  : FR4, FR11, FR12, FR13, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api;

import uk.ac.kingston.ims.desktop.api.model.AdminTotals;
import uk.ac.kingston.ims.desktop.api.model.PatientHistory;
import uk.ac.kingston.ims.desktop.api.model.PatientPage;
import uk.ac.kingston.ims.desktop.api.model.Session;

import java.util.Optional;

/**
 * The IMS API as the desktop client sees it. Every method may block on the
 * network, so the UI calls them off the JavaFX thread.
 */
public interface ImsGateway {

    /**
     * Logs in and keeps the session for later calls.
     *
     * @param username login name
     * @param password password
     * @return the new session
     * @throws GatewayException 401 for wrong credentials or a disabled account, or any other failure
     */
    Session login(String username, String password);

    /** Forgets the current session. */
    void logout();

    /**
     * Returns the current session if its token has not expired.
     *
     * @return the session, or empty when logged out
     */
    Optional<Session> session();

    /**
     * Searches patients by name or ID (ADMIN, DOCTOR, RADIOLOGIST).
     *
     * @param query text to match; blank lists every patient
     * @param page  zero-based page number
     * @param size  page size
     * @return the page of matches
     * @throws GatewayException 403 for a patient, or any other failure
     */
    PatientPage searchPatients(String query, int page, int size);

    /**
     * Reads one patient's history with charges and total. A patient may only read their own.
     *
     * @param patientId   patient ID
     * @param newestFirst {@code true} for newest first, {@code false} for oldest first
     * @return the history
     * @throws GatewayException 403 for another patient's history, 404 for an unknown patient
     */
    PatientHistory history(long patientId, boolean newestFirst);

    /**
     * Reads the admin figures: active patients and total cost (ADMIN only).
     *
     * @return the figures
     * @throws GatewayException 403 for any other role
     */
    AdminTotals adminTotals();
}
