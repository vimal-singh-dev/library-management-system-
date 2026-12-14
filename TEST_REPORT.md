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
- JaCoCo Coverage (`275` analyzed classes, unit-only excluding integration tests):
  - Overall Line Coverage: **1,869 / 8,002 (`23.36%`)**
  - Overall Branch Coverage: **331 / 1,839 (`18.00%`)**
  - Critical Unit Engines: `DueDateCalculator` (`100%`), `PasswordPolicyValidator` (`100%`), `CopyStateMachine` (`93.75%`), `FineCalculationEngine` (`91.67%`), `SeatAllocationEngine` (`167 / 268` lines = `62.31%` unit-only; controller/repository/analytics classes are excluded from unit mocks and verified live).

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

---

## 2. Suites Created & Pending Full CI/Staging Execution

| Suite | File(s) | Execution Status | Blocker / Notes |
| --- | --- | --- | --- |
| Integration Tests (`*IT`) | `LibraryOsIntegrationIT.java`, `SeatingIntegrationIT.java` | Compiled; **Testcontainers blocked on Windows host** | Testcontainers `1.20.4` returned `400 BadRequest` on Windows Docker Desktop `29.10.1` named pipe; run in GitHub Actions Linux CI |
| Playwright E2E + `@axe-core/playwright` | `tests/e2e/library-workflows.spec.ts`, `tests/e2e/seating-workflows.spec.ts` | Written & configured | Pending headless browser execution against staging / Linux CI |
| k6 Load & 10k-Seat Benchmark | `tests/performance/k6-workload.js`, `tests/performance/k6-seating-10k.js` | Written & configured | Pending staging environment with `k6` CLI |
