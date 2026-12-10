/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JdbcOutboxRepositoryTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the outbox table on H2 (PostgreSQL mode): creating it
 *               twice is harmless, rows commit or roll back with the caller's
 *               transaction, only due unsent rows are locked oldest first,
 *               failures move the next attempt, the backlog is measured and
 *               retention never deletes unsent events.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JdbcOutboxRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private final OutboxTestDatabase database = new OutboxTestDatabase();
    private final JdbcOutboxRepository repository = database.repository;

    @Test
    void createTableIfMissing_canRunAgain() {
        repository.createTableIfMissing();
        assertThat(database.rowCount()).isZero();
    }

    @Test
    void insert_rolledBackWithTheCallersTransaction() {
        database.transactions.executeWithoutResult(status -> {
            repository.insert(OutboxTestDatabase.message("task.recorded"), NOW);
            status.setRollbackOnly(); // the business change failed
        });
        assertThat(database.rowCount()).isZero();
    }

    @Test
    void lockDue_returnsOnlyDueUnsentRowsOldestFirst() {
        OutboxMessage first = OutboxTestDatabase.message("image.uploaded");
        OutboxMessage second = OutboxTestDatabase.message("report.drafted");
        OutboxMessage sent = OutboxTestDatabase.message("report.confirmed");
        OutboxMessage backingOff = OutboxTestDatabase.message("task.recorded");
        repository.insert(second, NOW.plusSeconds(2));
        repository.insert(first, NOW.plusSeconds(1));
        repository.insert(sent, NOW);
        repository.insert(backingOff, NOW);
        repository.markPublished(sent.eventId(), NOW);
        repository.markFailed(backingOff.eventId(), 1, NOW.plusSeconds(60), "broker unreachable");

        List<OutboxMessage> due = database.transactions.execute(status -> repository.lockDue(NOW.plusSeconds(5), 10));

        assertThat(due).extracting(OutboxMessage::eventId).containsExactly(first.eventId(), second.eventId());
        assertThat(due.getFirst().payload()).isEqualTo("{\"taskId\":1}");
        assertThat(due.getFirst().correlationId()).isEqualTo("corr-1");
    }

    @Test
    void markFailed_countsAttemptsAndMakesTheRowDueAgainLater() {
        OutboxMessage message = OutboxTestDatabase.message("task.recorded");
        repository.insert(message, NOW);
        repository.markFailed(message.eventId(), 3, NOW.plusSeconds(4), "x".repeat(800));

        List<OutboxMessage> tooEarly = database.transactions.execute(status -> repository.lockDue(NOW.plusSeconds(3), 10));
        assertThat(tooEarly).isEmpty();
        List<OutboxMessage> due = database.transactions.execute(status -> repository.lockDue(NOW.plusSeconds(4), 10));
        assertThat(due).singleElement().extracting(OutboxMessage::attempts).isEqualTo(3);
    }

    @Test
    void backlog_reportsUnsentCountOldestAgeAndAttempts() {
        OutboxMessage old = OutboxTestDatabase.message("image.uploaded");
        OutboxMessage recent = OutboxTestDatabase.message("report.drafted");
        repository.insert(old, NOW);
        repository.insert(recent, NOW.plusSeconds(100));
        repository.markFailed(old.eventId(), 4, NOW.plusSeconds(200), "down");

        OutboxRepository.OutboxBacklog backlog = repository.backlog(NOW.plusSeconds(150));

        assertThat(backlog.pending()).isEqualTo(2);
        assertThat(backlog.oldestAge()).isEqualTo(Duration.ofSeconds(150));
        assertThat(backlog.maxAttempts()).isEqualTo(4);
        assertThat(repository.backlog(NOW).pending()).isEqualTo(2);
    }

    @Test
    void emptyBacklog_isZero() {
        OutboxRepository.OutboxBacklog backlog = repository.backlog(NOW);
        assertThat(backlog.pending()).isZero();
        assertThat(backlog.oldestAge()).isEqualTo(Duration.ZERO);
    }

    @Test
    void deletePublishedBefore_keepsUnsentAndRecentRows() {
        OutboxMessage oldSent = OutboxTestDatabase.message("image.uploaded");
        OutboxMessage recentSent = OutboxTestDatabase.message("report.drafted");
        OutboxMessage oldUnsent = OutboxTestDatabase.message("task.recorded");
        repository.insert(oldSent, NOW);
        repository.insert(recentSent, NOW);
        repository.insert(oldUnsent, NOW);
        repository.markPublished(oldSent.eventId(), NOW);
        repository.markPublished(recentSent.eventId(), NOW.plus(Duration.ofDays(6)));

        int deleted = repository.deletePublishedBefore(NOW.plus(Duration.ofDays(1)));

        assertThat(deleted).isEqualTo(1);
        assertThat(database.rowCount()).isEqualTo(2);
        assertThat(database.unpublishedCount()).isEqualTo(1);
    }
}
