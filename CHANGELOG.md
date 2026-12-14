# Changelog

All notable changes to **LibraryOS** are documented in this file using [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-14

### Added
- **Phase 1 & 2**: PRD, SRS, Personas, User Stories, Use Cases, Journey Maps, MoSCoW Matrix, Risk Assessment, RTM, DoR/DoD, DPDP Retention Policy, Tech Stack Rationale, System Architecture, ADRs, ER Diagram, Data Dictionary, Sequence Diagrams, UI Design System & Wireframes.
- **Phase 3–6 (Backend)**: Java 21 + Spring Boot 3.4 modular monolith (`com.libraryos.*`), Flyway migrations (`V1`–`V5`), Argon2id + HttpOnly JWT + Refresh Token Rotation + CSRF + TOTP MFA + RBAC, Catalog FTS/`pg_trgm` + CSV/Excel/MARC21 + ZXing Barcodes/QR/PDF Labels, 8-state Inventory machine + Transfers + Stock Audits + POs, MinIO Digital Library with Tika magic-byte validation, Concurrency-safe Circulation (`SELECT FOR UPDATE` + partial unique loan index), FIFO Reservations + expiry scheduler, `BigDecimal` INR Fines + Sandbox Payment Gateway + HMAC webhook idempotency, Outbox Notifications, Analytics + CSV/PDF reports, Feature-flagged Catalog Assistant, Dev-only `DemoDataSeeder`.
- **Phase 7 (Frontend)**: Next.js 15 App Router + TypeScript + Tailwind CSS + Recharts + TanStack Query + RHF + Zod + PWA across Public, Member, Librarian, and Admin portals (34 routes, light/dark themes, WCAG 2.2 AA primitives).
- **Phase 8–10 (Testing, DevOps & Docs)**: JUnit 5 + Mockito unit tests, PIT mutation config, Testcontainers PostgreSQL IT, Vitest + RTL + `vitest-axe`, Playwright + `@axe-core/playwright`, k6 load test script, STRIDE threat model, Dockerfiles, Dev/Prod Compose, Nginx, Prometheus + Grafana + Alerts, Backup/Restore/Deploy scripts, GitHub Actions CI/CD, User Manuals, API Postman collection, and Final Audit Report.
