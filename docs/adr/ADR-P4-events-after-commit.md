# ADR-P4: Transactional outbox for business and audit events

| Field | Value |
|---|---|
| Status | Accepted. Superseded the original "publish after commit" decision in Phase 8R (R03) |
| Date | 2026-12-09 (proposed), 2026-12-11 (decided) |
| Related | TRD Section 9, ADR-P6 (revocation events), `docs/remediation/R03-event-delivery.md` |

## Context

Domain events (`image.uploaded`, `report.drafted`, `report.confirmed`, `task.recorded`) drive the workflow and billing (FR7, FR10), and audit events (`audit.<service>`) carry the security evidence (FR15). An event must never refer to data that was rolled back.

Phases 4 to 6 published each event straight to RabbitMQ once the database transaction had committed (`AfterCommit.run`, or a call after `save`). Each publisher caught the broker error and only logged it. R03 reproduced the result: with RabbitMQ stopped, an image upload, a report draft and a confirmation all succeeded. After the broker came back there were **0 of 3 workflow tasks, a £0.00 bill and 0 of 3 audit records**, permanently, because nothing had kept the events. The same gap exists if a service crashes between its commit and its publish. Consumers were already idempotent (`sourceEventId` in workflow, unique `taskId` in billing, unique `eventId` in audit), with retries and dead-letter queues. A durable queue does not help an event that was never published.

## Options considered

| Option | Loses events when the broker is down at publish time | Loses events when the process crashes after commit | Cost |
|---|---|---|---|
| A. Publish after commit, log failures (previous design) | Yes (reproduced) | Yes | None |
| B. Like A, plus in-memory retry | No, while the process lives | Yes | Small; still loses events on restart |
| C. Make the request fail when the broker is down | No | Yes (commit already done) | Clinical work blocked by a messaging outage; still a crash gap |
| D. Distributed transaction (XA) between PostgreSQL and RabbitMQ | No | No | RabbitMQ does not support XA; heavy |
| **E. Transactional outbox (chosen)** | No | No | One table per producing database, one relay thread per service |

## Decision

Option E, in `ims-common` (`uk.ac.kingston.ims.common.outbox`), used by every service that has a database:

1. **Write.** A producer calls `EventOutbox.enqueue(routingKey, eventId, event)` inside the transaction that changes the business data. `TransactionalEventOutbox` stores the event JSON, its type and the request's correlation ID in the table `ims_event_outbox`, in **the service's own database** (golden rule 5; plain JDBC through `JdbcOutboxRepository`, so no JPA entity lives in `ims-common`). It refuses to run without an active transaction. A rolled-back change therefore stores no event, and a committed change always has one.
2. **Relay.** `OutboxRelay` (one thread per service) runs right after each commit and every second:
   - it locks due rows (`FOR UPDATE SKIP LOCKED` on PostgreSQL, so two instances never send the same row at once);
   - it sends each one through `RabbitEventSender`, which uses publisher confirms and `mandatory`;
   - it marks the row sent only after the broker confirms it.
   A timeout, a negative confirmation, an unroutable message or an unreachable broker counts as a failure. The row stays, with exponential backoff (1 s doubling to at most 60 s), and the batch stops at the first failure.
3. **Producers switched.** The image upload, report draft and consultation now save their data and enqueue the event (and the audit record) in one `TransactionOperations` block. File storage and HTTP checks stay outside it. Report confirmation and event-driven task recording were already `@Transactional` and enqueue directly. `OutboxImageEventPublisher`, `OutboxReportEventPublisher` and `OutboxTaskEventPublisher` replace the three `Rabbit*EventPublisher` classes behind the same interfaces.
4. **Audit.** `OutboxAuditPublisher` replaces the direct `RabbitAuditPublisher` in every service with a database. Audit events are **durably buffered, never dropped**:
   - The audit of a successful change commits with the change.
   - A denial or failure (`action=DENIED`, or an outcome other than `SUCCESS`) gets its own transaction, so it survives the rollback of the refused request.
   - So does any event raised outside a read-write transaction (reads, logins).
   - If even the local buffer cannot be written, the request fails (fail closed).
   The gateway has no database and does not audit.
5. **Consumers unchanged.** Delivery is at-least-once, so consumers stay idempotent: workflow by `sourceEventId`, billing by unique `taskId`, audit by unique `eventId`. Retries (3 attempts) and dead-letter queues (`*.dlq`) still handle messages that can never be processed.
6. **Visibility and retention.**
   - Each failed attempt is logged at WARN, and at ERROR from the 5th attempt.
   - An unsent event older than 2 minutes produces an ERROR backlog line once a minute (count, age, attempts).
   - Sent rows are kept for 7 days and then deleted; unsent rows are never deleted.
   - All of these are `ims.outbox.*` settings.

Not changed: `account.disabled` and the revocation snapshots (ADR-P6) are still sent directly, because the 30 s snapshot already repairs a lost revocation event.

## Consequences

- No silent loss for the paths claimed reliable (image upload, report draft and confirmation, task recording, audit): verified by `scripts/event-delivery-check.sh`, which stops RabbitMQ during the CT flow and kills the producing services before the broker returns.
- **At-least-once, not exactly-once.** A crash after the broker confirms but before the row is marked sent repeats the event; the consumers' idempotency handles it. Exactly-once delivery is not claimed.
- Delivery is normally immediate (woken after commit). During an outage, events wait in the database and go out after the broker returns, after at most one backoff interval (60 s or less).
- **Bills can lag behind tasks.** Charges still arrive by event. The patient history now flags recorded tasks that have no charge yet ("N recorded task(s) not charged yet; the total may still rise"), so a lagging total is never shown as final.
- **Image files** live outside the database. The file is stored before the metadata transaction and deleted again if that transaction fails. Only a process crash between those two steps can leave an orphan file without metadata. It holds no patient-visible record and no event; it is a storage-cost issue, recorded as future work (an orphan sweep), not a consistency issue.
- Each producing database gains one table, created on start-up. The relay polls once a second (an indexed query).
- RabbitMQ settings: every service with a database must set `spring.rabbitmq.publisher-confirm-type: correlated` and `publisher-returns: true`. The outbox refuses to start without them.
- Production path: the same pattern with a change-data-capture relay (for example Debezium), or a managed broker with an outbox connector; recorded in `docs/future-work.md`.
