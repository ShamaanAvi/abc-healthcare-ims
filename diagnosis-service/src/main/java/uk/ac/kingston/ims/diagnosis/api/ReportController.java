/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the diagnosis service (/api/reports):
 *               draft, revise, confirm, list, read and the pending queue,
 *               with role checks. All rules live in DiagnosisService.
 *  Design ref : CWK1 Fig. 2 (IDiagnosisAPI), Fig. 5, Table 12, TRD 7.8
 *  Traces to  : FR4, FR8, FR9, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.domain.ReportStatus;
import uk.ac.kingston.ims.diagnosis.service.DiagnosisService;

import java.net.URI;
import java.util.List;

/** {@code /api/reports}. Controllers never touch the repository. */
@RestController
@RequestMapping(ReportMapper.BASE_PATH)
public class ReportController {

    private final DiagnosisService diagnosisService;

    /**
     * @param diagnosisService diagnosis business logic
     */
    public ReportController(DiagnosisService diagnosisService) {
        this.diagnosisService = diagnosisService;
    }

    /**
     * Drafts the report for an image (CWK1 Fig. 5, step 1).
     *
     * @param request image ID, findings, diagnosis
     * @return 201 with a Location header and the DRAFT report
     */
    @PostMapping
    @PreAuthorize("hasRole('RADIOLOGIST')")
    @Operation(summary = "Draft a diagnostic report (RADIOLOGIST)")
    public ResponseEntity<ReportResponse> draft(@Valid @RequestBody ReportRequest request) {
        DiagnosticReport report = diagnosisService.draftReport(request.imageId(), request.findings(),
                request.diagnosis());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(report.getId()).toUri();
        return ResponseEntity.created(location).body(ReportMapper.toResponse(report));
    }

    /**
     * Revises a draft; only its author may, and only while it is a draft.
     *
     * @param id      report ID
     * @param request new findings and diagnosis
     * @return the updated report
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RADIOLOGIST')")
    @Operation(summary = "Revise a draft report (RADIOLOGIST, author only)")
    public ReportResponse revise(@PathVariable long id, @Valid @RequestBody ReportRevisionRequest request) {
        return ReportMapper.toResponse(diagnosisService.reviseReport(id, request.findings(), request.diagnosis()));
    }

    /**
     * Confirms a draft (CWK1 Fig. 5, step 2). 409 if already confirmed.
     *
     * @param id report ID
     * @return the confirmed report
     */
    @PutMapping("/{id}/confirm")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Confirm a report (DOCTOR); 409 if already confirmed")
    public ReportResponse confirm(@PathVariable long id) {
        return ReportMapper.toResponse(diagnosisService.confirmReport(id)); // Traces: FR9
    }

    /**
     * Lists reports, newest first. A PATIENT caller sees only their own
     * confirmed reports.
     *
     * @param patientId patient filter, optional
     * @param status    DRAFT or CONFIRMED, optional
     * @return the reports
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "List reports (staff; patient: own confirmed only)")
    public List<ReportResponse> list(@RequestParam(required = false) Long patientId,
                                     @RequestParam(required = false) ReportStatus status) {
        return diagnosisService.listReports(patientId, status).stream().map(ReportMapper::toResponse).toList();
    }

    /**
     * @return DRAFT reports waiting for confirmation, oldest first
     */
    @GetMapping("/pending")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Reports waiting for confirmation, oldest first (DOCTOR)")
    public List<ReportResponse> pending() {
        return diagnosisService.pendingReports().stream().map(ReportMapper::toResponse).toList();
    }

    /**
     * @param id report ID
     * @return the report
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "Get one report (staff; patient: own confirmed only)")
    public ReportResponse get(@PathVariable long id) {
        return ReportMapper.toResponse(diagnosisService.getReport(id));
    }
}
