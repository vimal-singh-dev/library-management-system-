-- V6: Visual Library Seating, Floor Plans, Shifts, Study Memberships, Billing, Cards & Attendance

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- 1. Spatial Hierarchy & Floor Plan Versioning
CREATE TABLE buildings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    address TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_buildings_branch_code UNIQUE (branch_id, code)
);

CREATE TABLE floors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    building_id UUID NOT NULL REFERENCES buildings(id),
    floor_number INT NOT NULL,
    name VARCHAR(120) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_floors_building_num UNIQUE (building_id, floor_number)
);

CREATE TABLE reading_rooms (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    floor_id UUID NOT NULL REFERENCES floors(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    room_type VARCHAR(32) NOT NULL DEFAULT 'READING_HALL',
    width_px INT NOT NULL DEFAULT 1200,
    height_px INT NOT NULL DEFAULT 800,
    grid_size INT NOT NULL DEFAULT 20,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_rooms_floor_code UNIQUE (floor_id, code)
);

CREATE TABLE seating_zones (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reading_room_id UUID NOT NULL REFERENCES reading_rooms(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    zone_type VARCHAR(32) NOT NULL DEFAULT 'SILENT',
    color_hex VARCHAR(16) NOT NULL DEFAULT '#3730A3',
    CONSTRAINT uq_zones_room_code UNIQUE (reading_room_id, code)
);

CREATE TABLE floor_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    reading_room_id UUID NOT NULL UNIQUE REFERENCES reading_rooms(id),
    name VARCHAR(160) NOT NULL,
    active_published_version_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE floor_plan_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    floor_plan_id UUID NOT NULL REFERENCES floor_plans(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    canvas_width INT NOT NULL DEFAULT 1200,
    canvas_height INT NOT NULL DEFAULT 800,
    grid_size INT NOT NULL DEFAULT 20,
    layout_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    notes TEXT,
    created_by UUID REFERENCES users(id),
    published_by UUID REFERENCES users(id),
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_fp_version_num UNIQUE (floor_plan_id, version_number),
    CONSTRAINT chk_fp_version_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE TABLE seat_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    base_monthly_fee NUMERIC(12,2) NOT NULL DEFAULT 1000.00,
    is_ac BOOLEAN NOT NULL DEFAULT TRUE,
    is_cabin BOOLEAN NOT NULL DEFAULT FALSE,
    has_power_socket BOOLEAN NOT NULL DEFAULT TRUE,
    description TEXT,
    CONSTRAINT uq_seat_types_inst_code UNIQUE (institution_id, code)
);

CREATE TABLE seats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    reading_room_id UUID NOT NULL REFERENCES reading_rooms(id),
    zone_id UUID REFERENCES seating_zones(id),
    seat_type_id UUID REFERENCES seat_types(id),
    seat_number VARCHAR(40) NOT NULL,
    display_label VARCHAR(64),
    physical_condition VARCHAR(24) NOT NULL DEFAULT 'GOOD',
    is_accessible BOOLEAN NOT NULL DEFAULT FALSE,
    has_power BOOLEAN NOT NULL DEFAULT TRUE,
    has_locker BOOLEAN NOT NULL DEFAULT FALSE,
    x_pos DOUBLE PRECISION NOT NULL DEFAULT 40,
    y_pos DOUBLE PRECISION NOT NULL DEFAULT 40,
    width DOUBLE PRECISION NOT NULL DEFAULT 60,
    height DOUBLE PRECISION NOT NULL DEFAULT 40,
    rotation DOUBLE PRECISION NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_seats_room_number UNIQUE (reading_room_id, seat_number),
    CONSTRAINT chk_seat_condition CHECK (physical_condition IN ('GOOD', 'MAINTENANCE', 'CLOSED'))
);

CREATE INDEX idx_seats_branch_room ON seats(branch_id, reading_room_id) WHERE is_active = TRUE;

CREATE TABLE floor_plan_objects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    floor_plan_version_id UUID NOT NULL REFERENCES floor_plan_versions(id) ON DELETE CASCADE,
    object_key VARCHAR(64) NOT NULL,
    object_type VARCHAR(32) NOT NULL,
    seat_id UUID REFERENCES seats(id),
    zone_id UUID REFERENCES seating_zones(id),
    label VARCHAR(120),
    x_pos DOUBLE PRECISION NOT NULL,
    y_pos DOUBLE PRECISION NOT NULL,
    width DOUBLE PRECISION NOT NULL,
    height DOUBLE PRECISION NOT NULL,
    rotation DOUBLE PRECISION NOT NULL DEFAULT 0,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    z_index INT NOT NULL DEFAULT 1,
    properties JSONB NOT NULL DEFAULT '{}'::jsonb
);

-- 2. Shifts, Membership Plans & Pricing
CREATE TABLE shift_definitions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID REFERENCES branches(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    crosses_midnight BOOLEAN NOT NULL DEFAULT FALSE,
    is_full_day BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_shift_inst_code UNIQUE (institution_id, code)
);

CREATE TABLE shift_occurrences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shift_id UUID NOT NULL REFERENCES shift_definitions(id),
    occurrence_date DATE NOT NULL,
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    is_closed BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_shift_occ UNIQUE (shift_id, occurrence_date)
);

CREATE TABLE membership_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    duration_type VARCHAR(24) NOT NULL,
    duration_days INT NOT NULL DEFAULT 30,
    duration_hours INT,
    seat_mode VARCHAR(24) NOT NULL DEFAULT 'FIXED',
    shift_id UUID REFERENCES shift_definitions(id),
    seat_type_id UUID REFERENCES seat_types(id),
    base_fee NUMERIC(12,2) NOT NULL,
    joining_fee NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    security_deposit NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    tax_percent NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    grace_days INT NOT NULL DEFAULT 3,
    includes_locker BOOLEAN NOT NULL DEFAULT FALSE,
    auto_release_on_overdue BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_mplan_inst_code UNIQUE (institution_id, code),
    CONSTRAINT chk_mplan_duration CHECK (duration_type IN ('HOURLY', 'DAILY', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'ANNUAL', 'CUSTOM')),
    CONSTRAINT chk_mplan_seat_mode CHECK (seat_mode IN ('FIXED', 'FLEXIBLE')),
    CONSTRAINT chk_mplan_fees CHECK (base_fee >= 0 AND joining_fee >= 0 AND security_deposit >= 0 AND tax_percent >= 0)
);

CREATE TABLE pricing_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    rule_type VARCHAR(24) NOT NULL,
    discount_percent NUMERIC(5,2) NOT NULL DEFAULT 0.00,
    flat_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    valid_from DATE,
    valid_until DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

-- 3. Study Memberships, Seat Allocations, Booking Occurrences & Transfers
CREATE TABLE seat_memberships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    member_id UUID NOT NULL REFERENCES members(id),
    plan_id UUID NOT NULL REFERENCES membership_plans(id),
    seat_id UUID REFERENCES seats(id),
    shift_id UUID REFERENCES shift_definitions(id),
    locker_number VARCHAR(32),
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    grace_until TIMESTAMPTZ,
    frozen_at TIMESTAMPTZ,
    auto_renew BOOLEAN NOT NULL DEFAULT FALSE,
    agreed_base_fee NUMERIC(12,2) NOT NULL,
    agreed_joining_fee NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    agreed_deposit NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    agreed_discount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    agreed_tax NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    agreed_total_fee NUMERIC(12,2) NOT NULL,
    notes TEXT,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_seat_ms_status CHECK (status IN ('PENDING', 'ACTIVE', 'EXPIRING_SOON', 'EXPIRED', 'FROZEN', 'SUSPENDED', 'CANCELLED'))
);

CREATE INDEX idx_seat_ms_member_status ON seat_memberships(member_id, status);
CREATE INDEX idx_seat_ms_branch_end ON seat_memberships(branch_id, end_at);

CREATE TABLE seat_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    seat_id UUID NOT NULL REFERENCES seats(id),
    member_id UUID NOT NULL REFERENCES members(id),
    seat_membership_id UUID REFERENCES seat_memberships(id),
    shift_id UUID REFERENCES shift_definitions(id),
    allocation_type VARCHAR(24) NOT NULL DEFAULT 'MONTHLY',
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    time_range TSTZRANGE GENERATED ALWAYS AS (tstzrange(start_at, end_at, '[)')) STORED,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    released_at TIMESTAMPTZ,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_alloc_range CHECK (end_at > start_at),
    CONSTRAINT chk_alloc_status CHECK (status IN ('ACTIVE', 'RELEASED', 'EXPIRED', 'CANCELLED'))
);

-- DB-level exclusion prevents simultaneous overlapping allocations for full/contiguous intervals
-- For shift-based shared seats across dates, occurrence-level exclusion is enforced in seat_booking_occurrences
CREATE INDEX idx_seat_alloc_seat_status ON seat_allocations(seat_id, status);

CREATE TABLE seat_booking_occurrences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    seat_id UUID NOT NULL REFERENCES seats(id),
    allocation_id UUID NOT NULL REFERENCES seat_allocations(id),
    member_id UUID NOT NULL REFERENCES members(id),
    shift_id UUID REFERENCES shift_definitions(id),
    occurrence_date DATE NOT NULL,
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    time_range TSTZRANGE GENERATED ALWAYS AS (tstzrange(start_at, end_at, '[)')) STORED,
    status VARCHAR(24) NOT NULL DEFAULT 'BOOKED',
    CONSTRAINT chk_occ_range CHECK (end_at > start_at),
    CONSTRAINT chk_occ_status CHECK (status IN ('BOOKED', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT excl_seat_no_overlapping_bookings EXCLUDE USING gist (seat_id WITH =, time_range WITH &&) WHERE (status = 'BOOKED')
);

CREATE INDEX idx_seat_occ_date ON seat_booking_occurrences(seat_id, occurrence_date) WHERE status = 'BOOKED';

CREATE TABLE seat_reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    seat_id UUID NOT NULL REFERENCES seats(id),
    member_id UUID NOT NULL REFERENCES members(id),
    shift_id UUID REFERENCES shift_definitions(id),
    desired_start_at TIMESTAMPTZ NOT NULL,
    desired_end_at TIMESTAMPTZ NOT NULL,
    hold_expires_at TIMESTAMPTZ,
    status VARCHAR(24) NOT NULL DEFAULT 'CONFIRMED',
    priority_score INT NOT NULL DEFAULT 0,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sres_status CHECK (status IN ('HOLD', 'CONFIRMED', 'WAITING', 'CONVERTED', 'CANCELLED', 'EXPIRED', 'NO_SHOW'))
);

CREATE TABLE booking_holds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reservation_id UUID NOT NULL UNIQUE REFERENCES seat_reservations(id),
    seat_id UUID NOT NULL REFERENCES seats(id),
    expires_at TIMESTAMPTZ NOT NULL,
    released_at TIMESTAMPTZ
);

CREATE TABLE seat_waiting_lists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    reading_room_id UUID REFERENCES reading_rooms(id),
    preferred_seat_id UUID REFERENCES seats(id),
    shift_id UUID REFERENCES shift_definitions(id),
    member_id UUID NOT NULL REFERENCES members(id),
    status VARCHAR(24) NOT NULL DEFAULT 'WAITING',
    queued_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE seat_transfer_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    member_id UUID NOT NULL REFERENCES members(id),
    seat_membership_id UUID REFERENCES seat_memberships(id),
    from_seat_id UUID NOT NULL REFERENCES seats(id),
    to_seat_id UUID NOT NULL REFERENCES seats(id),
    transfer_type VARCHAR(24) NOT NULL DEFAULT 'TRANSFER',
    fee_adjustment NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    reason TEXT,
    performed_by UUID REFERENCES users(id),
    transferred_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. Membership Invoices, Payments, Renewals, Freezes, Cards & Reminders
CREATE TABLE membership_invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    member_id UUID NOT NULL REFERENCES members(id),
    seat_membership_id UUID NOT NULL REFERENCES seat_memberships(id),
    invoice_number VARCHAR(64) NOT NULL UNIQUE,
    billing_period_start DATE NOT NULL,
    billing_period_end DATE NOT NULL,
    subtotal NUMERIC(12,2) NOT NULL,
    discount_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    late_fee_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_amount NUMERIC(12,2) NOT NULL,
    paid_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    waived_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    status VARCHAR(24) NOT NULL DEFAULT 'UNPAID',
    due_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_minv_status CHECK (status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'WAIVED', 'CANCELLED')),
    CONSTRAINT chk_minv_amounts CHECK (total_amount >= 0 AND paid_amount >= 0 AND waived_amount >= 0 AND (paid_amount + waived_amount) <= total_amount)
);

CREATE TABLE membership_invoice_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id UUID NOT NULL REFERENCES membership_invoices(id) ON DELETE CASCADE,
    description VARCHAR(240) NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    unit_amount NUMERIC(12,2) NOT NULL,
    total_amount NUMERIC(12,2) NOT NULL
);

CREATE TABLE membership_payment_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL REFERENCES payments(id),
    invoice_id UUID NOT NULL REFERENCES membership_invoices(id),
    allocated_amount NUMERIC(12,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_mpay_alloc_pos CHECK (allocated_amount > 0)
);

CREATE TABLE membership_renewal_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seat_membership_id UUID NOT NULL REFERENCES seat_memberships(id),
    previous_end_at TIMESTAMPTZ NOT NULL,
    new_end_at TIMESTAMPTZ NOT NULL,
    renewal_fee NUMERIC(12,2) NOT NULL,
    renewed_by UUID REFERENCES users(id),
    renewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE membership_freeze_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seat_membership_id UUID NOT NULL REFERENCES seat_memberships(id),
    action VARCHAR(24) NOT NULL,
    reason TEXT,
    days_extended INT NOT NULL DEFAULT 0,
    performed_by UUID REFERENCES users(id),
    performed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE membership_cards (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    member_id UUID NOT NULL REFERENCES members(id),
    seat_membership_id UUID REFERENCES seat_memberships(id),
    card_number VARCHAR(64) NOT NULL UNIQUE,
    qr_token VARCHAR(128) NOT NULL UNIQUE,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revocation_reason TEXT,
    issued_by UUID REFERENCES users(id),
    CONSTRAINT chk_mcard_status CHECK (status IN ('ACTIVE', 'REVOKED', 'EXPIRED'))
);

CREATE TABLE card_revocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    card_id UUID NOT NULL REFERENCES membership_cards(id),
    revoked_by UUID REFERENCES users(id),
    reason TEXT NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Attendance, Corrections, Maintenance, Reminders, Lockers & Member Documents
CREATE TABLE attendance_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    member_id UUID REFERENCES members(id),
    seat_id UUID REFERENCES seats(id),
    seat_membership_id UUID REFERENCES seat_memberships(id),
    card_id UUID REFERENCES membership_cards(id),
    check_in_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    check_out_at TIMESTAMPTZ,
    check_in_method VARCHAR(24) NOT NULL DEFAULT 'QR',
    is_visitor BOOLEAN NOT NULL DEFAULT FALSE,
    visitor_name VARCHAR(160),
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    duration_minutes INT,
    notes TEXT,
    recorded_by UUID REFERENCES users(id),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_att_status CHECK (status IN ('ACTIVE', 'CHECKED_OUT'))
);

CREATE UNIQUE INDEX uq_active_attendance_per_member ON attendance_sessions(member_id) WHERE status = 'ACTIVE' AND member_id IS NOT NULL;
CREATE INDEX idx_att_branch_checkin ON attendance_sessions(branch_id, check_in_at DESC);

CREATE TABLE attendance_corrections (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    attendance_session_id UUID NOT NULL REFERENCES attendance_sessions(id),
    corrected_by UUID NOT NULL REFERENCES users(id),
    previous_check_in TIMESTAMPTZ NOT NULL,
    previous_check_out TIMESTAMPTZ,
    new_check_in TIMESTAMPTZ NOT NULL,
    new_check_out TIMESTAMPTZ,
    reason TEXT NOT NULL,
    corrected_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE seat_maintenance_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seat_id UUID NOT NULL REFERENCES seats(id),
    reported_by UUID REFERENCES users(id),
    issue_type VARCHAR(64) NOT NULL,
    description TEXT,
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ,
    CONSTRAINT chk_maint_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED'))
);

CREATE TABLE reminder_schedules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    offset_days INT NOT NULL,
    channel VARCHAR(24) NOT NULL DEFAULT 'EMAIL',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_rem_sched UNIQUE (institution_id, offset_days, channel)
);

CREATE TABLE reminder_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id UUID NOT NULL REFERENCES membership_invoices(id),
    schedule_id UUID REFERENCES reminder_schedules(id),
    dedup_key VARCHAR(160) NOT NULL UNIQUE,
    channel VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'SENT',
    error_message TEXT,
    sent_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE locker_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    locker_code VARCHAR(32) NOT NULL,
    member_id UUID NOT NULL REFERENCES members(id),
    seat_membership_id UUID REFERENCES seat_memberships(id),
    status VARCHAR(24) NOT NULL DEFAULT 'ASSIGNED',
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    released_at TIMESTAMPTZ,
    CONSTRAINT uq_locker_branch_code UNIQUE (branch_id, locker_code)
);

CREATE TABLE member_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id),
    document_type VARCHAR(48) NOT NULL,
    object_key VARCHAR(255) NOT NULL UNIQUE,
    mime_type VARCHAR(120) NOT NULL,
    uploaded_by UUID REFERENCES users(id),
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Granular Permissions for Visual Seating & Study-Space Operations
INSERT INTO permissions (code, module, description) VALUES
('FLOOR_PLAN_DESIGN', 'seating', 'Design and publish 2D library floor plans'),
('SEAT_MANAGE', 'seating', 'Assign, transfer, swap, reserve, and maintain seats'),
('ATTENDANCE_MANAGE', 'seating', 'Check-in, check-out, and correct member attendance'),
('MEMBERSHIP_BILLING', 'seating', 'Manage study membership plans, invoices, payments, and cards');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code IN ('SUPER_ADMIN', 'LIBRARY_ADMIN')
  AND p.code IN ('FLOOR_PLAN_DESIGN', 'SEAT_MANAGE', 'ATTENDANCE_MANAGE', 'MEMBERSHIP_BILLING');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'LIBRARIAN'
  AND p.code IN ('SEAT_MANAGE', 'ATTENDANCE_MANAGE', 'MEMBERSHIP_BILLING');
