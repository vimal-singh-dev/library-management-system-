# LibraryOS v1.0 — Test Execution & Coverage Report (`TEST_REPORT.md`)

> Specification Baseline: v1.0.0 Frozen (Sections 1–36)  
> Last Updated: 2026-12-14  
> Policy: All reported results reflect actual observed command executions only; unexecuted suites are explicitly marked.

---

## 1. Executed & Verified Suites

### 1.1 Backend Unit Tests (JUnit 5 + Mockito + JaCoCo)
- Command: `mvn clean test jacoco:report`
- Result: **50 tests run, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`)
- Breakdown:
  - Core LibraryOS (Sections 1–34): `36` passing (`LibraryAssistantServiceTest` 1, `BarcodeAndDigitalSecurityTest` 3, `CirculationServiceUnitTest` 9, `DueDateCalculatorTest` 3, `FinanceServiceUnitTest` 4, `FineCalculationEngineTest` 3, `SandboxPaymentGatewayProviderTest` 1, `AuthSecurityUnitTest` 2, `AuthServiceUnitTest` 3, `CopyStateMachineTest` 4, `ReservationServiceUnitTest` 3)
  - Section 35 Seating & Study-Space: `14` passing (`AttendanceAndReservationUnitTest` 3, `FloorPlanServiceUnitTest` 3, `SeatAllocationEngineUnitTest` 3, `StudyBillingAndCardUnitTest` 5)
- JaCoCo Coverage (`275` analyzed classes, combined unit + Testcontainers IT):
  - Overall Line Coverage: **3,392 / 8,002 (`42.39%`)** (unit-only baseline was `23.36%`)
  - Overall Branch Coverage: **411 / 1,839 (`22.35%`)** (unit-only baseline was `18.00%`)
  - Critical Unit Engines: `DueDateCalculator` (`100%`), `PasswordPolicyValidator` (`100%`), `CopyStateMachine` (`93.75%`), `FineCalculationEngine` (`91.67%`), `SeatAllocationEngine` (`62.31%` unit-only).

### 1.2 Backend Mutation Testing (PIT)
- Command (run on pre-Section 35 30-test baseline): `mvn test-compile org.pitest:pitest-maven:mutationCoverage`
- Result: `426` mutations generated, `87` killed (`20%` overall; `55%` test strength on covered lines). *Note: PIT was not re-run after adding the 14 Section 35 unit tests.*

### 1.3 Frontend Static Analysis, Unit & Accessibility Tests (TypeScript + ESLint + Vitest + `vitest-axe`)
- Commands: `npm run typecheck`, `npm run lint`, `npm test`, `npm run build`
- `tsc --noEmit`: **0 errors**
- `next lint`: **No ESLint warnings or errors**
- `vitest run`: **3 test files passed (3), 8/8 tests passed** (`floorPlanStore.test.ts` 3, `utils.test.ts` 3, `accessibility.test.tsx` 2 with `vitest-axe`)
- `next build`: **40/40 Next.js App Router pages compiled cleanly** (including `/librarian/seating`, `/librarian/seating/designer`, `/librarian/attendance`, `/member/seating`, `/admin/seating-plans`, `/admin/seating-analytics`).

### 1.4 Live Docker Compose Integration & Smoke Verification
- Environment: 9-container stack (`libraryos-postgres` 16.6 with `V1`–`V6` migrated, `libraryos-redis` 7.4, `libraryos-s3` SeaweedFS, `libraryos-mailpit`, `libraryos-backend`, `libraryos-frontend`, `libraryos-nginx`, `libraryos-prometheus`, `libraryos-grafana`).
- Verified live HTTP responses via Nginx (`http://localhost`):
  - `GET /actuator/health` -> `{"status":"UP",...}` (`BackendReady=True`)
  - `POST /api/v1/auth/login` -> `200 OK` (librarian & student)
  - `GET /api/v1/buildings` -> `1` seeded building (`North Study Complex`)
  - `GET /api/v1/seats?branchId=...` -> `24` live seats (`A01`–`A18`, `C01`–`C06`)
  - `GET /api/v1/analytics/occupancy` -> `total=24, assigned=2, occupied=1`
  - `GET /api/v1/analytics/membership-revenue` -> `actual=1970.00, invoiced=3132.00`
  - `POST /api/v1/membership-cards/verify?qrToken=SEATQR-DEMO-A01-AARAV` -> `member=Aarav Patel, seat=A01`
  - `GET /api/v1/membership-cards/{id}/pdf` -> `200 OK` (`1,947` bytes CR80 PDF)
  - `GET /api/v1/seats/availability` (as student) -> Privacy verified (`C01.memberName == null`, `status=EXPIRING_SOON`)
  - `GET /librarian/seating` -> `200 OK`
  - Prometheus `http://localhost:9090/api/v1/targets` -> `libraryos-backend` `"health": "up"`; Grafana `http://localhost:3001/api/health` -> `"database": "ok"`; Mailpit `http://localhost:8025/api/v1/info` -> `200 OK`; SeaweedFS S3 cluster `http://localhost:9333/cluster/status` -> `IsLeader: true`.
  - Live PostgreSQL backup & restore drill (`pg_dump` -> restored to scratch `libraryos_restore_drill` -> verified `5` seeded `book_titles` -> dropped scratch DB).

### 1.5 Playwright End-to-End & WCAG 2.2 AA Browser Audit
- Command: `npx playwright test --project=chromium --workers=1` (`BASE_URL=http://localhost`, Nginx reverse proxy)
- Result: **6 passed, 0 failed** (`23.7s`):
  1. `library-workflows.spec.ts:5` — Public landing, `@axe-core/playwright` WCAG 2.2 AA scan (`0` critical/serious violations), catalog search, book copy availability (`5.3s`).
  2. `library-workflows.spec.ts:21` — Student login, loans dashboard, sandbox fine payment (`Sandbox payment settled`), digital QR membership card (`2.5s`).
  3. `library-workflows.spec.ts:42` — Admin login, analytics KPIs (`Catalog Titles / Copies`), Librarian circulation desk (`Issue Book`) (`1.9s`).
  4. `seating-workflows.spec.ts:5` — Librarian live 2D floor plan, `Accessible Grid` keyboard-accessible toggle (`A01` visible), `@axe-core/playwright` scan (`0` critical/serious violations), QR reception attendance kiosk, Konva 2D floor plan designer (`6.3s`).
  5. `seating-workflows.spec.ts:31` — Member study seat portal (`/member/seating`), assigned seat, Digital QR study pass (`Study membership QR code`), privacy-safe 2D floor map (`2.1s`).
  6. `seating-workflows.spec.ts:43` — Admin configurable study shifts, membership plans & Seating Occupancy/Revenue BI (`2.1s`).
- *Note*: Only `chromium` project executed locally (`firefox`, `webkit`, and `mobile-chrome` remain configured for CI).

### 1.6 Backend Testcontainers Integration Suite (`*IT` in Linux Maven Container)
- Command: `mvn -B verify` inside `maven:3.9.9-eclipse-temurin-21-alpine` with `/var/run/docker.sock` (`backend/src/test/resources/docker-java.properties` pinned to `api.version=1.44` for Docker Engine 29+ compatibility)
- Result: **50/50 unit tests + 4/4 Testcontainers PostgreSQL integration tests passed, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`)**:
  - `LibraryOsIntegrationIT` (`3/3`): Flyway `V1`–`V6` clean PostgreSQL 16 migration & relevance-ranked catalog FTS search, public/CSRF/auth HTTP boundary assertions, and 2-thread concurrent copy issuance guard (`assertThat(successes).isEqualTo(1)`).
  - `SeatingIntegrationIT` (`1/1`): Unauthorized `/api/v1/seats` `401` check + PostgreSQL `btree_gist` non-overlapping booking exclusion enforcement.

---

## 2. Suites Created & Pending Full CI/Staging Execution

| Suite | File(s) | Execution Status | Blocker / Notes |
| --- | --- | --- | --- |
| Integration Tests (`*IT`) | `LibraryOsIntegrationIT.java`, `SeatingIntegrationIT.java` | **4/4 PASSED** in Linux Docker container (`mvn -B verify`) | Fixed `api.version=1.44`, `@Order(1)` on `DemoDataSeeder`, relevance sort in `BookTitleRepository`, and CSRF assertion; queued on GitHub Actions CI |
| Cross-Browser E2E (`firefox`, `webkit`, `mobile-chrome`) | `tests/e2e/library-workflows.spec.ts`, `tests/e2e/seating-workflows.spec.ts` | Written & configured (`chromium` `6/6` **PASSED** live) | Additional browser engines pending CI execution |
| k6 Load & 10k-Seat Benchmark | `tests/performance/k6-workload.js`, `tests/performance/k6-seating-10k.js` | Written & configured | Pending staging environment with `k6` CLI |
