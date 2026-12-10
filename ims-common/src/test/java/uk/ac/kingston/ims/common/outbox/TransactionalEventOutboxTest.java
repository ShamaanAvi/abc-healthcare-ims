/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : TransactionalEventOutboxTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the producer side of the outbox: the event is stored as
 *               wire JSON with its type and correlation ID, only inside a
 *               transaction; a rolled-back change stores and wakes nothing;
 *               a committed one wakes the relay after the commit.
 *  Design ref : ADR-P4 (transactional outbox)
 *  Traces to  : FR7, FR10, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.outbox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionalEventOutboxTest {

    private final OutboxTestDatabase database = new OutboxTestDatabase();
    private final AtomicInteger wakeUps = new AtomicInteger();
    private final TransactionalEventOutbox outbox = new TransactionalEventOutbox(database.repository,
            new JsonMapper(), Clock.systemUTC(), wakeUps::incrementAndGet);
    private final TaskRecordedEvent event = TaskRecordedEvent.create(42L, 100001L, null, "CONSULTATION", null, 7L);

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void enqueue_outsideATransaction_isRefused() {
        assertThatThrownBy(() -> outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active transaction");
        assertThat(database.rowCount()).isZero();
    }

    @Test
    void committedChange_storesWireJsonAndWakesTheRelayAfterCommit() {
        MDC.put(CorrelationId.MDC_KEY, "req-123");
        database.transactions.executeWithoutResult(status -> {
            outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event);
            assertThat(wakeUps.get()).isZero(); // not before the commit
        });

        assertThat(wakeUps.get()).isEqualTo(1);
        List<OutboxMessage> stored = database.transactions.execute(status ->
                database.repository.lockDue(java.time.Instant.now().plusSeconds(1), 10));
        assertThat(stored).singleElement().satisfies(message -> {
            assertThat(message.eventId()).isEqualTo(event.eventId());
            assertThat(message.routingKey()).isEqualTo(EventRouting.TASK_RECORDED);
            assertThat(message.eventType()).isEqualTo(TaskRecordedEvent.class.getName());
            assertThat(message.correlationId()).isEqualTo("req-123");
            assertThat(message.payload()).contains("\"taskId\":42").contains("\"taskType\":\"CONSULTATION\"");
        });
    }

    @Test
    void rolledBackChange_storesNothingAndWakesNothing() {
        database.transactions.executeWithoutResult(status -> {
            outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event);
            status.setRollbackOnly();
        });
        assertThat(database.rowCount()).isZero();
        assertThat(wakeUps.get()).isZero();
    }

    @Test
    void sameEventTwice_isStoredOnce() {
        database.transactions.executeWithoutResult(status ->
                outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event));
        assertThatThrownBy(() -> database.transactions.executeWithoutResult(status ->
                outbox.enqueue(EventRouting.TASK_RECORDED, event.eventId(), event)))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        assertThat(database.rowCount()).isEqualTo(1);
    }
}
