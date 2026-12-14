# LibraryOS — Product Requirements Document (PRD)

- **Document ID**: `PRD-LIBRARYOS-001`
- **Version**: `1.0.0`
- **Status**: Approved for Execution
- **Product Name**: **LibraryOS**
- **Target Sectors**: Universities, Colleges, Schools, Public Libraries, Private Research & Corporate Institutions

---

## 1. Executive Summary & Vision

**LibraryOS** is an enterprise-grade, multi-branch, multi-institution Library Management System built on a modular monolith architecture. It replaces fragmented legacy library tools and naive CRUD spreadsheets with a secure, auditable, concurrency-safe platform covering the complete lifecycle of physical and digital collections, circulation, reservations, financial ledgers, acquisitions, membership cards, notifications, analytics, and optional feature-flagged AI discovery.

### Core Objectives
1. **Zero Inventory & Financial Corruption**: Guarantee single-copy exclusivity via database constraints, pessimistic locking, and immutable financial/circulation audit trails.
2. **Multi-Institution & Multi-Branch Isolation**: Strict tenant and branch boundary enforcement across every API and UI surface.
3. **Enterprise Security & Privacy**: Cookie-based HttpOnly JWT sessions with refresh rotation, CSRF protection, Argon2id hashing, optional TOTP MFA, and Indian DPDP Act-aligned data retention and export controls.
4. **Accessible Modern UX**: WCAG 2.2 AA compliant Next.js + shadcn/ui web application with PWA support, responsive from 320px mobile to desktop workstations, and barcode/QR scanner readiness.
5. **Production Observability & Recoverability**: Prometheus, Grafana, OpenTelemetry, automated encrypted backups, and tested restore procedures.

---

## 2. Feature Classification & Priority Matrix (MoSCoW + P0/P1/P2)

Every capability is assigned a delivery tier (**P0**: Essential Core, **P1**: Advanced Operations, **P2**: Optional Integrations & AI) and a **MoSCoW** priority (**Must**, **Should**, **Could**, **Won't (this release)**).

> **Execution Rule**: All **P0** features are implemented, integrated, and verified before moving to **P1** and **P2**.

| Feature ID | Feature Area | Description | Tier | MoSCoW | Target Phase |
| --- | --- | --- | --- | --- | --- |
| `FEAT-01` | Identity & Auth | Login, registration, email verification, password reset/change, Argon2id, HttpOnly cookies, CSRF, lockout, refresh rotation, session revocation | P0 | Must | Phase 3 |
| `FEAT-02` | RBAC & Multi-Branch | 6 roles (Super Admin, Library Admin, Librarian, Student/Member, Faculty, Guest), granular permissions, branch/institution scoping | P0 | Must | Phase 3 |
| `FEAT-03` | Catalog (Titles/Editions/Copies) | Separate `book_titles`, `book_editions`, `book_copies` with unique accession numbers, ISBN-10/13, Dewey/custom classification, cover uploads | P0 | Must | Phase 4 |
| `FEAT-04` | Inventory State Machine | 8 copy states (`AVAILABLE`, `RESERVED`, `ISSUED`, `IN_TRANSIT`, `LOST`, `DAMAGED`, `UNDER_REPAIR`, `WITHDRAWN`), state history | P0 | Must | Phase 4 |
| `FEAT-05` | Search & Discovery | PostgreSQL FTS (`tsvector` + GIN), `pg_trgm` typo tolerance, filters (branch, availability, language, year, category), sorting, pagination | P0 | Must | Phase 4 |
| `FEAT-06` | Circulation Desk | Atomic issue, return, renewal with eligibility, branch policy, borrowing limits, holidays, due-date calculation, receipt generation | P0 | Must | Phase 5 |
| `FEAT-07` | Reservations & Waitlist | FIFO queue + configurable priority, atomic allocation on return, expiry job releasing copies, queue position & notifications | P0 | Must | Phase 5 |
| `FEAT-08` | Fines & Payments | Holiday-aware daily fines (`BigDecimal` INR), max cap, lost/damaged charges, partial/full payment, waivers with approval, refunds, Sandbox Gateway + HMAC webhook | P0 | Must | Phase 5 |
| `FEAT-09` | Membership Management | Student/Faculty registration, approval, renewal, expiry, suspension, QR digital membership card, departments/courses | P0 | Must | Phase 5 |
| `FEAT-10` | Notifications | Transactional outbox, in-app + email notifications, templates, user preferences, retry + dead-letter handling | P0 | Must | Phase 5 |
| `FEAT-11` | Digital Library | Authorized PDF/ebook/paper access via MinIO signed URLs, magic-byte validation, expiration, download logs | P0 | Must | Phase 4 |
| `FEAT-12` | Role Portals (UI) | Public, Member, Librarian, and Admin portals in Next.js + TypeScript + Tailwind + shadcn/ui + PWA | P0 | Must | Phase 7 |
| `FEAT-13` | Analytics & Reports | KPIs, trends, branch performance, most/least borrowed, CSV/Excel/PDF exports | P1 | Should | Phase 6 |
| `FEAT-14` | Bulk Ops & Labels | CSV/Excel book & member import with preview & duplicate detection, Code128 barcode & QR printable labels, MARC21 export/import | P1 | Should | Phase 4 |
| `FEAT-15` | Acquisitions & Transfers | Suppliers, purchase requests/orders, donations, inter-branch transfers, stock verification audits | P1 | Should | Phase 4 |
| `FEAT-16` | MFA, Login History & DPDP | TOTP MFA, login history, suspicious login alerts, personal data export & deletion request workflow | P1 | Should | Phase 3 / 6 |
| `FEAT-17` | OAuth / SSO & External ISBN | Optional Google/Microsoft OAuth & institutional OIDC SSO, OpenLibrary/Google Books ISBN metadata lookup with circuit-breaker fallback | P1 | Could | Phase 3 / 4 |
| `FEAT-18` | AI & Recommendations | Content/popularity recommendations, natural language catalog search, catalog-grounded AI assistant (feature-flagged, deterministic fallback) | P2 | Could | Phase 6 |
| `FEAT-19` | Hardware & i18n | RFID Hardware Abstraction Layer (`RfidDeviceAdapter`), self-service kiosk mode, multilingual UI strings (EN/HI toggle) | P2 | Could | Phase 6 / 7 |
| `FEAT-20` | Z39.50 / SRU / OpenSearch | Optional OpenSearch index sync adapter & SRU metadata client behind feature flags | P2 | Won't (default off) | Future / Adapter |

---

## 3. Product Milestones & Development Roadmap

```mermaid
flowchart LR
    M1["M1: Requirements & Architecture"] --> M2["M2: Core Backend, Auth & Catalog"]
    M2 --> M3["M3: Circulation, Fines & Notifications"]
    M3 --> M4["M4: Analytics, AI Flags & Full UI"]
    M4 --> M5["M5: Verification, Security & Perf"]
    M5 --> M6["M6: Docker, CI/CD, Observability & Docs"]
```

| Milestone | Scope | Exit Gate |
| --- | --- | --- |
| **M1** | Phase 1 & Phase 2 Docs, ERD, UI System, ADRs | Signed-off PRD, SRS, ERD, API contract, Design tokens |
| **M2** | Spring Boot skeleton, Flyway V1–V5, Auth, RBAC, Catalog, Inventory, Digital Library | Compilation + Auth & Catalog integration tests passing |
| **M3** | Circulation, Reservations, Fines, Sandbox Payment, Membership, Outbox Notifications | Concurrency & financial unit/integration tests passing |
| **M4** | Analytics, Reports, Bulk Import/Export, MARC21, AI Feature Flag, Complete Next.js Portals | All P0/P1 screens wired to live backend endpoints |
| **M5** | Full Test Pyramid (JUnit, Testcontainers, PIT, Vitest, Playwright, axe-core, k6, ZAP/Trivy) | Coverage & quality gates verified with actual tool logs |
| **M6** | Docker Compose (Dev/Prod), Nginx, Prometheus/Grafana, Backup/Restore Drill, CI/CD, Manuals | `docker compose up --build` healthy + restore verified |

---

## 4. Success Metrics & KPIs

- **Data Integrity**: `0` duplicate active loans per copy; `0` negative balances or duplicate payment allocations.
- **Performance Targets (k6)**: Read API P95 `< 300ms`, Write API P95 `< 500ms`, Search P95 `< 1000ms`, Server Error Rate `< 0.5%`.
- **Accessibility**: `0` critical/serious `axe-core` WCAG 2.2 AA violations across all core pages.
- **Test Coverage Targets**: Backend line coverage `>= 85%`, branch `>= 75%`, circulation/fine logic `>= 90%`; Frontend core logic `>= 80%`.
- **Availability & Recovery**: Target `99.9%` monthly availability; RPO `15 min` (WAL archiving), RTO `2 hours` verified via restore drill.
