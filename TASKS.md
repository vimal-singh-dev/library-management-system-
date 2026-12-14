# LibraryOS — Implementation Tasks (`TASKS.md`)

## Phases 1–10 (Core LibraryOS Sections 1–34)
- [x] Phase 1: Requirement Analysis, PRD, SRS, Personas, Risks, RTM, DoR/DoD
- [x] Phase 2: Architecture, ADRs, ER Diagram, Sequence Diagrams, UI Design System
- [x] Phase 3: Backend Core, Flyway V1–V5, IAM, Argon2id, HttpOnly JWT + Refresh Rotation, CSRF, TOTP MFA, RBAC
- [x] Phase 4: Catalog (Titles/Editions/Copies, FTS+trgm, CSV/Excel/MARC21, Barcodes/QR), Inventory (8-state machine, Transfers, Audits, POs), Digital Library (S3 signed URLs, Tika MIME check)
- [x] Phase 5: Circulation (`FOR UPDATE` locking, holiday-aware due dates), Reservations (FIFO + expiry), Fines & Payments (`BigDecimal` INR, Sandbox Gateway + HMAC webhook), Membership, Transactional Outbox Notifications
- [x] Phase 6: Analytics, CSV/PDF Reports, DPDP Controls, Feature-Flagged Catalog Assistant, Dev Demo Seeder
- [x] Phase 7: Next.js 15 Frontend (34 core routes + PWA)
- [x] Phase 8: Core Backend Unit (`36/36`), PIT Mutation (`426` mutants), Vitest + `vitest-axe`
- [x] Phase 9: Multi-stage Dockerfiles, Dev/Prod Compose, Nginx, Prometheus/Grafana/Alerts, Backup/Restore/Deploy scripts, GitHub Actions CI/CD
- [x] Phase 10: Manuals, API Postman Collection & Initial Reports

---

## Section 35: Visual Library Seating, Membership, Attendance & Fee Management (Ordered per `35.25`)
- [x] **35.25.0**: Freeze v1.0 specification & Section 36 control artifacts (`SPECIFICATION.md`, `REQUIREMENTS_TRACEABILITY.md`, `ARCHITECTURE_DECISIONS.md`)
- [x] **35.25.1**: Seating & membership requirements integrated into frozen spec & RTM
- [x] **35.25.2**: Database schema & Flyway migration (`V6__init_seating_and_study_space.sql` with `btree_gist` exclusions & 29 tables)
- [x] **35.25.3**: Floor plan editor backend APIs (`/buildings`, `/floors`, `/rooms`, `/floor-plans`, publish/versioning/restore)
- [x] **35.25.4**: Seat inventory management (`/seats`, `/seat-maintenance`, deletion protection against active memberships/allocations/reservations)
- [x] **35.25.5**: Visual member registration directly from floor plan (`/seat-memberships/register-and-assign`)
- [x] **35.25.6**: Shift management (`/shifts` including cross-midnight & full-day shifts + holiday exclusions)
- [x] **35.25.7**: Membership plan & pricing management (`/membership-plans`, pricing rules, snapshot pricing)
- [x] **35.25.8**: Seat allocation engine (`SELECT FOR UPDATE` + `btree_gist` overlap exclusion + recurring occurrence validation)
- [x] **35.25.9**: Visual management dashboard (React Konva 2D designer + live seating dashboard + keyboard-accessible table alternative)
- [x] **35.25.10**: Seat transfers & atomic two-member seat swaps (`/seats/transfer`, `/seats/swap`)
- [x] **35.25.11**: Membership billing & invoice engine (`/membership-invoices`)
- [x] **35.25.12**: Membership payment collection, partial payments, refunds & sandbox webhooks (`/membership-payments`)
- [x] **35.25.13**: Revocable QR membership card generation (CR80 PDF, PNG, A4 bulk PDF, verify endpoint)
- [x] **35.25.14**: Attendance management (QR/Barcode/Manual/Visitor check-in/out, corrections, duplicate prevention)
- [x] **35.25.15**: Automated fee deadline reminders (7/3/1/0/+1/+3/+7 day scheduler, dedup, stop-on-payment)
- [x] **35.25.16**: Seat reservations, auto-expiring holds & waiting lists (`/seat-reservations`)
- [x] **35.25.17**: Real-time WebSocket synchronization (STOMP `/ws`, branch-scoped authenticated topics + Nginx upgrade proxy)
- [x] **35.25.18**: Member-facing seating portal (`/member/seating`, privacy-filtered floor plan, QR cards, invoices, self-booking)
- [x] **35.25.19**: Seating occupancy & revenue analytics (`/analytics/occupancy`, `/analytics/membership-revenue`, CSV exports, Recharts BI)
- [x] **35.25.20**: Automated Section 35 unit tests (`14` JUnit tests + `3` Zustand store Vitest tests + Playwright E2E spec `seating-workflows.spec.ts`)
- [x] **35.25.21**: Live Docker + Nginx + RBAC + PII exclusion verification
- [ ] **35.25.22**: Full 1,000-VU k6 & Playwright Linux CI execution (scripts committed; full benchmark pending staging/CI runner)
- [x] **35.25.23**: Deployment updates (Nginx `/ws` WebSocket upgrade in dev/prod configs)
- [x] **35.25.24**: Section 36 Documentation & Reports (`TEST_REPORT.md`, `SECURITY_REPORT.md`, `PERFORMANCE_REPORT.md`, `DEPLOYMENT_GUIDE.md`)
- [x] **35.25.25**: Final Sections 1–36 quality audit & GitHub push
