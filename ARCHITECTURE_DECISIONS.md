# LibraryOS — Consolidated Architecture Decision Records

Index of canonical architecture decisions for LibraryOS v1.0.0:

- **ADR-001**: Modular Monolith Architecture ([ADR-001-modular-monolith.md](docs/architecture/adr/ADR-001-modular-monolith.md))
- **ADR-002**: HttpOnly Cookie Authentication with Refresh Token Rotation & CSRF ([ADR-002-httponly-cookies-csrf.md](docs/architecture/adr/ADR-002-httponly-cookies-csrf.md))
- **ADR-003**: Concurrency Control & Transactional Outbox ([ADR-003-concurrency-and-outbox.md](docs/architecture/adr/ADR-003-concurrency-and-outbox.md))
- **ADR-004**: Monetary Precision, INR Default & Sandbox Payment Abstraction ([ADR-004-monetary-precision-inr.md](docs/architecture/adr/ADR-004-monetary-precision-inr.md))

---

## ADR-005: React Konva + Zustand for Interactive 2D Floor Plan Designer
- **Status**: Accepted
- **Context**: Section 35 requires drag-and-drop, snapping, rotation, multi-selection, undo/redo, bulk seat generation, zoom/pan, and live status rendering for 500+ seats per floor while keeping a keyboard-accessible non-canvas alternative.
- **Decision**: Use **Konva / React Konva** for the interactive 2D `<Stage>`/`<Layer>` canvas with **Zustand** managing editor state (`objects`, `selectedIds`, `past`/`future` undo/redo stacks, zoom/pan, active tool), paired with an always-available keyboard-navigable tabular/list view backed by the exact same REST APIs.

## ADR-006: PostgreSQL `EXCLUDE USING gist` Overlap Prevention for Seat Allocations & Occurrences
- **Status**: Accepted
- **Context**: Multiple managers or kiosks can attempt simultaneous seat allocations, shifts, or transfers. Frontend checks alone cannot prevent race conditions.
- **Decision**: Enable PostgreSQL `btree_gist` in Flyway `V6` and define `TSTZRANGE` generated columns with `EXCLUDE USING gist (seat_id WITH =, time_range WITH &&) WHERE (status = 'ACTIVE')` on `seat_allocations` and `seat_booking_occurrences` (`status = 'BOOKED'`), combined with `PESSIMISTIC_WRITE` row locks in Spring transactions.

## ADR-007: Authenticated Branch-Scoped STOMP WebSockets & Opaque Revocable QR Cards
- **Status**: Accepted
- **Context**: Section 35 requires live multi-manager synchronization without page refresh and CR80/PDF/PNG QR membership cards that never leak PII in QR payloads.
- **Decision**: Use Spring STOMP over WebSocket (`/ws`, topic `/topic/branches/{branchId}/seating`) authenticating from the existing `HttpOnly` `libraryos_access` JWT cookie during handshake and verifying branch membership on subscribe. Membership card QR payloads encode only an opaque signed/random `qr_token` (`SEATQR-...`) resolved server-side on scan.
