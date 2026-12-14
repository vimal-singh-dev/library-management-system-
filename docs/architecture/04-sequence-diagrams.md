# LibraryOS — Sequence Diagrams

## 1. Atomic Book Issuance (`POST /api/v1/loans/issue`)

```mermaid
sequenceDiagram
    autonumber
    actor Lib as Librarian
    participant API as CirculationController
    participant Svc as CirculationService
    participant DB as PostgreSQL (TX)
    participant Outbox as OutboxEvents

    Lib->>API: POST /api/v1/loans/issue (copyId/accession, memberId)
    API->>Svc: issueBook(command, librarianId)
    activate Svc
    Svc->>DB: BEGIN TRANSACTION
    Svc->>DB: SELECT copy FOR UPDATE (pessimistic lock)
    Svc->>Svc: Validate member ACTIVE, not expired, branch match
    Svc->>Svc: Validate activeLoans < maxLoans & unpaidFines <= limit
    alt Copy status == AVAILABLE or ALLOCATED to member
        Svc->>Svc: Compute dueAt using BorrowingPolicy + Holidays
        Svc->>DB: INSERT loans (unique partial index enforces 1 active loan)
        Svc->>DB: UPDATE book_copies SET status='ISSUED'
        Svc->>DB: INSERT copy_state_history + audit_logs
        Svc->>Outbox: INSERT outbox_events (BOOK_ISSUED)
        Svc->>DB: COMMIT
        Svc-->>API: 201 Created (LoanReceiptDto)
    else Conflict / Ineligible
        Svc->>DB: ROLLBACK
        Svc-->>API: 409 Conflict / 422 Unprocessable (ProblemDetail)
    end
    deactivate Svc
```

## 2. Return & Automatic Reservation Allocation (`POST /api/v1/loans/return`)

```mermaid
sequenceDiagram
    autonumber
    actor Lib as Librarian
    participant Svc as CirculationService
    participant Fin as FineService
    participant Res as ReservationService
    participant DB as PostgreSQL (TX)

    Lib->>Svc: returnBook(accessionNumber, condition)
    Svc->>DB: Lock book_copy + active loan FOR UPDATE
    Svc->>Fin: calculateOverdueFine(loan, returnedAt, holidays)
    alt Overdue days > grace period
        Fin->>DB: INSERT fines (amount capped at max_fine_amount)
    end
    Svc->>DB: UPDATE loans SET status='RETURNED', returned_at=NOW()
    Svc->>Res: findNextWaitingReservation(titleId, branchId)
    alt Waiting reservation exists & copy condition is borrowable
        Res->>DB: UPDATE reservation SET status='ALLOCATED'
        Res->>DB: INSERT reservation_allocations (pickup_deadline = +48h)
        Svc->>DB: UPDATE book_copies SET status='RESERVED'
        Svc->>DB: INSERT outbox_events (RESERVED_BOOK_AVAILABLE)
    else No waiting reservation
        Svc->>DB: UPDATE book_copies SET status='AVAILABLE' (or DAMAGED if reported)
    end
    Svc->>DB: COMMIT
```

## 3. Refresh Token Rotation & Replay Detection

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Auth as AuthController
    participant DB as PostgreSQL

    User->>Auth: POST /api/v1/auth/refresh (Cookie: refresh_token)
    Auth->>DB: Lookup SHA-256(token) in refresh_tokens
    alt Token already revoked (Replay detected!)
        Auth->>DB: Revoke entire token family_id + log security audit
        Auth-->>User: 401 Unauthorized (clear cookies)
    else Valid unrevoked token
        Auth->>DB: Mark old token revoked, insert rotated token in same family_id
        Auth-->>User: 200 OK + Set-Cookie (new access_token + refresh_token)
    end
```
