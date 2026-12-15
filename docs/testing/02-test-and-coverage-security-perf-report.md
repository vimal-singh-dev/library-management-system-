# LibraryOS — Test Execution, Coverage, Security & Performance Report

> **Verification Policy**: Only measurements actually observed from executed tools in this workspace are reported as passed. Tests/tools requiring a running Docker daemon or live staging environment are explicitly marked **Pending Execution**.

---

## 1. Executed Test & Build Verification Summary

| Suite / Tool | Command Executed | Scope | Actual Result | Status |
| --- | --- | --- | --- | --- |
| **Backend Compilation** | `mvn clean test` / `mvn package` (JDK 21.0.13.1, Maven 3.9.9) | 251 Java source files across Core + Section 35 Seating modules | Compiled with 0 errors | **PASS** |
| **Backend Unit Tests** | `mvn -B verify` (Surefire, JUnit 5 + Mockito) | 15 unit test classes (`36` Core + `14` Section 35 Seating) | `50` run, `0` failed, `0` errors, `0` skipped | **PASS** |
| **Testcontainers Integration Tests** | `mvn -B verify` inside Linux `maven:3.9.9` container (`/var/run/docker.sock`, `api.version=1.44`) | `LibraryOsIntegrationIT` (`3`) + `SeatingIntegrationIT` (`1`) on real `postgres:16-alpine` | `4` run, `0` failed, `0` errors, `0` skipped (`BUILD SUCCESS`) | **PASS** |
| **Backend Code Coverage** | `mvn -B verify` (`jacoco:report`) | `275` classes analyzed (unit + integration) | Overall `3,392 / 8,002` lines (`42.39%`), `411 / 1,839` branches (`22.35%`). Critical engines: `DueDateCalculator` `100%`, `PasswordPolicyValidator` `100%`, `CopyStateMachine` `93.75%`, `FineCalculationEngine` `91.67%`, `SandboxPaymentGatewayProvider` `90.00%`, `CookieAuthHelper` `95.35%` | **MEASURED (Below 85% gate)** |
| **PIT Mutation Testing** | `mvn org.pitest:pitest-maven:mutationCoverage` | `circulation.service.*`, `finance.service.*`, `inventory.domain.*` (pre-Section 35 baseline) | `426` mutations generated, `87` killed (`20%` overall, `55%` strength on covered lines `318/810`) | **EXECUTED** |
| **Frontend Lint** | `npm run lint` | Next.js ESLint (`core-web-vitals` + `typescript`) | `0` warnings, `0` errors | **PASS** |
| **Frontend Typecheck** | `npm run typecheck` | TypeScript `tsc --noEmit` | `0` errors | **PASS** |
| **Frontend Unit + Axe A11y** | `npm test` (Vitest + RTL + `vitest-axe`) | `floorPlanStore.test.ts` (3) + `utils.test.ts` (3) + `accessibility.test.tsx` (2) | `3` files passed, `8/8` tests passed, `0` axe violations | **PASS** |
| **Frontend Production Build** | `npm run build` | Next.js 15 App Router standalone bundle (40 routes) | All 40 routes compiled cleanly | **PASS** |
| **Live Docker Compose Stack** | `docker compose up -d --build` | PostgreSQL 16.6 (`V1`–`V6`), Redis 7.4, SeaweedFS S3, Mailpit, Backend, Frontend, Nginx, Prometheus, Grafana | All 9 containers running; `/actuator/health` `UP`; Prometheus scrape `up`; Flyway `V1`–`V6` + demo seeders applied | **PASS** |
| **Playwright E2E + Axe (Chromium)** | `npx playwright test --project=chromium --workers=1` (`BASE_URL=http://localhost`) | `library-workflows.spec.ts` (3 workflows) + `seating-workflows.spec.ts` (3 workflows) | `6/6` passed in `23.7s`, `0` critical/serious `@axe-core/playwright` violations on `/` and `/librarian/seating` | **PASS** |
| **PostgreSQL Backup & Restore Drill** | `pg_dump` inside `libraryos-postgres` + restore to scratch DB | Seeded live PostgreSQL database | Restored to `libraryos_restore_drill`, verified `5` `book_titles`, cleaned up scratch DB | **PASS** |
| **Secret & Placeholder Scan** | `Select-String` across `backend/src/main/java` & `frontend/src` | Hardcoded keys, `TODO`/`FIXME` | `0` hardcoded secrets, `0` `TODO`/`FIXME` | **PASS** |

---

## 2. Pending / Blocked Verification (CI / Staging Required)

1. **Backend Integration Coverage Depth**: `LibraryOsIntegrationIT` (`3/3`) and `SeatingIntegrationIT` (`1/1`) now pass cleanly via `mvn -B verify` (`api.version=1.44`), bringing measured JaCoCo line coverage to `42.39%`; additional service/controller tests are needed to reach the `85%` overall line coverage gate.
2. **Additional Playwright Browsers (`firefox`, `webkit`, `mobile-chrome`)**: `chromium` `6/6` passed locally; remaining projects are configured in `tests/e2e/playwright.config.ts` for CI.
3. **k6 Performance Benchmarks (`tests/performance/k6-workload.js`, `k6-seating-10k.js`)**: `k6` CLI is not installed on the local Windows host; target workload (100k titles, 250k copies, 50k members, 10k seats, 1,000 VUs) and latency targets (`P95 read < 300ms`, `write < 500ms`, `search < 1s`, `errors < 0.5%`) remain **targets**, not measured results, until executed against a staging stack.
4. **Trivy Container Scan & OWASP ZAP DAST**: Configured in `.github/workflows/ci-cd.yml`; not executed locally.

---

## 3. Release Criteria Assessment

While the full 9-service Docker stack, database migrations (`V1`–`V6`), backup/restore drill, backend unit suite (`50/50`), frontend unit/build suite (`8/8`, `40/40` routes), and Chromium Playwright E2E + Axe workflows (`6/6`) are verified live, **LibraryOS is NOT claimed as production-ready yet** until GitHub Actions Linux CI / staging passes the `85%` coverage gate with `*IT`, cross-browser E2E, `k6` load testing, and Trivy/OWASP ZAP scans.
