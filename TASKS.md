# LibraryOS — Implementation Tasks (`TASKS.md`)

## Phase 1: Requirement Analysis & Foundation
- [x] Initialize Git repository & configure GitHub remote
- [x] Write Product Requirements Document (`docs/requirements/01-product-requirements-document.md`)
- [x] Write Software Requirements Specification (`docs/requirements/02-software-requirements-specification.md`)
- [x] Write User Personas, User Stories, Use Case Diagrams & Journey Maps (`docs/requirements/03-personas-and-user-journeys.md`)
- [x] Write Risk Matrix, RTM, Milestones, DoR/DoD & Retention Policy (`docs/requirements/04-risk-traceability-and-dod.md`)
- [x] Document Tech Stack & Dependency Rationale (`docs/architecture/00-tech-stack-rationale.md`)
- [x] Create root `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CHANGELOG.md`

## Phase 2: Architecture, Database Design & UI Design System
- [x] Architecture Documentation & C4/Module Mermaid Diagrams (`docs/architecture/01-system-architecture.md`)
- [x] Architecture Decision Records (`docs/architecture/adr/`)
- [x] ER Diagram & Data Dictionary (`docs/architecture/02-database-er-diagram.md`, `03-data-dictionary.md`)
- [x] Sequence Diagrams (`docs/architecture/04-sequence-diagrams.md`)
- [x] UI/UX Design System, Tokens, Wireframes & Component Spec (`docs/design/01-ui-design-system.md`, `02-wireframes.md`)

## Phase 3: Backend Core, Database Migrations, Auth & RBAC
- [ ] Initialize Maven Spring Boot 3.4 (Java 21) modular monolith in `backend/`
- [ ] Create Flyway migrations (`V1__init_core_iam.sql` through `V5__seed_demo_data.sql` / dev-only seed)
- [ ] Implement Multi-tenancy (Institution/Branch scoping) & Global Exception Handling (RFC 9457 Problem Details)
- [ ] Implement Auth module (Argon2id, HttpOnly JWT + Refresh Rotation, CSRF, Lockout, Email Verification, Password Reset, TOTP MFA, Session Management, Login History)
- [ ] Implement Granular RBAC & `@PreAuthorize` + Branch-level isolation

## Phase 4: Catalog, Inventory & Digital Library
- [ ] Implement Authors, Publishers, Categories, Book Titles, Book Editions, Book Copies (unique accession numbers)
- [ ] Implement PostgreSQL FTS + `pg_trgm` fuzzy search, autocomplete, recent/popular search tracking, related books
- [ ] Implement Barcode (Code128) & QR code generation, CSV/Excel bulk import/export with preview & duplicate detection, MARC21 export/import
- [ ] Implement Inventory management (8 copy states with transition state machine, transfers, stock audits, suppliers, purchase requests/orders, donations)
- [ ] Implement Digital Library (MinIO S3 signed URLs, magic-byte MIME validation, access permissions, download logs)

## Phase 5: Circulation, Reservations, Fines, Payments & Notifications
- [ ] Implement Borrowing Policies, Holidays & Closure Calendars
- [ ] Implement Circulation (Atomic Issue, Return, Renewal with pessimistic + optimistic locking, condition logging, receipts)
- [ ] Implement Reservations (FIFO queue, priority rules, atomic allocation, expiry scheduler)
- [ ] Implement Fines & Payments (`BigDecimal` INR, holiday-aware fines, cap, waivers with approval, partial/full payments, refunds, Sandbox Gateway + HMAC webhook idempotency)
- [ ] Implement Membership Management (Registration, approval, expiry, suspension, QR digital card, departments/courses/academic years, bulk student import)
- [ ] Implement Notification System (Transactional Outbox, Email/In-App, templates, preferences, retry + DLQ)

## Phase 6: Analytics, Reports & Optional AI Features
- [ ] Implement Analytics & Reporting (Inventory, circulation, financial, DORA/KPI, branch trends, CSV/Excel/PDF exports)
- [ ] Implement Audit Logs & System Settings (DPDP export/deletion request workflow)
- [ ] Implement Feature-Flagged P2 Features (Catalog-grounded AI assistant with deterministic fallback, recommendations, RFID HAL interface)

## Phase 7: Frontend (Next.js + TypeScript + Tailwind + shadcn/ui + PWA)
- [ ] Initialize Next.js App Router + Tailwind + shadcn/ui + TanStack Query + RHF + Zod + PWA manifest/SW
- [ ] Build Public Pages (Landing, Public Catalog, Book Details, Login, Register, Forgot Password, Library Info, FAQ)
- [ ] Build Member Portal (Dashboard, Catalog, Loans, History, Reservations, Digital Library, Fines/Payments, Reading Lists, Notifications, Profile, Digital Card, Settings)
- [ ] Build Librarian Workspace (Dashboard, Issue/Return Desk, Barcode/QR Scanner, Book/Copy Management, Inventory/Transfers/Audits, Members, Reservations, Overdue, Fine Collection, Reports)
- [ ] Build Admin Console (Analytics, Users, Roles/Permissions, Branches, Policies/Holidays, Acquisitions, Audit Logs, Notifications, Integrations, Backups, System Health, Settings)

## Phase 8: Comprehensive Testing, Security & Performance
- [ ] Backend Unit Tests (85%+ line, 75%+ branch, 90%+ circulation/fine rules)
- [ ] Backend Integration & API Tests (Testcontainers PostgreSQL + Redis + MinIO, REST Assured)
- [ ] Backend PIT Mutation Testing (critical business rules)
- [ ] Frontend Unit/Component Tests (Vitest + RTL + axe-core)
- [ ] E2E Tests (Playwright across workflows & viewports)
- [ ] Security Testing (STRIDE threat model, dependency/secret/ZAP/Trivy scans)
- [ ] Performance Testing (k6 scripts & benchmark execution against seeded dataset)

## Phase 9: DevOps, CI/CD, Monitoring & Backup
- [ ] Dockerfiles (multi-stage, non-root) & `docker-compose.yml` / `docker-compose.prod.yml`
- [ ] Nginx reverse proxy with security headers, CSP, rate limiting, TLS readiness
- [ ] Prometheus, Grafana dashboards, OpenTelemetry & Alerting rules
- [ ] Backup & Restore scripts + automated restore verification drill
- [ ] GitHub Actions CI/CD workflows (lint, test, coverage, SCA, Trivy, SBOM, build, deploy gates)

## Phase 10: Documentation, Audit & Final Report
- [ ] User Manuals (Admin, Librarian, Member), API Docs & Postman/OpenAPI Collection
- [ ] Testing, Coverage, Security, Performance & Known Limitations Reports
- [ ] Full Repository Audit & Final Verification Report
