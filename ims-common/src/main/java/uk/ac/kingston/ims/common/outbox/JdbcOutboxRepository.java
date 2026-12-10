/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JdbcOutboxRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : JDBC implementation of the outbox table (ims_event_outbox)
 *               in the service's own database. Plain JDBC instead of a JPA
 *               entity, because ims-common holds no entities (golden rule 5);
 *               JdbcClient joins the service's JPA transaction on the same
 *               DataSource. SQL works on PostgreSQL and on H2 (tests).
 *  Design ref : ADR-P4 (transactional outbox), Repository pattern
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Outbox table access with {@link JdbcClient}.
 */
public class JdbcOutboxRepository implements OutboxRepository {

    /** Table name; one table per service database. */
    public static final String TABLE = "ims_event_outbox";

    /** Longest stored error text. */
    static final int MAX_ERROR_LENGTH = 500;

    private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
            + "event_id UUID PRIMARY KEY, "
            + "routing_key VARCHAR(100) NOT NULL, "
            + "event_type VARCHAR(200) NOT NULL, "
            + "payload TEXT NOT NULL, "
            + "correlation_id VARCHAR(100), "
            + "created_at TIMESTAMP WITH TIME ZONE NOT NULL, "
            + "attempts INT NOT NULL DEFAULT 0, "
            + "next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL, "
            + "published_at TIMESTAMP WITH TIME ZONE, "
            + "last_error VARCHAR(" + MAX_ERROR_LENGTH + "))";

    private static final String CREATE_INDEX = "CREATE INDEX IF NOT EXISTS ix_" + TABLE + "_due ON " + TABLE
            + " (published_at, next_attempt_at)";

    private final JdbcClient jdbcClient;
    private final boolean supportsSkipLocked;

    /**
     * @param jdbcClient         client on the service's DataSource
     * @param supportsSkipLocked true on PostgreSQL: lock rows with {@code FOR UPDATE SKIP LOCKED};
     *                           false (H2 in tests): plain {@code FOR UPDATE}
     */
    public JdbcOutboxRepository(JdbcClient jdbcClient, boolean supportsSkipLocked) {
        this.jdbcClient = jdbcClient;
        this.supportsSkipLocked = supportsSkipLocked;
    }

    @Override
    public void createTableIfMissing() {
        jdbcClient.sql(CREATE_TABLE).update();
        jdbcClient.sql(CREATE_INDEX).update();
    }

    @Override
    public void insert(OutboxMessage message, Instant now) {
        jdbcClient.sql("INSERT INTO " + TABLE + " (event_id, routing_key, event_type, payload, correlation_id, "
                        + "created_at, attempts, next_attempt_at) VALUES (?, ?, ?, ?, ?, ?, 0, ?)")
                .params(message.eventId(), message.routingKey(), message.eventType(), message.payload(),
                        message.correlationId(), utc(now), utc(now))
                .update();
    }

    @Override
    public List<OutboxMessage> lockDue(Instant now, int limit) {
        String lockClause = supportsSkipLocked ? " FOR UPDATE SKIP LOCKED" : " FOR UPDATE";
        return jdbcClient.sql("SELECT event_id, routing_key, event_type, payload, correlation_id, attempts FROM "
                        + TABLE + " WHERE published_at IS NULL AND next_attempt_at <= ? "
                        + "ORDER BY created_at LIMIT ?" + lockClause)
                .params(utc(now), limit)
                .query(JdbcOutboxRepository::toMessage)
                .list();
    }

    @Override
    public void markPublished(UUID eventId, Instant now) {
        jdbcClient.sql("UPDATE " + TABLE + " SET published_at = ?, last_error = NULL WHERE event_id = ?")
                .params(utc(now), eventId)
                .update();
    }

    @Override
    public void markFailed(UUID eventId, int attempts, Instant nextAttemptAt, String error) {
        jdbcClient.sql("UPDATE " + TABLE + " SET attempts = ?, next_attempt_at = ?, last_error = ? WHERE event_id = ?")
                .params(attempts, utc(nextAttemptAt), truncate(error), eventId)
                .update();
    }

    @Override
    public OutboxBacklog backlog(Instant now) {
        return jdbcClient.sql("SELECT COUNT(*) AS pending, MIN(created_at) AS oldest, MAX(attempts) AS max_attempts "
                        + "FROM " + TABLE + " WHERE published_at IS NULL")
                .query((resultSet, rowNumber) -> {
                    long pending = resultSet.getLong("pending");
                    OffsetDateTime oldest = resultSet.getObject("oldest", OffsetDateTime.class);
                    Duration oldestAge = oldest == null ? Duration.ZERO
                            : Duration.between(oldest.toInstant(), now).abs();
                    return new OutboxBacklog(pending, oldestAge, resultSet.getInt("max_attempts"));
                })
                .single();
    }

    @Override
    public int deletePublishedBefore(Instant cutoff) {
        return jdbcClient.sql("DELETE FROM " + TABLE + " WHERE published_at IS NOT NULL AND published_at < ?")
                .param(utc(cutoff))
                .update();
    }

    private static OutboxMessage toMessage(ResultSet resultSet, int rowNumber) throws SQLException {
        return new OutboxMessage(resultSet.getObject("event_id", UUID.class), resultSet.getString("routing_key"),
                resultSet.getString("event_type"), resultSet.getString("payload"),
                resultSet.getString("correlation_id"), resultSet.getInt("attempts"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static String truncate(String error) {
        if (error == null || error.length() <= MAX_ERROR_LENGTH) {
            return error;
        }
        return error.substring(0, MAX_ERROR_LENGTH);
    }
}
