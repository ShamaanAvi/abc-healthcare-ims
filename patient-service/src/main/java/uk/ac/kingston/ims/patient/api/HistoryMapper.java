/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : HistoryMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Maps the composed PatientHistory to its response DTOs.
 *  Design ref : CWK1 Fig. 6, TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.service.HistoryEntry;
import uk.ac.kingston.ims.patient.service.PatientHistory;

/** Read model to DTO mapping. */
public final class HistoryMapper {

    private HistoryMapper() {
        // static helper only
    }

    /**
     * @param history the composed history
     * @return its JSON view
     */
    public static PatientHistoryResponse toResponse(PatientHistory history) {
        Patient patient = history.patient();
        PatientSummaryResponse summary = new PatientSummaryResponse(patient.getId(), patient.getFullName(),
                patient.getDateOfBirth(), patient.getStatus().name());
        return new PatientHistoryResponse(summary, history.entries().stream().map(HistoryMapper::toResponse).toList(),
                history.totalCost(), history.partial(), history.warnings());
    }

    /**
     * @param entry one entry
     * @return its JSON view
     */
    public static HistoryEntryResponse toResponse(HistoryEntry entry) {
        return new HistoryEntryResponse(entry.timestamp(), entry.type(), entry.description(), entry.imageId(),
                entry.taskId(), entry.reportId(), entry.amount());
    }
}
