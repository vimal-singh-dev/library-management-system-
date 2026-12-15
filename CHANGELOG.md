# Changelog

All notable changes to **LibraryOS** are documented in this file using [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.0.2] - 2026-12-15

### Fixed
- **CI/CD & Testcontainers Compatibility**: Added `backend/src/test/resources/docker-java.properties` (`api.version=1.44`) so Testcontainers `1.20.6` negotiates cleanly with Docker Engine `29+` in GitHub Actions `ubuntu-latest` and local Docker.
- **Deterministic Demo Seeding Order**: Annotated `DemoDataSeeder` with `@Order(1)` so institution/branch/user seed data is always created before `@Order(2) SeatingDemoSeeder` on clean databases.
- **Catalog Search Ranking & IT Assertions**: Ranked `BookTitleRepository.searchCatalog` matches by title substring + `ts_rank` + `similarity` (`GROUP BY bt.id`) instead of insertion order (`created_at DESC`), and verified both CSRF (`403` without token) and auth (`401` with `.with(csrf())`) in `LibraryOsIntegrationIT`.
- **GitHub Actions `e2e-smoke` & Security Jobs**: Configured `fetch-depth: 0` for Gitleaks, uploaded `trivy-backend.sarif`, enforced strict Nginx readiness polling (`http://localhost/actuator/health` & `/login`), and passed `BASE_URL=http://localhost` to Playwright (`--workers=1`).

## [1.0.1] - 2026-12-14

### Fixed & Verified Live
- **Docker Compose Object Storage & Healthchecks**: Switched Compose S3 service to `chrislusf/seaweedfs:latest` (`server -s3 -s3.port=9000`) replacing unpullable MinIO tags, added `backend/.dockerignore` and `frontend/.dockerignore`, and pinned `127.0.0.1` in Alpine container healthchecks.
- **Hibernate & JPA Runtime Fixes**: Fixed `BookEdition.marc21Raw`, `DigitalResource.checksumSha256`, and `FloorPlanObjectRepository.findByFloorPlanVersionIdOrderByZIndexAsc` JPQL mapping so Flyway `V1`–`V6` and Hibernate `ddl-auto: validate` boot cleanly.
- **Frontend Runtime & E2E Fixes**: Pinned `react-konva@19.2.7` for Next.js 15's bundled React `19.2` runtime, fixed `/api/v1` API prefixes across all 6 Section 35 seating/attendance/analytics pages, fixed `PublicNavbar` nested link-button accessibility roles, and wired hero catalog search submission (`action="/catalog"`).
- **Live End-to-End Verification**: Verified 9-container Compose stack up, Prometheus scraping, PostgreSQL backup/restore drill (`5` `book_titles`), `50/50` backend unit tests, `8/8` Vitest + `vitest-axe` tests, and `6/6` Playwright Chromium E2E + `@axe-core/playwright` workflows via Nginx (`http://localhost`).

## [1.0.0] - 2026-12-14

### Added
- **Phase 1 & 2**: PRD, SRS, Personas, User Stories, Use Cases, Journey Maps, MoSCoW Matrix, Risk Assessment, RTM, DoR/DoD, DPDP Retention Policy, Tech Stack Rationale, System Architecture, ADRs, ER Diagram, Data Dictionary, Sequence Diagrams, UI Design System & Wireframes.
- **Phase 3–6 (Backend)**: Java 21 + Spring Boot 3.4 modular monolith (`com.libraryos.*`), Flyway migrations (`V1`–`V5`), Argon2id + HttpOnly JWT + Refresh Token Rotation + CSRF + TOTP MFA + RBAC, Catalog FTS/`pg_trgm` + CSV/Excel/MARC21 + ZXing Barcodes/QR/PDF Labels, 8-state Inventory machine + Transfers + Stock Audits + POs, MinIO Digital Library with Tika magic-byte validation, Concurrency-safe Circulation (`SELECT FOR UPDATE` + partial unique loan index), FIFO Reservations + expiry scheduler, `BigDecimal` INR Fines + Sandbox Payment Gateway + HMAC webhook idempotency, Outbox Notifications, Analytics + CSV/PDF reports, Feature-flagged Catalog Assistant, Dev-only `DemoDataSeeder`.
- **Phase 7 (Frontend)**: Next.js 15 App Router + TypeScript + Tailwind CSS + Recharts + TanStack Query + RHF + Zod + PWA across Public, Member, Librarian, and Admin portals (40 routes, light/dark themes, WCAG 2.2 AA primitives).
- **Phase 8–10 (Testing, DevOps & Docs)**: JUnit 5 + Mockito unit tests, PIT mutation config, Testcontainers PostgreSQL IT, Vitest + RTL + `vitest-axe`, Playwright + `@axe-core/playwright`, k6 load test scripts, STRIDE threat model, Dockerfiles, Dev/Prod Compose, Nginx, Prometheus + Grafana + Alerts, Backup/Restore/Deploy scripts, GitHub Actions CI/CD, User Manuals, API Postman collection, and Section 36 Quality Reports.
- **Section 35 (Visual Library Seating, Membership, Attendance & Fee Management)**:
  - Flyway `V6__init_seating_and_study_space.sql` with `btree_gist` exclusion constraints (`excl_seat_no_overlapping_bookings`), partial unique active check-in index (`uq_active_attendance_per_member`), 29 normalized seating/plan/billing/card/attendance/reminder/locker/document tables, and granular RBAC permissions (`FLOOR_PLAN_DESIGN`, `SEAT_MANAGE`, `ATTENDANCE_MANAGE`, `MEMBERSHIP_BILLING`).
  - Backend `com.libraryos.seating` module + `SeatingDemoSeeder` (`@Order(2)`) + authenticated branch-scoped STOMP WebSocket `/ws` publisher.
  - Frontend React Konva 2D Floor Plan Designer (`/librarian/seating/designer`) powered by Zustand (19 furniture/infrastructure objects, undo/redo, copy/paste, snap-to-grid, bulk grid generator, version restore/publish), Live Seating Dashboard (`/librarian/seating` + keyboard-accessible grid alternative), QR Attendance Kiosk (`/librarian/attendance`), Member Privacy-Safe Seating Portal (`/member/seating`), and Admin Study Plans & Revenue BI (`/admin/seating-plans`, `/admin/seating-analytics`).
