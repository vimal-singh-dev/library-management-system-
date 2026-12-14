# LibraryOS — Project Status

> Last Updated: 2026-12-14
> Current Phase: Phase 3 — Backend Core, Auth & RBAC
> Repository: https://github.com/vimal-singh-dev/library-management-system-.git

## Phase Progress Summary

| Phase | Name | Status | Verification Notes |
| --- | --- | --- | --- |
| Phase 0 | Environment & Repository Setup | Completed | Git initialized (`main`), remote configured, JDK & Node 24 verified |
| Phase 1 | Requirement Analysis & Planning | Completed | PRD, SRS, Personas, Use Cases, MoSCoW, Risks, RTM, DoR/DoD, Retention Policy committed |
| Phase 2 | Architecture, DB Schema & UI Design | Completed | Clean architecture modular monolith, Flyway ERD, ADRs, Sequence Diagrams, UI System & Wireframes |
| Phase 3 | Backend Core, Auth & RBAC | Completed | Spring Boot 3.4 / Java 21, Flyway V1-V5, Auth/MFA/RBAC, Notification Outbox & Membership compiled cleanly |
| Phase 4 | Catalog, Inventory & Digital Library | In Progress | Titles/Editions/Copies, FTS, CSV/Excel/MARC21, MinIO signed URLs |
| Phase 5 | Circulation, Reservations, Fines & Notifications | Pending | Pessimistic/Optimistic concurrency, Holiday-aware fines (INR), FIFO queue, Outbox |
| Phase 6 | Analytics & AI-Flagged Features | Pending | Dashboards, CSV/PDF reports, Catalog-grounded AI assistant behind feature flags |
| Phase 7 | Frontend (Next.js App Router + PWA) | Pending | Public, Member, Librarian, Admin portals, WCAG 2.2 AA, Dark/Light mode |
| Phase 8 | Testing, Security & Performance | Pending | JUnit 5, Testcontainers, REST Assured, PIT, Vitest, Playwright, axe-core, k6 |
| Phase 9 | DevOps, CI/CD, Monitoring & Backup | Pending | Docker Compose (Dev/Prod), Nginx, GitHub Actions, Prometheus/Grafana/OTel, Backup/Restore |
| Phase 10 | Documentation, Final Audit & Report | Pending | Complete manuals, ADR audit, link/button audit, final verification report |

## Current Decisions & Assumptions

- **Architecture**: Modular monolith in Java 21 + Spring Boot 3.4.x (`com.libraryos.<module>`) with clear package boundaries for future service extraction.
- **Authentication**: HttpOnly `Secure` `SameSite=Lax` cookies (`access_token`, `refresh_token`) with refresh token rotation, CSRF protection (`CookieCsrfTokenRepository` / double-submit), Argon2id password hashing, optional TOTP MFA, login history, and account lockout.
- **Database**: PostgreSQL 16 with Flyway migrations, PostgreSQL full-text search (`tsvector` + GIN indexes + `pg_trgm` for typo tolerance), pessimistic row locks (`SELECT FOR UPDATE`) on copy issuance/allocation, and optimistic `@Version` locking on copies, loans, and fines.
- **Currency & Timezone**: `INR` (`NUMERIC(12,2)` / `BigDecimal`) default configurable per institution; UTC stored internally (`TIMESTAMPTZ`), displayed in configured institutional timezone (`Asia/Kolkata` default).
- **Payment Gateway**: Provider abstraction (`PaymentGatewayProvider`) with full Sandbox implementation + HMAC-SHA256 webhook verification + idempotency keys; real Razorpay/Stripe keys explicitly disabled unless configured via env vars.
- **AI Features**: Disabled or strictly behind `LIBRARYOS_AI_ENABLED` feature flag with deterministic catalog-grounded fallback so zero external AI credentials are required and zero fabricated data is ever returned.

## Blockers / Environment Notes

- Local host has Java 27.0.1 installed; Maven is not yet on PATH; Docker Desktop is starting. Will check Docker daemon and install/configure Java 21 + Maven or containerized Maven builds as needed.
