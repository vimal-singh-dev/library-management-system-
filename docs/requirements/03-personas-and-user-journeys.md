# LibraryOS — User Personas, User Stories, Use Cases & Journey Maps

---

## 1. User Personas

| Persona | Role | Goals | Pain Points Solved by LibraryOS |
| --- | --- | --- | --- |
| **Dr. Meera Nair** | Super Administrator (University CIO / Chief Librarian) | Oversee 4 campus branches, enforce uniform policies, audit access, guarantee backups | Eliminates siloed spreadsheets across campuses and gives real-time audit logs |
| **Rajesh Kulkarni** | Library Administrator (Branch Head) | Manage branch librarians, tune student vs. faculty loan rules, approve fine waivers, review utilization | Instant branch KPI dashboards, auditable waiver approvals, acquisition insights |
| **Ananya Sharma** | Circulation Librarian | Issue/return 300+ books/day via barcode scanner, handle damaged copies, manage hold shelves | Sub-second barcode desk, automatic holiday-aware fines, FIFO hold allocation |
| **Aarav Patel** | Undergraduate Student (Member) | Search textbooks, reserve high-demand copies, renew before due date, pay fines online, show QR card | Mobile PWA catalog, live queue position, digital membership card, UPI/sandbox receipt |
| **Prof. Vikram Rao** | Faculty Member | Borrow 15 books for 60 days, build course reading lists, upload/access department papers | Extended faculty policy tier, curated course lists, authorized digital repository |
| **Priya Verma** | Guest / Prospective Member | Browse public catalog, verify book availability, submit membership application | Clean public search portal without login barrier and guided membership onboarding |

---

## 2. Core User Stories & Acceptance Criteria (Gherkin)

### `US-01`: Concurrent Book Issuance Protection (P0)
- **As a** Librarian, **I want** the system to prevent two librarians from issuing the same physical copy simultaneously, **so that** inventory and loan records never conflict.
- **Acceptance Criteria**:
  - **Given** copy `ACC-2026-0001` is `AVAILABLE`
  - **When** two concurrent `POST /api/v1/loans/issue` requests target `ACC-2026-0001`
  - **Then** exactly one request returns `201 Created` with a unique loan ID, and the second returns `409 Conflict` (`COPY_NOT_AVAILABLE`), leaving only one active loan in PostgreSQL.

### `US-02`: Holiday-Aware Overdue Fine & Partial Payment (P0)
- **As a** Member, **I want** fines to exclude institutional holidays and allow partial or full payments, **so that** I am billed fairly and receive accurate receipts.
- **Acceptance Criteria**:
  - **Given** a book due on Friday when Saturday and Sunday are configured holidays and daily rate is `₹5.00`
  - **When** returned on Monday (1 billable overdue day)
  - **Then** the generated fine is `₹5.00 INR`, and a partial payment of `₹2.00` leaves `₹3.00` outstanding (`PARTIALLY_PAID`) with an immutable payment receipt.

### `US-03`: FIFO Reservation Allocation & Expiry Release (P0)
- **As a** Member on a waitlist, **I want** returned copies to be automatically reserved for the next person in queue, **so that** holding is fair and transparent.
- **Acceptance Criteria**:
  - **Given** Member A is #1 and Member B is #2 in the reservation queue for a title at Main Branch
  - **When** a copy is returned at Main Branch
  - **Then** the copy transitions to `RESERVED`, Member A's reservation becomes `ALLOCATED` with a 48h pickup deadline, and Member A receives an outbox notification. If Member A does not pick it up before expiry, the scheduler expires A's reservation and allocates to Member B.

### `US-04`: Renewal Blocked by Pending Reservation (P0)
- **As a** Librarian, **I want** renewals blocked when another member has a waiting reservation, **so that** high-demand books circulate fairly.
- **Acceptance Criteria**:
  - **Given** Member A holds an active loan on a title with a `WAITING` reservation by Member B
  - **When** Member A requests `POST /api/v1/loans/{id}/renew`
  - **Then** the API rejects with `409 Conflict` (`RESERVATION_CONFLICT`) and explains why.

### `US-05`: Cross-Branch & Cross-Role Authorization (P0)
- **As a** Cybersecurity Engineer, **I want** every protected API to enforce role and branch/member ownership server-side, **so that** IDOR and privilege escalation are impossible.
- **Acceptance Criteria**:
  - **Given** Member A is authenticated with role `STUDENT`
  - **When** Member A calls `GET /api/v1/members/{memberB_id}/loans` or `POST /api/v1/fines/{id}/waive`
  - **Then** the API returns `403 Forbidden` and logs an authorization denial audit event.

### `US-06`: Authorized Digital Resource Access (P0)
- **As a** Faculty or Student member, **I want** to download or preview authorized course PDFs via short-lived signed URLs, **so that** copyrighted institutional materials are protected.
- **Acceptance Criteria**:
  - **Given** a restricted `FACULTY_ONLY` research paper stored in MinIO
  - **When** a `STUDENT` requests a download URL, `403 Forbidden` is returned; when a `FACULTY` user requests it, a 5-minute signed URL is generated and logged in `resource_access_logs`.

---

## 3. Use Case Diagram

```mermaid
flowchart LR
    Guest([Guest]) --> UC1[Browse Public Catalog]
    Guest --> UC2[Request Membership]

    Member([Student / Faculty]) --> UC1
    Member --> UC3[Reserve Book & View Queue]
    Member --> UC4[Request Renewal]
    Member --> UC5[View & Pay Fines]
    Member --> UC6[Access Digital Library]
    Member --> UC7[Manage Reading Lists & QR Card]

    Librarian([Librarian]) --> UC8[Issue & Return via Barcode/QR]
    Librarian --> UC9[Manage Catalog & Copy States]
    Librarian --> UC10[Approve Membership & Collect Fines]
    Librarian --> UC11[Run Stock Audits & Transfers]

    LibAdmin([Library Admin]) --> UC12[Configure Policies & Holidays]
    LibAdmin --> UC13[Approve Fine Waivers & Acquisitions]
    LibAdmin --> UC14[View Analytics & Export Reports]

    SuperAdmin([Super Admin]) --> UC15[Manage Institutions, Branches & Admins]
    SuperAdmin --> UC16[Audit Logs, Integrations & Backups]
```

---

## 4. Key User Journey Maps

### Journey 1: Student Borrow, Reserve, Fine & Sandbox Payment
1. **Discover**: Opens LibraryOS PWA -> searches `"Designing Data-Intensive Applications"` (FTS + typo-tolerance) -> checks real-time branch copy count.
2. **Reserve**: All copies `ISSUED` -> clicks **Reserve at Main Branch** -> receives Queue Position `#1` confirmation.
3. **Notify & Pickup**: Previous borrower returns copy -> Outbox sends email + in-app alert -> Student scans QR membership card at Librarian desk -> Copy issued (`ISSUED`, receipt generated).
4. **Overdue & Pay**: Misses due date by 2 non-holiday days -> Fine `₹10.00` computed -> Student pays via Sandbox Checkout -> Webhook verified -> Fine cleared (`PAID`) and receipt downloadable.

### Journey 2: Librarian Bulk Acquisition to Shelf Circulation
1. **Import**: Uploads CSV of 50 new textbooks -> Preview highlights 2 duplicate ISBNs and 1 invalid branch code -> Fixes & commits import.
2. **Label**: Generates printable Code128 barcode & QR stickers -> Attaches to physical copies -> Assigns `Rack A3 / Shelf 2`.
3. **Circulate & Audit**: Issues copies daily -> Quarterly stock verification scan flags 1 missing copy (`LOST` workflow + replacement fee).
