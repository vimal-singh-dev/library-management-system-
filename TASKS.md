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
- [x] Initialize Maven Spring Boot 3.4 (Java 21) modular monolith in `backend/`
- [x] Create Flyway migrations (`V1__init_iam_and_tenancy.sql` through `V5__notification_templates.sql`)
- [x] Implement Multi-tenancy (Institution/Branch scoping) & Global Exception Handling (RFC 9457 Problem Details)
- [x] Implement Auth module (Argon2id, HttpOnly JWT + Refresh Rotation, CSRF, Lockout, Email Verification, Password Reset, TOTP MFA, Session Management, Login History)
- [x] Implement Granular RBAC & `@PreAuthorize` + Branch-level isolation

## Phase 4: Catalog, Inventory & Digital Library
- [x] Implement Authors, Publishers, Categories, Book Titles, Book Editions, Book Copies (unique accession numbers)
- [x] Implement PostgreSQL FTS + `pg_trgm` fuzzy search, autocomplete, recent/popular search tracking, related books
- [x] Implement Barcode (Code128) & QR code generation, CSV/Excel bulk import/export with preview & duplicate detection, MARC21 export
- [x] Implement Inventory management (8 copy states with transition state machine, transfers, stock audits, suppliers, purchase orders, acquisitions)
- [x] Implement Digital Library (MinIO S3 signed URLs, magic-byte MIME validation, access permissions, download logs)

## Phase 5: Circulation, Reservations, Fines, Payments & Notifications
- [x] Implement Borrowing Policies, Holidays & Closure Calendars
- [x] Implement Circulation (Atomic Issue, Return, Renewal with pessimistic + optimistic locking, condition logging, receipts)
- [x] Implement Reservations (FIFO queue, priority rules, atomic allocation, expiry scheduler)
- [x] Implement Fines & Payments (`BigDecimal` INR, holiday-aware fines, cap, waivers with approval, partial/full payments, refunds, Sandbox Gateway + HMAC webhook idempotency)
- [x] Implement Membership Management (Registration, approval, expiry, suspension, QR digital card, departments/courses/academic years, bulk student import)
- [x] Implement Notification System (Transactional Outbox, Email/In-App, templates, user preferences, retry + DLQ)

## Phase 6: Analytics, Reports & Optional AI Features
- [x] Implement Analytics & Reporting (Inventory, circulation, financial, branch trends, CSV/PDF exports)
- [x] Implement Audit Logs & System Settings (DPDP export/deletion request workflow)
- [x] Implement Feature-Flagged P2 Features (Catalog-grounded AI assistant with deterministic fallback, recommendations, RFID HAL interface)

## Phase 7: Frontend (Next.js + TypeScript + Tailwind + shadcn/ui + PWA)
- [x] Initialize Next.js App Router + Tailwind + TanStack Query + RHF + Zod + PWA manifest/SW
- [x] Build Public Pages (Landing, Public Catalog, Book Details, Login, Register, Verify Email, Forgot Password, Library Info, Help & FAQ)
- [x] Build Member Portal (Dashboard, Loans, Reservations, Digital Library, Fines/Payments, Reading Lists, Notifications, Digital QR Card, Catalog Assistant, Profile & MFA/DPDP)
- [x] Build Librarian Workspace (Circulation Desk, Books & Bulk Import/Export, Inventory & Stock Audits, Members, Reservations, Loans, Fine Collection)
- [x] Build Admin Console (Analytics Dashboard with Recharts, Users & Roles, Branches/Policies/Holidays, Acquisitions/POs/Digital Upload, Audit Logs, System Health & Broadcasts)

## Phase 8: Comprehensive Testing, Security & Performance
- [x] Backend Unit Tests (`36/36` passing, JaCoCo report generated)
- [x] Backend PIT Mutation Testing (`426` mutations executed)
- [x] Backend Testcontainers Integration Suite (`LibraryOsIntegrationIT.java` written — pending Docker daemon)
- [x] Frontend Unit/Component & WCAG Accessibility Tests (`Vitest + RTL + vitest-axe` `5/5` passing)
- [x] E2E Playwright + `@axe-core/playwright` Suite (`tests/e2e/library-workflows.spec.ts` written — pending live stack)
- [x] k6 Performance Scripts & STRIDE Threat Model (`tests/performance/`, `docs/security/01-stride-threat-model.md`)

## Phase 9: DevOps, CI/CD, Monitoring & Backup
- [x] Dockerfiles (multi-stage, non-root) & `docker-compose.yml` / `docker-compose.prod.yml`
- [x] Nginx reverse proxy with security headers, CSP, rate limiting, TLS readiness
- [x] Prometheus, Grafana dashboards & Alerting rules
- [x] Backup & Restore scripts (`scripts/backup/`, `scripts/restore/`, `scripts/deployment/`)
- [x] GitHub Actions CI/CD workflow (`.github/workflows/ci-cd.yml`)

## Phase 10: Documentation, Audit & Final Report
- [x] User Manuals (Admin, Librarian, Member), API Docs & Postman Collection
- [x] Installation, Backup/DR, Incident Response & Maintenance Guides
- [x] Test Cases, Coverage/Security/Performance Report & Final Project Report
- [x] Secret/Placeholder Audit & Final GitHub Push
