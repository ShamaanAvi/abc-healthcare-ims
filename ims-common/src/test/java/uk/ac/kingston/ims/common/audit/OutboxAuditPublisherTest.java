/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxAuditPublisherTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the audit policy during outages: audit events are
 *               buffered in the outbox (never dropped); a change's audit
 *               commits or rolls back with the change; a DENIED event and a
 *               read audited in a read-only transaction survive a rollback;
 *               if the buffer cannot be written the request fails.
 *  Design ref : ADR-P4 (transactional outbox), CWK1 Table 12 (audit)
 *  Traces to  : FR15, NFR2, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.outbox.EventOutbox;
import uk.ac.kingston.ims.common.outbox.JdbcOutboxRepository;
import uk.ac.kingston.ims.common.outbox.TransactionalEventOutbox;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxAuditPublisherTest {

    private final DriverManagerDataSource dataSource = new DriverManagerDataSource("jdbc:h2:mem:audit-"
            + UUID.randomUUID() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
    private final JdbcClient jdbcClient = JdbcClient.create(dataSource);
    private final DataSourceTransactionManager transactionManager = new DataSourceTransactionManager(dataSource);
    private final TransactionTemplate readWrite = new TransactionTemplate(transactionManager);
    private final TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
    private final OutboxAuditPublisher publisher;

    OutboxAuditPublisherTest() {
        JdbcOutboxRepository repository = new JdbcOutboxRepository(jdbcClient, false);
        repository.createTableIfMissing();
        EventOutbox outbox = new TransactionalEventOutbox(repository, new JsonMapper(), Clock.systemUTC(), () -> { });
        TransactionTemplate newTransaction = new TransactionTemplate(transactionManager);
        newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        publisher = new OutboxAuditPublisher(outbox, newTransaction);
        readOnly.setReadOnly(true);
    }

    private static AuditEvent audit(AuditAction action) {
        return AuditEvent.create(7L, "DOCTOR", action, "IMAGE", "img-1", 100001L, "imaging-service",
                action == AuditAction.DENIED ? AuditEvent.OUTCOME_DENIED : AuditEvent.OUTCOME_SUCCESS);
    }

    private long stored(String routingKey) {
        return jdbcClient.sql("SELECT COUNT(*) FROM " + JdbcOutboxRepository.TABLE + " WHERE routing_key = ?")
                .param(routingKey).query(Long.class).single();
    }

    @Test
    void auditOutsideATransaction_isBufferedInItsOwn() {
        publisher.publish(audit(AuditAction.LOGIN));
        assertThat(stored("audit.imaging-service")).isEqualTo(1);
    }

    @Test
    void changeAudit_commitsWithTheChange() {
        readWrite.executeWithoutResult(status -> publisher.publish(audit(AuditAction.CREATE)));
        assertThat(stored("audit.imaging-service")).isEqualTo(1);
    }

    @Test
    void changeAudit_rolledBackWithTheChange() {
        readWrite.executeWithoutResult(status -> {
            publisher.publish(audit(AuditAction.CREATE));
            status.setRollbackOnly();
        });
        assertThat(stored("audit.imaging-service")).isZero();
    }

    @Test
    void denial_survivesTheRollbackOfTheRefusedRequest() {
        readWrite.executeWithoutResult(status -> {
            publisher.publish(audit(AuditAction.DENIED));
            status.setRollbackOnly(); // ForbiddenException rolls the request back
        });
        assertThat(stored("audit.imaging-service")).isEqualTo(1);
    }

    @Test
    void failedAttempt_survivesTheRollback() {
        AuditEvent failedLogin = AuditEvent.create(null, null, AuditAction.LOGIN, null, null, null, "auth-service",
                AuditEvent.OUTCOME_FAILURE);
        readWrite.executeWithoutResult(status -> {
            publisher.publish(failedLogin);
            status.setRollbackOnly();
        });
        assertThat(stored("audit.auth-service")).isEqualTo(1);
    }

    @Test
    void readAudit_inAReadOnlyTransaction_isStoredInANewOne() {
        readOnly.executeWithoutResult(status -> publisher.publish(audit(AuditAction.READ)));
        assertThat(stored("audit.imaging-service")).isEqualTo(1);
    }

    @Test
    void listReads_inAReadOnlyTransaction_areStoredTogether() {
        readOnly.executeWithoutResult(status -> publisher.publishAll(List.of(audit(AuditAction.READ),
                audit(AuditAction.READ), audit(AuditAction.READ))));
        assertThat(stored("audit.imaging-service")).isEqualTo(3);
    }

    @Test
    void listReads_bufferUnavailable_storeNoneAndFail() {
        jdbcClient.sql("DROP TABLE " + JdbcOutboxRepository.TABLE).update();
        assertThatThrownBy(() -> publisher.publishAll(List.of(audit(AuditAction.READ), audit(AuditAction.READ))))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void bufferUnavailable_failsTheRequest() {
        jdbcClient.sql("DROP TABLE " + JdbcOutboxRepository.TABLE).update(); // stands in for a database failure
        assertThatThrownBy(() -> publisher.publish(audit(AuditAction.READ)))
                .isInstanceOf(RuntimeException.class);
    }
}
