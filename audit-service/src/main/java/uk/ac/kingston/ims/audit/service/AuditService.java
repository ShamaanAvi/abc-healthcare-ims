/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business operations of the audit service: store each audit
 *               event once and search the log.
 *  Design ref : CWK1 Fig. 2 (audit), TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import uk.ac.kingston.ims.audit.domain.AuditRecord;
import uk.ac.kingston.ims.common.events.AuditEvent;

/** Program to this interface; {@link AuditServiceImpl} implements it. */
public interface AuditService {

    /**
     * Stores an event unless it was stored before.
     *
     * @param event the audit event
     * @return {@code true} if a new record was stored
     * @throws IllegalArgumentException the event is malformed (unknown action, missing field)
     */
    boolean record(AuditEvent event);

    /**
     * @param filter   search criteria
     * @param pageable page; sorted newest first
     * @return one page of records
     */
    Page<AuditRecord> search(AuditFilter filter, Pageable pageable);
}
