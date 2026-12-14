# ADR-003: Concurrency Control & Transactional Outbox

- **Status**: Accepted
- **Date**: 2026-12-14

## Context
Concurrent librarians issuing the same copy, or multiple borrowers reserving the last copy, can corrupt inventory if handled with naive read-then-write logic. Notification delivery over SMTP must never roll back a completed circulation transaction or drop emails on restart.

## Decision
1. **Copy Locking**: Lock `book_copies` rows with `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) during issue, return, transfer, and reservation allocation, backed by PostgreSQL partial unique index `CREATE UNIQUE INDEX uq_loans_active_copy ON loans(copy_id) WHERE status IN ('ACTIVE', 'OVERDUE')` and `@Version` optimistic locking.
2. **Transactional Outbox**: Persist notification events inside the same database transaction in `outbox_events` (`PENDING`, `PROCESSING`, `SENT`, `DEAD_LETTER`) with a deduplication key and scheduled retry worker.

## Consequences
- **Pros**: Provably prevents double issuing and lost notifications even across restarts.
- **Cons**: Slight row lock contention only on the exact `copy_id` being mutated concurrently (sub-millisecond).
