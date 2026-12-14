# LibraryOS — Administrator Manual

## 1. Initial Setup & Branch Governance
- Sign in at `/login` with your `SUPER_ADMIN` or `LIBRARY_ADMIN` account and immediately configure TOTP MFA in **Profile & Security**.
- Navigate to `/admin/branches` to create branches, configure `STUDENT` / `FACULTY` / `STAFF` borrowing policies (loan limits, duration, grace period, daily INR fine, max cap), and register annual/fixed institutional holidays.

## 2. User Provisioning & RBAC
- Navigate to `/admin/users` to provision `LIBRARIAN`, `LIBRARY_ADMIN`, or `SUPER_ADMIN` accounts and assign primary branches.
- Deactivating a user immediately increments `token_version` and invalidates active JWT sessions.

## 3. Acquisitions, Digital Assets & Analytics
- Use `/admin/acquisitions` to manage suppliers, approve purchase orders, and upload authorized digital resources (`PUBLIC`, `MEMBER`, `FACULTY_ONLY`).
- Use `/admin` for real-time KPIs, branch inventory vs. active loan charts, most borrowed titles, and CSV/PDF executive report downloads.

## 4. Audit Logs, Announcements & Backups
- Inspect all security and circulation events in `/admin/audit-logs` with `X-Correlation-ID` traceability.
- Broadcast institutional announcements and inspect backend health in `/admin/settings`.
