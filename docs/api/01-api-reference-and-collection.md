# LibraryOS — API Reference & Onboarding Guide

- **Base Path**: `/api/v1`
- **Interactive Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI 3.1 Spec**: `http://localhost:8080/v3/api-docs`
- **Error Format**: RFC 9457 `application/problem+json` (`errorCode`, `detail`, `correlationId`, `timestamp`)

## Module Endpoints Summary

| Module | Base Prefix | Key Operations |
| --- | --- | --- |
| **Auth** | `/api/v1/auth` | `csrf`, `register`, `verify-email`, `login`, `refresh`, `logout`, `logout-all`, `sessions`, `login-history`, `forgot-password`, `reset-password`, `change-password`, `mfa/setup|enable|disable`, `me` |
| **Users & RBAC** | `/api/v1/users`, `/api/v1/roles`, `/api/v1/permissions` | Provision staff/admins, status updates, role assignment, permission matrix, DPDP export & erasure |
| **Branches** | `/api/v1/branches` | Public branch list, branch CRUD, institutional profile |
| **Catalog** | `/api/v1/books`, `/api/v1/authors`, `/api/v1/categories`, `/api/v1/publishers` | FTS+fuzzy search, autocomplete, suggestions, ISBN lookup, bulk import preview/commit, CSV/Excel/MARC21 export, Barcode/QR PNG, Labels PDF |
| **Inventory** | `/api/v1/copies`, `/api/v1/inventory`, `/api/v1/acquisitions` | Physical copy CRUD, 8-state transitions + history, shelves, inter-branch transfers, stock audits, suppliers, POs |
| **Circulation** | `/api/v1/loans`, `/api/v1/policies`, `/api/v1/holidays` | Issue, return, renew, active/overdue/my loans, renewal history, borrowing policies, holiday calendar |
| **Reservations** | `/api/v1/reservations` | Place title hold, queue positions, cancel, staff queue listing |
| **Finance** | `/api/v1/fines`, `/api/v1/payments` | Fines ledger, waivers, offline cash/UPI/card collection, Sandbox Checkout, HMAC webhook, refunds, PDF receipts |
| **Membership** | `/api/v1/members`, `/api/v1/departments`, `/api/v1/reading-lists` | Search/lookup/QR, register, approve, suspend, bulk CSV import, digital QR card, reading lists |
| **Digital Library** | `/api/v1/digital-resources` | Upload with magic-byte verification, short-lived MinIO signed URLs, access logs |
| **Notifications** | `/api/v1/notifications` | Inbox, unread count, mark read, preferences, announcements, templates, outbox delivery logs |
| **Analytics & AI** | `/api/v1/analytics`, `/api/v1/reports`, `/api/v1/ai` | Overview KPIs, branch & category metrics, CSV/PDF reports, catalog-grounded assistant, recommendations |
| **Audit & Settings** | `/api/v1/audit-logs`, `/api/v1/settings` | Security/circulation audit trail, institutional key-value configuration |

See [libraryos-postman-collection.json](file:///c:/Users/hp/OneDrive/Desktop/lib%20management%20system/docs/api/libraryos-postman-collection.json) for an importable test collection.
