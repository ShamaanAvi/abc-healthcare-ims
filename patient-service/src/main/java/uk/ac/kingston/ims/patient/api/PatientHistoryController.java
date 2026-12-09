/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientHistoryController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : GET /api/patients/{id}/history: the patient's date-ordered
 *               history composed from workflow, diagnosis and billing. All
 *               rules live in PatientHistoryService.
 *  Design ref : CWK1 Fig. 2 (IHistoryAPI), Fig. 6, Table 12, TRD 7.4.1
 *  Traces to  : FR4, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.patient.service.PatientHistoryService;

/** {@code /api/patients/{id}/history} (IHistoryAPI). */
@RestController
@RequestMapping("/api/patients")
public class PatientHistoryController {

    static final String ORDER_ASC = "asc";
    static final String ORDER_DESC = "desc";

    private final PatientHistoryService historyService;

    /**
     * @param historyService history composition logic
     */
    public PatientHistoryController(PatientHistoryService historyService) {
        this.historyService = historyService;
    }

    /**
     * @param id    patient ID
     * @param order {@code desc} (newest first, default) or {@code asc}
     * @return the merged history; {@code partial=true} if a source was unavailable
     */
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "Patient history from workflow, diagnosis and billing (staff; patient: own only)")
    public PatientHistoryResponse history(@PathVariable long id,
                                          @RequestParam(defaultValue = ORDER_DESC) String order) {
        boolean oldestFirst = switch (order.toLowerCase()) {
            case ORDER_ASC -> true;
            case ORDER_DESC -> false;
            default -> throw new ValidationException("order must be asc or desc");
        };
        return HistoryMapper.toResponse(historyService.getHistory(id, oldestFirst)); // Traces: FR12
    }
}
