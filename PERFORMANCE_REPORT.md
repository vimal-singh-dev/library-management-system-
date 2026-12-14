# LibraryOS v1.0 — Performance Testing Report

> Specification Baseline: v1.0.0 Frozen (Sections 1–36)  
> Last Updated: 2026-12-14  

---

## 1. Engineering Targets (Sections 22 & 35.23)

| Metric | Engineering Target | Test Script | Status |
| --- | --- | --- | --- |
| Read API P95 latency | `< 300 ms` | `tests/performance/k6-workload.js` | Script created; full 1,000-VU run **not executed locally** |
| Write API P95 latency (Issue/Return/Assign/Transfer) | `< 500 ms` | `tests/performance/k6-workload.js`, `k6-seating-10k.js` | Script created; full 1,000-VU run **not executed locally** |
| Catalog FTS Search P95 latency | `< 1000 ms` | `tests/performance/k6-workload.js` | GIN FTS + `pg_trgm` indexes created in `V2` |
| 500-Seat Floor Plan Load Time | `< 2000 ms` | `tests/performance/k6-seating-10k.js` | Script created; benchmark **not executed locally** |
| Error Rate Under Load | `< 0.5%` | `tests/performance/*.js` | Pending full k6 benchmark execution |
| Concurrency Integrity | `0` duplicate loans/bookings/txs | DB partial unique + GiST `excl_seat_no_overlapping_bookings` + `SELECT FOR UPDATE` | Enforced structurally in PostgreSQL `V3` & `V6` |

---

## 2. Database Optimization & Concurrency Design
- **Catalog Search (`V2`)**: PostgreSQL GIN full-text index on `book_titles` + `pg_trgm` trigram similarity index for typo tolerance.
- **Circulation (`V3`)**: Partial unique index preventing duplicate active loans per copy + pessimistic row lock (`findByIdForUpdate`).
- **Seating & Study-Space (`V6`)**:
  - `idx_seats_branch_room` filtered partial index on active seats.
  - `seat_booking_occurrences`: `btree_gist` exclusion constraint `excl_seat_no_overlapping_bookings` (`seat_id WITH =, time_range WITH && WHERE (status = 'BOOKED')`) + deterministic lock ordering (`fromSeatId`/`toSeatId` sorted) on transfers and swaps to prevent deadlocks.
  - `uq_active_attendance_per_member`: partial unique index preventing duplicate concurrent check-in sessions.

---

## 3. Infrastructure Limitations & Benchmark Prerequisite
Because `k6` and staging-scale synthetic datasets (`100,000` titles / `250,000` copies / `10,000` seats / `50,000` members via `tests/performance/seed-benchmark-data.sql`) require dedicated staging compute rather than a local Windows laptop running Docker Desktop, load-test targets remain **unmeasured targets** until executed against an appropriately sized staging host.
