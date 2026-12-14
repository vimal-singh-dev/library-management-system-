-- V3: Borrowing Policies, Holidays, Circulation Loans, Renewals & Reservations

CREATE TABLE borrowing_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    member_type VARCHAR(32) NOT NULL,
    resource_type VARCHAR(32) NOT NULL DEFAULT 'BOOK',
    max_loans INT NOT NULL DEFAULT 5,
    loan_duration_days INT NOT NULL DEFAULT 14,
    max_renewals INT NOT NULL DEFAULT 2,
    renewal_duration_days INT NOT NULL DEFAULT 7,
    grace_period_days INT NOT NULL DEFAULT 0,
    daily_fine_amount NUMERIC(12,2) NOT NULL DEFAULT 5.00,
    max_fine_amount NUMERIC(12,2) NOT NULL DEFAULT 500.00,
    max_unpaid_fine_limit NUMERIC(12,2) NOT NULL DEFAULT 200.00,
    reservation_pickup_hours INT NOT NULL DEFAULT 48,
    allow_reference_borrow BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_policy_inst_type UNIQUE (institution_id, member_type, resource_type),
    CONSTRAINT chk_policy_positive CHECK (max_loans >= 0 AND loan_duration_days > 0 AND daily_fine_amount >= 0 AND max_fine_amount >= 0)
);

CREATE TABLE holidays (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID REFERENCES branches(id),
    holiday_date DATE NOT NULL,
    name VARCHAR(160) NOT NULL,
    is_recurring_annual BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_holidays_inst_date ON holidays(institution_id, holiday_date);

CREATE TABLE loans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    copy_id UUID NOT NULL REFERENCES book_copies(id),
    member_id UUID NOT NULL REFERENCES members(id),
    issued_by UUID NOT NULL REFERENCES users(id),
    returned_to UUID REFERENCES users(id),
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    due_at TIMESTAMPTZ NOT NULL,
    returned_at TIMESTAMPTZ,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    renewal_count INT NOT NULL DEFAULT 0,
    issue_condition VARCHAR(32) NOT NULL,
    return_condition VARCHAR(32),
    receipt_number VARCHAR(64) NOT NULL UNIQUE,
    notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_loan_status CHECK (status IN ('ACTIVE', 'OVERDUE', 'RETURNED', 'LOST'))
);

-- Guarantees physically impossible duplicate active loans on the same copy
CREATE UNIQUE INDEX uq_loans_active_copy ON loans(copy_id) WHERE status IN ('ACTIVE', 'OVERDUE');
CREATE INDEX idx_loans_member_status ON loans(member_id, status);
CREATE INDEX idx_loans_branch_due ON loans(branch_id, due_at) WHERE status IN ('ACTIVE', 'OVERDUE');

CREATE TABLE loan_renewals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id),
    renewed_by UUID NOT NULL REFERENCES users(id),
    previous_due_at TIMESTAMPTZ NOT NULL,
    new_due_at TIMESTAMPTZ NOT NULL,
    reason VARCHAR(255),
    renewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    title_id UUID NOT NULL REFERENCES book_titles(id),
    member_id UUID NOT NULL REFERENCES members(id),
    status VARCHAR(24) NOT NULL DEFAULT 'WAITING',
    priority_score INT NOT NULL DEFAULT 0,
    queued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    fulfilled_at TIMESTAMPTZ,
    notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_reservation_status CHECK (status IN ('WAITING', 'ALLOCATED', 'FULFILLED', 'CANCELLED', 'EXPIRED'))
);

-- Prevent duplicate open reservation by same member for same title at same branch
CREATE UNIQUE INDEX uq_reservation_open_member_title
    ON reservations(title_id, branch_id, member_id)
    WHERE status IN ('WAITING', 'ALLOCATED');

CREATE INDEX idx_reservations_queue ON reservations(title_id, branch_id, status, priority_score DESC, queued_at ASC);

CREATE TABLE reservation_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reservation_id UUID NOT NULL UNIQUE REFERENCES reservations(id),
    copy_id UUID NOT NULL REFERENCES book_copies(id),
    allocated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    pickup_deadline TIMESTAMPTZ NOT NULL,
    released_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_active_allocation_copy ON reservation_allocations(copy_id) WHERE released_at IS NULL;
