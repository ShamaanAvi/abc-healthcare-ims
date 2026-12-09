# ADR-P4: Events published after commit vs transactional outbox

| Field | Value |
|---|---|
| Status | Proposed (to be confirmed in Phase 4 and 5) |
| Date | 2026-12-09 |
| Related | TRD Section 9 |

## Context

Domain events (`image.uploaded`, `report.drafted`, `report.confirmed`, `task.recorded`) must never refer to data that was rolled back.

## Decision

Publish events only after the database transaction commits (`@TransactionalEventListener(phase = AFTER_COMMIT)` or `TransactionSynchronization.afterCommit`). Consumers are idempotent (`sourceEventId` in workflow, unique `taskId` in billing).

## Consequences

- TODO: complete after Phase 5 (the small window where a commit succeeds but publishing fails; the transactional outbox as the production improvement).
