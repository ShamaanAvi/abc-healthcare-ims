/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Storage port for the transactional outbox. Each service
 *               keeps its outbox table in its own database (golden rule 5),
 *               so a row commits or rolls back with the business change.
 *  Design ref : ADR-P4 (transactional outbox), Repository pattern
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reads and writes the outbox table of the current service.
 */
public interface OutboxRepository {

    /** Creates the outbox table and index if they do not exist yet. */
    void createTableIfMissing();

    /**
     * Stores a new event. Joins the caller's transaction.
     *
     * @param message the event to store
     * @param now     creation time (also the first time it is due)
     */
    void insert(OutboxMessage message, Instant now);

    /**
     * Locks and returns unsent events that are due, oldest first. Rows locked by
     * another relay are skipped, so two instances never send the same row at once.
     * Must run inside a transaction; the locks last until it ends.
     *
     * @param now   current time
     * @param limit maximum rows to return
     * @return the due events
     */
    List<OutboxMessage> lockDue(Instant now, int limit);

    /**
     * @param eventId the event the broker confirmed
     * @param now     confirmation time
     */
    void markPublished(UUID eventId, Instant now);

    /**
     * Records a failed attempt and when to try again.
     *
     * @param eventId       the event
     * @param attempts      failed attempts including this one
     * @param nextAttemptAt earliest next attempt
     * @param error         short reason (no event content)
     */
    void markFailed(UUID eventId, int attempts, Instant nextAttemptAt, String error);

    /**
     * @param now current time
     * @return how many events are unsent and how old the oldest is
     */
    OutboxBacklog backlog(Instant now);

    /**
     * Retention: deletes sent events older than the cutoff. Unsent events are never deleted.
     *
     * @param cutoff events published before this are removed
     * @return rows deleted
     */
    int deletePublishedBefore(Instant cutoff);

    /**
     * Unsent events and the age of the oldest one.
     *
     * @param pending   unsent events
     * @param oldestAge age of the oldest unsent event, {@link Duration#ZERO} when none
     * @param maxAttempts highest failed-attempt count among unsent events
     */
    record OutboxBacklog(long pending, Duration oldestAge, int maxAttempts) {
    }
}
