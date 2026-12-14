# LibraryOS — Risk Matrix, Traceability, Milestones & DoR/DoD

---

## 1. Risk Assessment & Mitigation Plan

| Risk ID | Risk Description | Likelihood | Impact | Mitigation Strategy |
| --- | --- | --- | --- | --- |
| `RSK-01` | Race condition double-issuing same physical copy | Medium | Critical | `SELECT ... FOR UPDATE` pessimistic lock on `book_copies` + PostgreSQL partial unique index `uq_active_loan_per_copy` + optimistic `@Version` |
| `RSK-02` | Duplicate payment webhook or fine ledger drift | Medium | High | `BigDecimal` arithmetic, unique `idempotency_key` & `provider_event_id` constraints, HMAC-SHA256 signature verification |
| `RSK-03` | Cross-branch / IDOR data exposure | Medium | Critical | Mandatory `InstitutionBranchContext` validation in service layer + integration tests verifying `403` on cross-tenant IDs |
| `RSK-04` | Malicious file upload (XXE, path traversal, polyglot executable) | Medium | High | Magic-byte MIME verification (Apache Tika / signature check), strict size limits, randomized UUID object keys in MinIO, `Content-Disposition: attachment` |
| `RSK-05` | Redis or SMTP downtime blocking core circulation | Medium | Medium | Graceful fallback on cache miss (`CacheErrorHandler`), transactional outbox persisting notifications in PostgreSQL for async retry |
| `RSK-06` | External ISBN/AI API outage or hallucination | High | Medium | Resilience timeouts + deterministic local fallback; AI assistant restricted strictly to DB query results |
| `RSK-07` | Backup failure or unverified restore | Low | Critical | Automated pg_dump + MinIO backup scripts + scheduled checksum & restore drill into isolated test DB |

---

## 2. Requirement Traceability Matrix (RTM — Core Mapping)

| Req ID | Module | Database Tables | API Endpoints | Verification Tests |
| --- | --- | --- | --- | --- |
| `FR-AUTH-01..07` | `auth`, `iam` | `users`, `roles`, `permissions`, `refresh_tokens`, `login_history`, `mfa_recovery_codes` | `/api/v1/auth/**`, `/api/v1/users/**`, `/api/v1/roles/**` | `AuthIntegrationTest`, `RbacSecurityTest`, `e2e/auth.spec.ts` |
| `FR-CAT-01..04` | `catalog` | `book_titles`, `book_editions`, `book_copies`, `authors`, `publishers`, `categories` | `/api/v1/books/**`, `/api/v1/copies/**`, `/api/v1/authors/**` | `CatalogSearchIntegrationTest`, `BulkImportUnitTest` |
| `FR-INV-01..02` | `inventory` | `book_copies`, `copy_state_history`, `book_transfers`, `inventory_audits`, `purchase_orders` | `/api/v1/inventory/**`, `/api/v1/acquisitions/**` | `CopyStateMachineTest`, `InventoryTransferIntegrationTest` |
| `FR-CIR-01..04` | `circulation` | `loans`, `loan_renewals`, `borrowing_policies`, `holidays` | `/api/v1/loans/**` | `CirculationConcurrencyTest`, `DueDateHolidayTest` |
| `FR-RES-01` | `reservation` | `reservations`, `reservation_allocations` | `/api/v1/reservations/**` | `ReservationQueueIntegrationTest`, `ReservationExpiryTest` |
| `FR-FIN-01..03` | `finance` | `fines`, `payments`, `payment_allocations`, `refunds` | `/api/v1/fines/**`, `/api/v1/payments/**` | `FineCalculationTest`, `PaymentWebhookIdempotencyTest` |
| `FR-MEM-01` | `membership` | `members`, `memberships`, `departments`, `courses` | `/api/v1/members/**` | `MembershipLifecycleTest`, `e2e/member.spec.ts` |
| `FR-DIG-01` | `digital` | `digital_resources`, `resource_access_logs` | `/api/v1/digital-resources/**` | `DigitalLibrarySecurityTest` |
| `FR-NTF-01` | `notification` | `notifications`, `notification_preferences`, `outbox_events` | `/api/v1/notifications/**` | `OutboxNotificationIntegrationTest` |
| `FR-ANL-01` | `analytics` | Read views / aggregates across catalog, loans, fines | `/api/v1/analytics/**`, `/api/v1/reports/**` | `AnalyticsIntegrationTest` |

---

## 3. Definition of Ready (DoR) & Definition of Done (DoD)

### Definition of Ready (DoR)
1. Requirement ID, priority tier (P0/P1/P2), and acceptance criteria are documented.
2. Required DB schema changes (Flyway script) and API DTO contracts are specified.
3. Authorization role/permission & branch boundary rules are defined.
4. Edge cases and failure modes are identified.

### Definition of Done (DoD)
1. Code compiles cleanly with zero errors and adheres to Clean Architecture module boundaries.
2. Server-side validation (Jakarta Bean Validation / Zod) and RBAC checks are enforced.
3. Unit and integration tests written and passing locally / in CI (real PostgreSQL via Testcontainers where applicable).
4. Frontend pages tested on desktop & mobile viewports with keyboard navigation and zero unresolved `axe-core` critical violations.
5. OpenAPI annotations updated; no hardcoded secrets or non-functional placeholder buttons exist.
6. Changes committed using Conventional Commits and pushed to GitHub.
