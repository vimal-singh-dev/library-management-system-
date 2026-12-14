-- V4: Fines, Payments, Refunds, Digital Library, Reading Lists & Outbox Notifications

CREATE TABLE fines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    member_id UUID NOT NULL REFERENCES members(id),
    loan_id UUID REFERENCES loans(id),
    fine_type VARCHAR(24) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    amount NUMERIC(12,2) NOT NULL,
    paid_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    waived_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(24) NOT NULL DEFAULT 'UNPAID',
    description TEXT,
    waived_by UUID REFERENCES users(id),
    waive_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_fine_type CHECK (fine_type IN ('OVERDUE', 'LOST', 'DAMAGED', 'OTHER')),
    CONSTRAINT chk_fine_status CHECK (status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'WAIVED')),
    CONSTRAINT chk_fine_amounts CHECK (amount >= 0 AND paid_amount >= 0 AND waived_amount >= 0 AND (paid_amount + waived_amount) <= amount)
);

CREATE INDEX idx_fines_member_status ON fines(member_id, status);

CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    member_id UUID NOT NULL REFERENCES members(id),
    amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    method VARCHAR(32) NOT NULL,
    provider VARCHAR(32) NOT NULL DEFAULT 'SANDBOX',
    provider_order_id VARCHAR(120),
    provider_payment_id VARCHAR(120),
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    receipt_number VARCHAR(64) NOT NULL UNIQUE,
    recorded_by UUID REFERENCES users(id),
    failure_reason TEXT,
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_method CHECK (method IN ('CASH', 'CARD', 'UPI', 'SANDBOX_GATEWAY')),
    CONSTRAINT chk_payment_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED'))
);

CREATE TABLE payment_webhook_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider VARCHAR(32) NOT NULL,
    event_id VARCHAR(128) NOT NULL UNIQUE,
    signature_valid BOOLEAN NOT NULL,
    payload JSONB NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE payment_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL REFERENCES payments(id),
    fine_id UUID NOT NULL REFERENCES fines(id),
    allocated_amount NUMERIC(12,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_alloc_positive CHECK (allocated_amount > 0)
);

CREATE TABLE refunds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL REFERENCES payments(id),
    amount NUMERIC(12,2) NOT NULL,
    reason TEXT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'COMPLETED',
    processed_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_refund_positive CHECK (amount > 0)
);

CREATE TABLE digital_resources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    title_id UUID REFERENCES book_titles(id),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    resource_type VARCHAR(32) NOT NULL,
    object_key VARCHAR(255) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(120) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    checksum_sha256 VARCHAR(128) NOT NULL,
    access_level VARCHAR(24) NOT NULL DEFAULT 'MEMBER',
    license_info VARCHAR(255),
    copyright_holder VARCHAR(160),
    expires_at TIMESTAMPTZ,
    uploaded_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_digital_type CHECK (resource_type IN ('EBOOK', 'PDF', 'JOURNAL', 'RESEARCH_PAPER', 'EXAM_PAPER', 'COURSE_MATERIAL')),
    CONSTRAINT chk_digital_access CHECK (access_level IN ('PUBLIC', 'MEMBER', 'FACULTY_ONLY'))
);

CREATE TABLE resource_access_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES digital_resources(id),
    user_id UUID REFERENCES users(id),
    action VARCHAR(24) NOT NULL,
    ip_address VARCHAR(64),
    accessed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE reading_lists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    member_id UUID NOT NULL REFERENCES members(id),
    course_id UUID REFERENCES courses(id),
    name VARCHAR(160) NOT NULL,
    description TEXT,
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    is_course_list BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE reading_list_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reading_list_id UUID NOT NULL REFERENCES reading_lists(id) ON DELETE CASCADE,
    title_id UUID NOT NULL REFERENCES book_titles(id),
    notes TEXT,
    added_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_reading_list_title UNIQUE (reading_list_id, title_id)
);

CREATE TABLE notification_preferences (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    due_reminder_days_before INT NOT NULL DEFAULT 2,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    user_id UUID NOT NULL REFERENCES users(id),
    event_type VARCHAR(48) NOT NULL,
    channel VARCHAR(24) NOT NULL DEFAULT 'IN_APP',
    title VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read, created_at DESC);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    dedup_key VARCHAR(160) NOT NULL UNIQUE,
    payload JSONB NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ,
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'DEAD_LETTER'))
);

CREATE INDEX idx_outbox_pending ON outbox_events(status, next_retry_at) WHERE status IN ('PENDING', 'PROCESSING');

CREATE TABLE dpdp_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    request_type VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'COMPLETED',
    notes TEXT,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);
