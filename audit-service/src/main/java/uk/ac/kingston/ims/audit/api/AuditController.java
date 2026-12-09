/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Admin-only search over the audit log, newest first, with
 *               optional patient, action and date filters.
 *  Design ref : CWK1 Table 12 (Admin: audit), TRD 7.10
 *  Traces to  : FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.audit.service.AuditFilter;
import uk.ac.kingston.ims.audit.service.AuditService;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.web.PageResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** REST adapter for the audit log; delegates to {@link AuditService}. */
@RestController
@Validated
@RequestMapping(AuditMapper.BASE_PATH)
public class AuditController {

    static final int DEFAULT_PAGE_SIZE = 50;
    static final int MAX_PAGE_SIZE = 200;
    private static final String OCCURRED_AT = "occurredAt";

    private final AuditService auditService;

    /**
     * @param auditService audit operations
     */
    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * Searches the audit log, newest first.
     *
     * @param patientId patient filter, optional
     * @param action    action filter (e.g. DENIED), optional
     * @param from      first day (UTC, inclusive), optional
     * @param to        last day (UTC, inclusive), optional
     * @param page      zero-based page
     * @param size      page size, 1 to 200
     * @return one page of records
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')") // Traces: FR15 (admin only)
    @Operation(summary = "Search the audit log (ADMIN)")
    public PageResponse<AuditRecordResponse> search(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ValidationException("to must not be before from");
        }
        AuditFilter filter = new AuditFilter(patientId, action, startOfDay(from),
                to == null ? null : startOfDay(to.plusDays(1)));
        PageRequest pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, OCCURRED_AT).and(Sort.by(Sort.Direction.DESC, "id")));
        return AuditMapper.toPageResponse(auditService.search(filter, pageable));
    }

    private static Instant startOfDay(LocalDate day) {
        return day == null ? null : day.atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
