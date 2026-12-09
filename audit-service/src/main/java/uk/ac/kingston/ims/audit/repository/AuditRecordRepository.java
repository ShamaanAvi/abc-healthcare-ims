/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditRecordRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Append-only repository: extends Spring Data's bare
 *               Repository, so it has only save and finders; no update or
 *               delete method exists to be called.
 *  Design ref : TRD 7.10
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import uk.ac.kingston.ims.audit.domain.AuditRecord;
import uk.ac.kingston.ims.common.events.AuditAction;

import java.time.Instant;
import java.util.UUID;

/** Repository pattern, deliberately without {@code JpaRepository}'s delete methods. */
public interface AuditRecordRepository extends Repository<AuditRecord, Long> {

    /**
     * @param record a new record
     * @return the stored record
     */
    AuditRecord save(AuditRecord record);

    /**
     * @param eventId source event ID
     * @return {@code true} if the event was already stored
     */
    boolean existsByEventId(UUID eventId);

    /**
     * @return number of stored records
     */
    long count();

    /**
     * Filters that are null are ignored.
     *
     * @param patientId     patient filter
     * @param action        action filter
     * @param fromInclusive earliest occurredAt
     * @param toExclusive   occurredAt must be before this
     * @param pageable      page and sort
     * @return one page of matching records
     */
    @Query("""
            select r from AuditRecord r
            where (:patientId is null or r.patientId = :patientId)
              and (:action is null or r.action = :action)
              and (cast(:fromInclusive as Instant) is null or r.occurredAt >= :fromInclusive)
              and (cast(:toExclusive as Instant) is null or r.occurredAt < :toExclusive)
            """)
    Page<AuditRecord> search(@Param("patientId") Long patientId, @Param("action") AuditAction action,
                             @Param("fromInclusive") Instant fromInclusive, @Param("toExclusive") Instant toExclusive,
                             Pageable pageable);
}
