# Phase 8R, R03: Event delivery and billing consistency

| Field | Value |
|---|---|
| Work package | R03 (gate 8R.2), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done. Event loss at the producer boundary reproduced and closed with a transactional outbox; at-least-once delivery, not exactly-once |
| Decision record | `docs/adr/ADR-P4-events-after-commit.md` (completed; was "Proposed" with a TODO) |

## 1. Event map (before the change)

| Routing key | Producer (trigger) | How it was published | Consumer queue | Idempotency key | Retry and DLQ |
|---|---|---|---|---|---|
| `image.uploaded` | imaging-service (upload) | after `save` commits; broker error logged and dropped | `workflow.events.q` | `sourceEventId` (unique) | 3 attempts, `workflow.events.dlq` |
| `report.drafted` | diagnosis-service (draft) | after `save` commits; error logged and dropped | `workflow.events.q` | `sourceEventId` | as above |
| `report.confirmed` | diagnosis-service (confirm) | `AfterCommit.run`; error logged and dropped | `workflow.events.q` | `sourceEventId` | as above |
| `task.recorded` | workflow-service (event-driven task or consultation) | `AfterCommit.run`; error propagated (listener retry re-announces), consultation path lost it | `billing.tasks.q` | `taskId` (unique) | 3 attempts, `billing.tasks.dlq` |
| `audit.<service>` | every service | sent straight away; error logged at WARN and dropped | `audit.q` | `eventId` (unique) | 3 attempts, `audit.dlq` |
| `account.disabled`, `account.revocations*` | auth-service | direct (ADR-P6) | per-instance exclusive queues | n/a | snapshot every 30 s repairs loss |

No producer used publisher confirms, so even a "successful" send could have been lost unnoticed (for example, routed to no queue).

## 2. Reproduction

Tool: `scripts/event-delivery-check.sh` (new, re-runnable, changes the running stack and restores it). The producer scenario:

1. creates a patient;
2. stops RabbitMQ;
3. uploads a CT image, drafts the report and confirms it;
4. kills imaging, diagnosis and workflow (`docker compose kill`, like a crash) and starts them again while the broker is still down;
5. starts RabbitMQ;
6. waits for 3 workflow tasks, the £252.00 bill and the 3 audit records written during the outage.

The other scenarios: billing stopped during the flow (catch-up), a replayed `task.recorded` (no double charge), and an unpriceable task (dead-letter queue).

**Before** (`6a2517b`, the R02 head):

| Check | Result |
|---|---|
| upload, draft, confirm with the broker down | accepted (201, 201, 200) |
| workflow tasks after the broker returned | **0 of 3** after 124 s |
| bill | **£0.00** (expected £252.00) |
| audit records written during the outage | **0 of 3** (CREATE 2 -> 2, UPDATE 0 -> 0) |
| billing stopped, then started | caught up: 3 tasks, £252.00 |
| replayed task | not charged again |
| unpriceable task | rejected after 3 attempts, in `billing.tasks.dlq` |

So consumer outages and duplicates were already handled. The loss was entirely at the producer boundary: the image, report and confirmation were stored but never announced, so no task, no charge and no audit record existed for them, and nothing showed it apart from log lines.

## 3. Change

Transactional outbox in `ims-common`, applied to every producing path. Full reasoning and alternatives are in ADR-P4.

- `ims_event_outbox` table in each service's own database. The event row commits or rolls back with the business change.
- `OutboxRelay`: sends after each commit and every second, with publisher confirms and `mandatory`; marks a row sent only when the broker confirms it; retries with backoff from 1 s up to 60 s; logs failures at WARN, then ERROR, and logs a stuck backlog at ERROR; deletes sent rows after 7 days.
- Image upload, report draft and consultation: the data save and the outbox writes are one transaction. Report confirmation and event-driven tasks already were.
- Audit through the outbox in every service with a database. A successful change's audit commits with the change; denials, failures, reads and logins get their own transaction, so they survive a rollback. If the buffer cannot be written, the request fails.
- auth, patient and staff services no longer publish audits from an `afterCommit` callback. Spring warns that data access there still joins the finished transaction, which would have silently lost the outbox row.
- Patient history: while a recorded task has no charge yet, the history is `partial` with "N recorded task(s) not charged yet; the total may still rise". The web client and CLI already show these warnings.

## 4. Results after the change

`scripts/event-delivery-check.sh` on the rebuilt stack: **all 12 checks pass**.

| Check | Result |
|---|---|
| upload, draft, confirm with the broker down | accepted (201, 201, 200) |
| workflow tasks after the broker returned (producers killed and restarted during the outage) | **3 of 3**, 15 s after the gateway accepted requests again |
| bill | **£252.00** |
| audit records written during the outage | **3 of 3** (CREATE 2 -> 4, UPDATE 0 -> 1) |
| billing stopped, then started | 3 tasks, £252.00 |
| replayed task | not charged again (still £252.00) |
| unpriceable task | in `billing.tasks.dlq` (1 -> 2); bill unchanged |

Evidence from the imaging-service log for the outage run: the event was stored at 23:56:01 while the broker was down. After the kill and restart, the relay logged `Outbox event not delivered, will retry ... attempts=1` at 23:56:40, then delivered it once RabbitMQ was back. Outbox tables afterwards: imaging 12 of 12 rows sent (at most 1 failed attempt), diagnosis 16 of 16 (at most 3), workflow 17 of 17, patient 4 of 4.

Other runs on the same stack: `scripts/smoke-test.sh` passes (3 tasks, £252.00), and `scripts/revocation-check.sh` passes (R02 unaffected).

### Automated tests

| Module | New or changed tests | Covers |
|---|---|---|
| ims-common | `JdbcOutboxRepositoryTest`, `TransactionalEventOutboxTest`, `OutboxRelayTest`, `RabbitEventSenderTest`, `OutboxAuditPublisherTest`, `OutboxAutoConfigurationTest` (32 tests) | rolled-back change stores nothing; event needs a transaction; wire format; confirmed rows not resent; broker down keeps rows, stops the batch, backs off (capped); all rows delivered once the broker returns; retention keeps unsent rows; denial and failed-login audits survive a rollback; fail closed when the buffer cannot be written; refuses to start without confirms; gateway (no database) unchanged |
| workflow-service | `WorkflowOutboxIntegrationTest` (real outbox on H2) | consultation stores its event and audit with the task and the relay hands both over; a refused consultation stores nothing; an imaging event becomes one task announced through the outbox |
| patient-service | `PatientHistoryServiceImplTest.taskNotChargedYet_marksTheTotalAsNotFinal` | lagging total is flagged |
| imaging, diagnosis, workflow | existing unit tests updated for the transaction parameter | unchanged behaviour |

Full run (`./mvnw verify`, all modules except the CLI): BUILD SUCCESS, **297 tests, 0 failures** (261 before R03): ims-common 89, api-gateway 13, auth-service 32, patient-service 38, staff-service 20, imaging-service 31, workflow-service 19, diagnosis-service 22, billing-service 26, audit-service 7. The CLI and web client did not change.

## 5. Remaining limitations

- **At-least-once.** A crash after the broker's confirmation but before the row is marked sent repeats an event. The consumers drop the duplicate (shown by the replay check). Exactly-once delivery is not claimed.
- **Delay during an outage.** Events wait in the database and leave within one backoff interval (60 s or less) after the broker returns. During that time the history flags the uncharged tasks.
- **Orphan image files.** The file is stored before the metadata transaction and deleted if the transaction fails. Only a process crash between the two leaves a file with no metadata; no record or event refers to it. An orphan sweep is future work.
- **Dead-letter queues** are visible in the RabbitMQ management UI (`*.dlq`), and a fixed message can be moved back from there. There are no automatic alerts (future work).
- **Revocation events** (`account.disabled`) stay direct, because the 30 s snapshot repairs a lost one (ADR-P6).
