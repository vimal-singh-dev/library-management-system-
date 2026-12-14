# LibraryOS — System Architecture

## 1. Architectural Style: Clean Modular Monolith

LibraryOS is engineered as a **Clean Architecture Modular Monolith** inside a single Spring Boot 3.4 deployable unit (`com.libraryos`). Each business domain owns its packages, DTOs, services, domain rules, repositories, and explicit module facade contracts, while communicating across modules via service interfaces or transactional domain events (`outbox_events`).

```mermaid
flowchart TB
    Client["Browser / Mobile PWA (Next.js 15)"] --> Nginx["Nginx Reverse Proxy (TLS, CSP, Rate Limit)"]
    Nginx --> Frontend["Next.js App Server (SSR + Client)"]
    Nginx --> Backend["LibraryOS Modular Monolith (Spring Boot 3.4 / Java 21)"]

    subgraph BackendModules["Spring Boot Modular Monolith"]
        Auth["auth & iam (RBAC, JWT/Cookies, MFA)"]
        Catalog["catalog (Titles, Editions, FTS, MARC21)"]
        Inventory["inventory (Copies, Audits, Transfers, POs)"]
        Circulation["circulation (Loans, Policies, Holidays)"]
        Reservation["reservation (FIFO Queue, Allocations)"]
        Finance["finance (Fines, Payments, Refunds, Sandbox)"]
        Membership["membership (Members, Cards, Depts)"]
        Digital["digital (Signed URLs, Access Logs)"]
        Notification["notification (Outbox Worker, Email/In-App)"]
        Analytics["analytics & ai (KPIs, Reports, Flagged AI)"]
    end

    Backend --> Postgres[("PostgreSQL 16 (Primary + FTS + Outbox)")]
    Backend --> Redis[("Redis 7 (Cache + Rate Limits + Revocation)")]
    Backend --> MinIO[("MinIO S3 (Covers, PDFs, Exports)")]
    Backend --> SMTP["SMTP / Mailpit"]
    Backend --> OTel["Prometheus + Grafana + OpenTelemetry"]
```

## 2. Module Boundaries & Microservices Extraction Path

| Module | Package | Owned Tables | Public Contract |
| --- | --- | --- | --- |
| `shared` | `com.libraryos.shared` | `audit_logs`, `application_settings` | `ProblemDetailHandler`, `TenantContext`, `AuditService`, `MoneyUtils` |
| `iam` | `com.libraryos.iam` | `institutions`, `branches`, `users`, `roles`, `permissions`, `refresh_tokens`, `login_history`, `mfa_recovery_codes` | `AuthService`, `PermissionEvaluator`, `SessionService` |
| `membership` | `com.libraryos.membership` | `members`, `memberships`, `departments`, `courses`, `academic_years`, `reading_lists` | `MembershipService` |
| `catalog` | `com.libraryos.catalog` | `authors`, `publishers`, `categories`, `book_titles`, `book_editions`, `search_queries` | `CatalogQueryService`, `BarcodeQrService` |
| `inventory` | `com.libraryos.inventory` | `book_copies`, `copy_state_history`, `shelves`, `suppliers`, `purchase_orders`, `acquisitions`, `inventory_audits`, `book_transfers` | `InventoryLockService`, `CopyStateService` |
| `circulation` | `com.libraryos.circulation` | `loans`, `loan_renewals`, `borrowing_policies`, `holidays` | `CirculationService` |
| `reservation` | `com.libraryos.reservation` | `reservations`, `reservation_allocations` | `ReservationService` |
| `finance` | `com.libraryos.finance` | `fines`, `payments`, `payment_allocations`, `refunds` | `FineService`, `PaymentGatewayProvider` |
| `digital` | `com.libraryos.digital` | `digital_resources`, `resource_access_logs` | `DigitalResourceService` |
| `notification` | `com.libraryos.notification` | `notifications`, `notification_preferences`, `outbox_events` | `OutboxPublisher`, `NotificationDispatcher` |
| `analytics` | `com.libraryos.analytics` | Read-only SQL aggregates + AI adapter | `AnalyticsService`, `LibraryAssistantService` |

Because modules avoid cross-module JPA entity joins where possible and emit domain events via `outbox_events`, high-throughput modules (`notification`, `analytics`, `digital`) can be extracted into standalone services later without schema rewrite.

## 3. Twelve-Factor Alignment
1. **Codebase**: Single monorepo with `backend/`, `frontend/`, `infrastructure/`.
2. **Config**: Strictly environment-driven (`SPRING_DATASOURCE_*`, `LIBRARYOS_JWT_*`, `MINIO_*`); zero hardcoded prod secrets.
3. **Backing Services**: Postgres, Redis, MinIO, SMTP attached via env URLs.
4. **Stateless Processes**: JWT + Redis revocation store; uploaded files live in MinIO, never local container disk.
5. **Graceful Shutdown**: `server.shutdown=graceful` with `30s` timeout and Actuator readiness/liveness probes.
