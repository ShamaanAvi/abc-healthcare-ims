/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientHistoryService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : API composition of a patient's history from workflow,
 *               diagnosis and billing.
 *  Design ref : CWK1 Fig. 2 (IHistoryAPI), Fig. 6, TRD 7.4.1
 *  Traces to  : FR4, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

/** Program to this interface; {@link PatientHistoryServiceImpl} implements it. */
public interface PatientHistoryService {

    /**
     * Builds the history; a failed source gives a partial result, not an error.
     *
     * @param patientId   patient ID
     * @param oldestFirst {@code true} for ascending time order (default newest first)
     * @return the merged history
     * @throws uk.ac.kingston.ims.common.error.ForbiddenException another patient's history
     * @throws uk.ac.kingston.ims.common.error.NotFoundException  no active patient with that ID
     */
    PatientHistory getHistory(long patientId, boolean oldestFirst);
}
