/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Stores audit events idempotently (unique eventId) and
 *               searches them. Logs IDs only.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.audit.domain.AuditRecord;
import uk.ac.kingston.ims.audit.repository.AuditRecordRepository;
import uk.ac.kingston.ims.common.events.AuditEvent;

import java.time.Clock;
import java.time.Instant;

/** Implementation of {@link AuditService}. */
@Service
public class AuditServiceImpl implements AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditServiceImpl.class);

    private final AuditRecordRepository auditRepository;
    private final Clock clock;

    /**
     * @param auditRepository append-only persistence
     */
    public AuditServiceImpl(AuditRecordRepository auditRepository) {
        this.auditRepository = auditRepository;
        this.clock = Clock.systemUTC();
    }

    @Override
    @Transactional
    public boolean record(AuditEvent event) {
        if (event.eventId() == null) {
            throw new IllegalArgumentException("Audit event without eventId");
        }
        if (auditRepository.existsByEventId(event.eventId())) {
            log.info("Duplicate audit event ignored eventId={}", event.eventId());
            return false;
        }
        AuditRecord record;
        try {
            record = AuditRecord.from(event, Instant.now(clock)); // Traces: FR15
        } catch (NullPointerException missingField) {
            throw new IllegalArgumentException("Audit event " + event.eventId() + " is incomplete", missingField);
        }
        record = auditRepository.save(record);
        log.info("Audit stored recordId={} action={} outcome={} source={} patientId={}", record.getId(),
                record.getAction(), record.getOutcome(), record.getSourceService(), record.getPatientId());
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditRecord> search(AuditFilter filter, Pageable pageable) {
        return auditRepository.search(filter.patientId(), filter.action(), filter.fromInclusive(),
                filter.toExclusive(), pageable);
    }
}
