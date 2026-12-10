/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxTestDatabase.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Test helper: an H2 database in PostgreSQL mode (as in the
 *               services' test profiles) with the outbox table, a JDBC
 *               transaction manager and small query helpers.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/** One fresh in-memory database per instance. */
final class OutboxTestDatabase {

    final DriverManagerDataSource dataSource;
    final JdbcClient jdbcClient;
    final DataSourceTransactionManager transactionManager;
    final TransactionTemplate transactions;
    final JdbcOutboxRepository repository;

    OutboxTestDatabase() {
        dataSource = new DriverManagerDataSource("jdbc:h2:mem:outbox-" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        jdbcClient = JdbcClient.create(dataSource);
        transactionManager = new DataSourceTransactionManager(dataSource);
        transactions = new TransactionTemplate(transactionManager);
        repository = new JdbcOutboxRepository(jdbcClient, false);
        repository.createTableIfMissing();
    }

    long rowCount() {
        return jdbcClient.sql("SELECT COUNT(*) FROM " + JdbcOutboxRepository.TABLE).query(Long.class).single();
    }

    long unpublishedCount() {
        return jdbcClient.sql("SELECT COUNT(*) FROM " + JdbcOutboxRepository.TABLE + " WHERE published_at IS NULL")
                .query(Long.class).single();
    }

    String routingKeyOf(UUID eventId) {
        return jdbcClient.sql("SELECT routing_key FROM " + JdbcOutboxRepository.TABLE + " WHERE event_id = ?")
                .param(eventId).query(String.class).single();
    }

    static OutboxMessage message(String routingKey) {
        return new OutboxMessage(UUID.randomUUID(), routingKey, "uk.ac.kingston.ims.common.events.TaskRecordedEvent",
                "{\"taskId\":1}", "corr-1", 0);
    }
}
