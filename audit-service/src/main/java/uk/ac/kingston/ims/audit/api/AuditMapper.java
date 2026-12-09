/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Maps AuditRecord entities to AuditRecordResponse DTOs.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.api;

import org.springframework.data.domain.Page;
import uk.ac.kingston.ims.audit.domain.AuditRecord;
import uk.ac.kingston.ims.common.web.PageResponse;

/** Static mapping helpers; no state. */
public final class AuditMapper {

    /** Base path of the audit API. */
    public static final String BASE_PATH = "/api/audit";

    private AuditMapper() {
    }

    /**
     * @param record the entity
     * @return the DTO
     */
    public static AuditRecordResponse toResponse(AuditRecord record) {
        return new AuditRecordResponse(record.getId(), record.getEventId(), record.getOccurredAt(),
                record.getReceivedAt(), record.getActorId(), record.getActorRole(), record.getAction().name(),
                record.getResourceType(), record.getResourceId(), record.getPatientId(),
                record.getSourceService(), record.getOutcome());
    }

    /**
     * @param page one page of entities
     * @return the paged DTO
     */
    public static PageResponse<AuditRecordResponse> toPageResponse(Page<AuditRecord> page) {
        return PageResponse.of(page.getContent().stream().map(AuditMapper::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
