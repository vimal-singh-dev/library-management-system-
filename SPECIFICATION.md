# LibraryOS v1.0.0 — Frozen Master Specification

- **Project Name**: LibraryOS
- **Specification Version**: `1.0.0`
- **Status**: **Frozen Baseline**
- **Scope**: Integrated Traditional Library Management (Sections 1–34) + Visual Library Seating, Membership, Attendance & Fee Management (Section 35) + Change Control (Section 36).

---

## Baseline Retention Guarantee
All 34 sections of the original LibraryOS enterprise specification remain mandatory and intact:
- Identity, RBAC & Multi-Branch Tenancy (`SUPER_ADMIN`, `LIBRARY_ADMIN`, `LIBRARIAN`, `FACULTY`, `STUDENT`, `GUEST`)
- Authentication (Argon2id, HttpOnly JWT + Refresh Rotation, CSRF, Lockout, MFA, Session Revocation)
- Bibliographic Catalog (Titles, Editions, Copies, FTS, `pg_trgm`, CSV/Excel/MARC21, Barcodes/QR)
- Inventory (8 copy states, transfers, audits, POs, suppliers, donations)
- Circulation, Reservations & Book Fines (`BigDecimal` INR, holiday-aware fines, Sandbox Gateway + HMAC webhook)
- Digital Library (MinIO/S3 signed URLs, magic-byte validation, access logs)
- Notifications (Transactional Outbox), Analytics, Feature-Flagged AI Assistant, DevOps, Security, Testing & Documentation.

---

## Section 35: Visual Library Seating, Membership, Attendance and Fee Management (Summary Baseline)
1. **Visual 2D Floor Plan Designer (P0)**: React Konva + Zustand canvas editor supporting institutions, branches, buildings, floors, reading halls, zones, snap-to-grid, zoom/pan, fullscreen, drag-drop, multi-select, duplicate, rotate, resize, align, group/ungroup, undo/redo, copy/paste, auto/custom/bulk seat numbering, row/column generators, templates, draft/published layout versioning, JSON import/export, printable floor plans, 19-object furniture/infrastructure palette, and keyboard-accessible non-canvas alternative.
2. **Live Seating Dashboard & Contextual Management (P0)**: 8 status colors + accessible icons/labels across independent dimensions (physical condition, availability, membership, attendance, payment, reservation), date/time/shift/branch/floor/room/zone filters, timeline view, real-time WebSocket synchronization, and rich contextual seat panel with 19 direct actions.
3. **Seat Allocation, Shifts & Transfers (P0)**: Permanent/temporary/hourly/daily/weekly/monthly/quarterly/half-yearly/annual/custom allocations, non-overlapping shifts on shared seats (plus cross-midnight & recurring occurrence materialization), PostgreSQL `EXCLUDE USING gist` overlap prevention, drag-drop/preview/scheduled/bulk transfers, atomic two-member swaps, and pricing difference adjustments.
4. **Membership Plans, Billing, Cards & Reminders (P0)**: Configurable fixed/flexible/shift/AC/cabin/locker plans, joining fees, refundable security deposits, discounts/promo codes, tax %, agreed pricing snapshot, separate membership invoice/payment ledger, offline/sandbox payments + webhooks + refunds, revocable opaque-token QR CR80/PDF/PNG/A4 membership cards, and 7/3/1/0/+1/+3/+7 day automated reminder engine.
5. **Attendance, Reservations & Member Seating Portal (P0)**: QR/barcode/manual/kiosk check-in/check-out, duplicate session & revoked-card rejection, occupancy tracking, advance reservations with auto-expiring holds & waitlist, and privacy-safe member seating portal.
6. **Seating & Revenue Analytics (P1)**: Occupancy by floor/shift/hour, heatmaps, actual vs. invoiced vs. forecast revenue, overdue aging, retention, CSV/Excel/PDF exports.

---

## Section 36: Change Control Log

| Change Request ID | Proposed Change | Reason | Impacted Modules | Security / DB / Testing / Cost Impact | Approval Status |
| --- | --- | --- | --- | --- | --- |
| `CR-001` | Extend LibraryOS v1.0 with Section 35 Visual Seating, Membership, Attendance & Fee Management + Section 36 Freeze | Support academic & private reading rooms alongside book circulation | `seating` (new), `membership`, `finance`, `notification`, `analytics`, `frontend`, `infrastructure` | Auth WS channels + opaque card QR; Flyway `V6` + `btree_gist` exclusions; Unit + IT + Konva/E2E tests; Zero paid external services required | **Approved (Frozen v1.0.0)** |
