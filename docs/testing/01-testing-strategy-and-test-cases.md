# LibraryOS — Testing Strategy & Master Test Cases

## 1. Test Pyramid & Quality Gates
- **Backend Unit Tests (JUnit 5 + Mockito)**: Fast isolated tests for business invariants (due dates, holiday-aware fines, copy state transitions, password policy, TOTP MFA, sandbox HMAC verification, circulation & finance edge cases).
- **Backend Mutation Testing (PIT)**: Validates test assertion strength on `com.libraryos.circulation.service.*`, `com.libraryos.finance.service.*`, and `com.libraryos.inventory.domain.*`.
- **Backend Integration & Concurrency Tests (Testcontainers PostgreSQL 16 + MockMvc)**: Marked `*IT.java` for `mvn verify` / CI against real PostgreSQL, Flyway migrations, FTS, RBAC, and `CompletableFuture` concurrent book issuance.
- **Frontend Unit & Accessibility Tests (Vitest + React Testing Library + axe-core)**.
- **End-to-End & Compatibility Tests (Playwright across Chromium, Firefox, WebKit, Mobile Pixel 7 + `@axe-core/playwright`)**.
- **Performance & Security Tests (k6 load/spike scripts, STRIDE threat model, Trivy, Gitleaks, OWASP ZAP baseline in CI)**.

---

## 2. Master Test Case Matrix

| Test Case ID | Req ID | Module | Test Objective | Preconditions | Test Data | Execution Steps | Expected Result | Actual Result | Status | Severity | Evidence |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `TC-001` | `FR-CIR-02` | Circulation | Skip Sunday and recurring holiday in due date | `DueDateCalculator` initialized | Issue `2026-08-14`, 1 day, Aug 15 holiday | Call `calculateDueDate` | Rolls past Aug 15 & Sunday Aug 16 to `2026-08-17` | Rolled to `2026-08-17` | PASS | High | `DueDateCalculatorTest` |
| `TC-002` | `FR-CIR-02` | Circulation | Leap-year Feb 28 -> Feb 29 handling | `DueDateCalculator` initialized | Issue `2024-02-28`, 1 day | Call `calculateDueDate` | Due date `2024-02-29` | Due date `2024-02-29` | PASS | Medium | `DueDateCalculatorTest` |
| `TC-003` | `FR-FIN-01` | Finance | Exclude holidays & apply grace period | `Daily=5.00`, `Grace=1`, `Cap=50.00` | Due May 10, Return May 14, May 11-12 holidays | Call `calculateOverdueFine` | 1 billable day -> `5.00 INR` | `5.00 INR` | PASS | Critical | `FineCalculationEngineTest` |
| `TC-004` | `FR-FIN-01` | Finance | Enforce max fine cap | `Daily=5.00`, `Cap=50.00` | 45 days overdue | Call `calculateOverdueFine` | Capped at `50.00 INR` | `50.00 INR` | PASS | High | `FineCalculationEngineTest` |
| `TC-005` | `FR-INV-01` | Inventory | Block `DAMAGED -> AVAILABLE` direct transition | `CopyStateMachine` | `from=DAMAGED, to=AVAILABLE` | Call `validateTransition` | Throws `ConflictException` | Threw `ConflictException` | PASS | Critical | `CopyStateMachineTest` |
| `TC-006` | `FR-INV-01` | Inventory | Block transition out of `WITHDRAWN` | `CopyStateMachine` | `from=WITHDRAWN, to=AVAILABLE` | Call `validateTransition` | Throws `ConflictException` | Threw `ConflictException` | PASS | High | `CopyStateMachineTest` |
| `TC-007` | `FR-AUTH-01` | IAM | Reject weak passwords, accept compliant ones | `PasswordPolicyValidator` | `"short"`, `"LibraryOS@2026!"` | Call `validate` | Weak rejected; strong accepted | Matched expected | PASS | Critical | `AuthSecurityUnitTest` |
| `TC-008` | `FR-AUTH-05` | IAM | Encrypt/decrypt TOTP secret via AES-GCM | `MfaService` with 32B key | Random Base32 TOTP secret | Encrypt then decrypt | Ciphertext differs; plaintext matches | Matched expected | PASS | High | `AuthSecurityUnitTest` |
| `TC-009` | `FR-FIN-03` | Finance | Verify valid & reject tampered HMAC webhooks | `SandboxPaymentGatewayProvider` | JSON payload + HMAC-SHA256 | Call `verifyWebhookSignature` | Valid=true, tampered/null=false | Matched expected | PASS | Critical | `SandboxPaymentGatewayProviderTest` |
| `TC-010` | `FR-FIN-03` | Finance | Ignore duplicate webhook `eventId` | `evt_dup_1` already recorded | Duplicate webhook payload | Call `processWebhook` | Returns `DUPLICATE_IGNORED`, no save | Returned `DUPLICATE_IGNORED` | PASS | Critical | `FinanceServiceUnitTest` |
| `TC-011` | `FR-FIN-02` | Finance | Partial payment followed by full payment | Unpaid fine `100.00 INR` | Pay `40.00` then `60.00` | Call `recordPayment` twice | `PARTIALLY_PAID` -> `PAID` (0.00 left) | Settled to `0.00` | PASS | Critical | `FinanceServiceUnitTest` |
| `TC-012` | `FR-FIN-02` | Finance | Reject refund exceeding net paid amount | Payment `50.00`, refunded `20.00` | Refund request `35.00` | Call `refundPayment` | Throws `BusinessException` | Threw `BusinessException` | PASS | High | `FinanceServiceUnitTest` |
| `TC-013` | `FR-CIR-01` | Circulation | Block issuing to suspended member | Member status `SUSPENDED` | Copy `ACC-001` | Call `issueBook` | Throws `ConflictException` | Threw `ConflictException` | PASS | Critical | `CirculationServiceUnitTest` |
| `TC-014` | `FR-CIR-01` | Circulation | Block issuing when borrowing limit reached | `maxLoans=2`, active=2 | Copy `ACC-001` | Call `issueBook` | Throws `ConflictException` | Threw `ConflictException` | PASS | High | `CirculationServiceUnitTest` |
| `TC-015` | `FR-CIR-03` | Circulation | Block duplicate return when no active loan | Copy `AVAILABLE` | Copy `ACC-001` | Call `returnBook` | Throws `ConflictException` | Threw `ConflictException` | PASS | Critical | `CirculationServiceUnitTest` |
| `TC-016` | `FR-CIR-04` | Circulation | Block renewal when waiting reservation exists | `waiting=1` on title/branch | Active loan ID | Call `renewLoan` | Throws `ConflictException` | Threw `ConflictException` | PASS | Critical | `CirculationServiceUnitTest` |
| `TC-017` | `FR-CIR-01` | Circulation | Block cross-branch issue by branch librarian | Copy in Branch B, Lib in Branch A | Copy `ACC-001` | Call `issueBook` | Throws `ForbiddenOperationException` | Threw `ForbiddenOperationException` | PASS | Critical | `CirculationServiceUnitTest` |
| `TC-018` | `FR-DIG-01` | Digital | Block HTML/script upload masquerading as PDF | `DigitalResourceService` | `evil.pdf` with `<html><script>` | Call `uploadResource` | Throws `UNSUPPORTED_FILE_TYPE` | Threw `BusinessException` | PASS | Critical | `BarcodeAndDigitalSecurityTest` |
| `TC-019` | `FR-DIG-01` | Digital | Block student from `FACULTY_ONLY` asset | Student principal | `accessLevel=FACULTY_ONLY` | Call `generateSignedAccessUrl` | Throws `ForbiddenOperationException` | Threw `ForbiddenOperationException` | PASS | Critical | `BarcodeAndDigitalSecurityTest` |
| `TC-020` | `FR-RES-01` | Reservation | Prevent duplicate open reservation & allocate FIFO on return | Active student + waiting queue | Title `DDIA`, Copy `ACC-099` | Place duplicate / allocate on return | Duplicate blocked; first waiter `ALLOCATED` | Pending re-run in unit suite | PENDING | High | `ReservationServiceUnitTest` |
| `TC-021` | `NFR-ACC-01` | Frontend | WCAG 2.2 AA axe-core audit on UI primitives & modal | Vitest + JSDOM | `StatusBadge`, `Button`, `ConfirmDialog` | Render & run `axe(container)` | 0 violations | 0 violations | PASS | High | `accessibility.test.tsx` |
| `TC-022` | `FR-CIR-01` | Circulation | Concurrent double-issue prevention (`SELECT FOR UPDATE`) | Real PostgreSQL 16 (Testcontainers) | 2 threads issuing `ACC-2026-0007` | Execute `LibraryOsIntegrationIT` | Exactly 1 succeeds, 1 conflicts | Pending Docker daemon (`CI` runs `mvn verify`) | BLOCKED (No local Docker daemon) | Critical | `LibraryOsIntegrationIT` |
| `TC-023` | `NFR-PERF-01` | Performance | Load test 100k titles / 1000 VUs | Running stack + seeded dataset | `k6-workload.js` | Execute `k6 run` | P95 read `<300ms`, search `<1s`, err `<0.5%` | Pending live Docker stack | PENDING | High | `tests/performance/k6-workload.js` |
