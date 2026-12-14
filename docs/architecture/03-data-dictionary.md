# LibraryOS — Data Dictionary & Schema Invariants

## 1. Core Entity Groups

### Identity, Multi-Tenancy & RBAC
- `institutions`: `id (PK)`, `code (UQ)`, `name`, `timezone (default 'Asia/Kolkata')`, `currency (default 'INR')`, `is_active`, `created_at`, `updated_at`.
- `branches`: `id (PK)`, `institution_id (FK)`, `code`, `name`, `address`, `phone`, `email`, `is_main`, `is_active`, `UQ(institution_id, code)`.
- `users`: `id (PK)`, `institution_id (FK)`, `primary_branch_id (FK)`, `email (UQ)`, `password_hash` (Argon2id), `full_name`, `phone`, `status (ACTIVE|LOCKED|DEACTIVATED|PENDING_VERIFICATION)`, `email_verified`, `mfa_enabled`, `mfa_secret_encrypted`, `failed_login_attempts`, `locked_until`, `token_version`, `version`.
- `roles`, `permissions`, `user_roles` (supports optional `branch_id` scope), `role_permissions`.
- `refresh_tokens`: `id`, `user_id`, `family_id`, `token_hash (UQ)`, `expires_at`, `revoked_at`, `replaced_by_id`, `ip_address`, `user_agent`.
- `email_verification_tokens`, `password_reset_tokens`, `mfa_recovery_codes`, `login_history`.

### Membership & Academic Structure
- `departments`, `courses`, `academic_years`.
- `members`: `id`, `user_id (FK, UQ)`, `institution_id`, `branch_id`, `department_id`, `course_id`, `academic_year_id`, `member_code (UQ)`, `member_type (STUDENT|FACULTY|STAFF|EXTERNAL)`, `qr_token`, `status (PENDING|ACTIVE|SUSPENDED|EXPIRED|DEACTIVATED)`, `suspension_reason`, `version`.
- `memberships`: `id`, `member_id`, `plan_name`, `start_date`, `end_date`, `status (ACTIVE|EXPIRED|CANCELLED)`, `approved_by`.

### Catalog & Inventory
- `authors`, `publishers`, `categories` (self-referencing hierarchy via `parent_id`).
- `book_titles`: `id`, `institution_id`, `title`, `subtitle`, `category_id`, `dewey_code`, `subject`, `keywords`, `description`, `resource_type`, `search_vector (TSVECTOR)` with GIN index + `pg_trgm` GIN index on `title`, `archived_at`, `version`.
- `book_authors`: composite PK `(title_id, author_id)`, `author_order`.
- `book_editions`: `id`, `title_id`, `publisher_id`, `isbn10`, `isbn13`, `edition_label`, `publication_year`, `language`, `pages`, `cover_object_key`.
- `shelves`: `id`, `branch_id`, `rack_code`, `shelf_code`, `floor_label`, `UQ(branch_id, rack_code, shelf_code)`.
- `book_copies`: `id`, `edition_id`, `branch_id`, `shelf_id`, `accession_number (UQ per institution)`, `barcode (UQ)`, `qr_code`, `status (AVAILABLE|RESERVED|ISSUED|IN_TRANSIT|LOST|DAMAGED|UNDER_REPAIR|WITHDRAWN)`, `physical_condition (NEW|GOOD|FAIR|POOR|DAMAGED)`, `acquisition_date`, `acquisition_cost NUMERIC(12,2)`, `supplier_id`, `version`.
- `copy_state_history`: immutable audit of `(copy_id, from_status, to_status, reason, changed_by, changed_at)`.
- `suppliers`, `purchase_orders`, `purchase_order_items`, `acquisitions`, `inventory_audits`, `inventory_audit_items`, `book_transfers`.

### Circulation, Reservations & Finance
- `borrowing_policies`: `id`, `institution_id`, `member_type`, `resource_type`, `max_loans`, `loan_duration_days`, `max_renewals`, `renewal_duration_days`, `grace_period_days`, `daily_fine_amount NUMERIC(12,2)`, `max_fine_amount NUMERIC(12,2)`, `max_unpaid_fine_limit NUMERIC(12,2)`, `reservation_pickup_hours`.
- `holidays`: `id`, `institution_id`, `branch_id (nullable for org-wide)`, `holiday_date`, `name`, `is_recurring_annual`.
- `loans`: `id`, `institution_id`, `branch_id`, `copy_id`, `member_id`, `issued_by`, `returned_to`, `issued_at`, `due_at`, `returned_at`, `status (ACTIVE|OVERDUE|RETURNED|LOST)`, `renewal_count`, `issue_condition`, `return_condition`, `receipt_number (UQ)`, `version`.
  - **Critical Partial Unique Index**: `uq_loans_active_copy ON loans(copy_id) WHERE status IN ('ACTIVE', 'OVERDUE')`.
- `loan_renewals`: `id`, `loan_id`, `renewed_by`, `previous_due_at`, `new_due_at`, `renewed_at`.
- `reservations`: `id`, `institution_id`, `branch_id`, `title_id`, `member_id`, `status (WAITING|ALLOCATED|FULFILLED|CANCELLED|EXPIRED)`, `priority_score`, `queued_at`, `expires_at`, `version`.
- `reservation_allocations`: `id`, `reservation_id (UQ)`, `copy_id`, `allocated_at`, `pickup_deadline`, `released_at`.
- `fines`: `id`, `institution_id`, `member_id`, `loan_id`, `fine_type (OVERDUE|LOST|DAMAGED|OTHER)`, `currency (INR)`, `amount NUMERIC(12,2)`, `paid_amount NUMERIC(12,2)`, `waived_amount NUMERIC(12,2)`, `status (UNPAID|PARTIALLY_PAID|PAID|WAIVED)`, `waived_by`, `waive_reason`, `version`.
  - **Check Constraints**: `amount >= 0`, `paid_amount >= 0`, `waived_amount >= 0`, `paid_amount + waived_amount <= amount`.
- `payments`: `id`, `institution_id`, `member_id`, `amount NUMERIC(12,2)`, `currency`, `method (CASH|CARD|UPI|SANDBOX_GATEWAY)`, `provider`, `provider_payment_id`, `idempotency_key (UQ)`, `status (PENDING|SUCCEEDED|FAILED|REFUNDED|PARTIALLY_REFUNDED)`, `receipt_number (UQ)`, `recorded_by`.
- `payment_allocations`: links `payment_id` to `fine_id` with `allocated_amount`.
- `refunds`: `id`, `payment_id`, `amount NUMERIC(12,2)`, `reason`, `processed_by`, `status`.

### Digital, Notifications, Reading Lists & Auditing
- `digital_resources`: `id`, `institution_id`, `title_id (nullable)`, `title`, `resource_type (EBOOK|PDF|JOURNAL|PAPER|EXAM_PAPER|COURSE_MATERIAL)`, `object_key`, `mime_type`, `file_size_bytes`, `checksum_sha256`, `access_level (PUBLIC|MEMBER|FACULTY_ONLY)`, `license_info`, `expires_at`.
- `resource_access_logs`, `reading_lists`, `reading_list_items`.
- `notifications`, `notification_preferences`, `outbox_events` (with `dedup_key UQ`, `retry_count`, `next_retry_at`, `status`).
- `audit_logs`, `application_settings`, `search_queries`.

## 2. Deletion & Integrity Policy
- Financial tables (`fines`, `payments`, `payment_allocations`, `refunds`) and circulation tables (`loans`, `loan_renewals`) **never** use `ON DELETE CASCADE` from `members` or `book_copies`. Deletions are blocked or PII-anonymized via controlled service workflows.
