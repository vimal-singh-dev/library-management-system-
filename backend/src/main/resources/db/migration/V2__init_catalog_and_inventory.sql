-- V2: Membership, Academic Structure, Catalog (Titles/Editions/Copies) & Inventory

CREATE TABLE departments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_departments_inst_code UNIQUE (institution_id, code)
);

CREATE TABLE courses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    department_id UUID NOT NULL REFERENCES departments(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(160) NOT NULL,
    duration_years INT NOT NULL DEFAULT 3,
    CONSTRAINT uq_courses_dept_code UNIQUE (department_id, code)
);

CREATE TABLE academic_years (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    label VARCHAR(32) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_academic_year_label UNIQUE (institution_id, label)
);

CREATE TABLE members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    department_id UUID REFERENCES departments(id),
    course_id UUID REFERENCES courses(id),
    academic_year_id UUID REFERENCES academic_years(id),
    member_code VARCHAR(48) NOT NULL,
    member_type VARCHAR(32) NOT NULL,
    qr_token VARCHAR(128) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    suspension_reason TEXT,
    address TEXT,
    guardian_or_faculty_ref VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_member_inst_code UNIQUE (institution_id, member_code),
    CONSTRAINT chk_member_type CHECK (member_type IN ('STUDENT', 'FACULTY', 'STAFF', 'EXTERNAL')),
    CONSTRAINT chk_member_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'EXPIRED', 'DEACTIVATED'))
);

CREATE INDEX idx_members_branch_status ON members(branch_id, status);

CREATE TABLE memberships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    member_id UUID NOT NULL REFERENCES members(id),
    plan_name VARCHAR(80) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    approved_by UUID REFERENCES users(id),
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_membership_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_membership_status CHECK (status IN ('ACTIVE', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX idx_memberships_member ON memberships(member_id, end_date DESC);

CREATE TABLE authors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    name VARCHAR(200) NOT NULL,
    biography TEXT,
    orcid VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_authors_name_trgm ON authors USING GIN (name gin_trgm_ops);

CREATE TABLE publishers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    name VARCHAR(200) NOT NULL,
    country VARCHAR(80),
    website VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    parent_id UUID REFERENCES categories(id),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    CONSTRAINT uq_categories_inst_code UNIQUE (institution_id, code)
);

CREATE TABLE book_titles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    category_id UUID REFERENCES categories(id),
    title VARCHAR(320) NOT NULL,
    subtitle VARCHAR(320),
    dewey_code VARCHAR(40),
    classification_system VARCHAR(32) NOT NULL DEFAULT 'DEWEY',
    subject VARCHAR(160),
    keywords TEXT,
    description TEXT,
    resource_type VARCHAR(32) NOT NULL DEFAULT 'BOOK',
    search_text TEXT NOT NULL DEFAULT '',
    search_vector TSVECTOR GENERATED ALWAYS AS (
        to_tsvector('english', coalesce(title,'') || ' ' || coalesce(subtitle,'') || ' ' || coalesce(subject,'') || ' ' || coalesce(keywords,'') || ' ' || coalesce(search_text,''))
    ) STORED,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_book_resource_type CHECK (resource_type IN ('BOOK', 'REFERENCE', 'JOURNAL', 'THESIS', 'MAGAZINE', 'MEDIA'))
);

CREATE INDEX idx_book_titles_fts ON book_titles USING GIN (search_vector);
CREATE INDEX idx_book_titles_trgm ON book_titles USING GIN (title gin_trgm_ops);
CREATE INDEX idx_book_titles_inst_cat ON book_titles(institution_id, category_id) WHERE archived_at IS NULL;

CREATE TABLE book_authors (
    title_id UUID NOT NULL REFERENCES book_titles(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES authors(id),
    author_order INT NOT NULL DEFAULT 1,
    PRIMARY KEY (title_id, author_id)
);

CREATE TABLE book_editions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title_id UUID NOT NULL REFERENCES book_titles(id),
    publisher_id UUID REFERENCES publishers(id),
    isbn10 VARCHAR(16),
    isbn13 VARCHAR(20),
    edition_label VARCHAR(80),
    publication_year INT,
    publication_date DATE,
    language VARCHAR(48) NOT NULL DEFAULT 'English',
    pages INT,
    cover_object_key VARCHAR(255),
    marc21_raw TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_editions_isbn13 ON book_editions(isbn13);
CREATE INDEX idx_editions_isbn10 ON book_editions(isbn10);
CREATE INDEX idx_editions_title ON book_editions(title_id);

CREATE TABLE shelves (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id),
    rack_code VARCHAR(32) NOT NULL,
    shelf_code VARCHAR(32) NOT NULL,
    floor_label VARCHAR(48),
    description VARCHAR(160),
    CONSTRAINT uq_shelf_location UNIQUE (branch_id, rack_code, shelf_code)
);

CREATE TABLE suppliers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    name VARCHAR(200) NOT NULL,
    contact_name VARCHAR(120),
    email VARCHAR(160),
    phone VARCHAR(32),
    address TEXT,
    gst_number VARCHAR(32),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE book_copies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    edition_id UUID NOT NULL REFERENCES book_editions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    shelf_id UUID REFERENCES shelves(id),
    supplier_id UUID REFERENCES suppliers(id),
    accession_number VARCHAR(64) NOT NULL,
    barcode VARCHAR(64) NOT NULL,
    qr_code VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    physical_condition VARCHAR(32) NOT NULL DEFAULT 'GOOD',
    acquisition_date DATE,
    acquisition_cost NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    acquisition_source VARCHAR(32) NOT NULL DEFAULT 'PURCHASE',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_copy_accession UNIQUE (institution_id, accession_number),
    CONSTRAINT uq_copy_barcode UNIQUE (institution_id, barcode),
    CONSTRAINT chk_copy_status CHECK (status IN ('AVAILABLE', 'RESERVED', 'ISSUED', 'IN_TRANSIT', 'LOST', 'DAMAGED', 'UNDER_REPAIR', 'WITHDRAWN')),
    CONSTRAINT chk_copy_condition CHECK (physical_condition IN ('NEW', 'GOOD', 'FAIR', 'POOR', 'DAMAGED')),
    CONSTRAINT chk_copy_cost CHECK (acquisition_cost >= 0)
);

CREATE INDEX idx_copies_edition_branch_status ON book_copies(edition_id, branch_id, status);
CREATE INDEX idx_copies_branch_status ON book_copies(branch_id, status);

CREATE TABLE copy_state_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    copy_id UUID NOT NULL REFERENCES book_copies(id),
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    reason TEXT,
    changed_by UUID REFERENCES users(id),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_copy_history_copy ON copy_state_history(copy_id, changed_at DESC);

CREATE TABLE purchase_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    supplier_id UUID NOT NULL REFERENCES suppliers(id),
    po_number VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    total_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    requested_by UUID REFERENCES users(id),
    approved_by UUID REFERENCES users(id),
    ordered_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_po_status CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'ORDERED', 'RECEIVED', 'CANCELLED'))
);

CREATE TABLE purchase_order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    purchase_order_id UUID NOT NULL REFERENCES purchase_orders(id) ON DELETE CASCADE,
    title_text VARCHAR(320) NOT NULL,
    isbn13 VARCHAR(20),
    quantity INT NOT NULL,
    received_quantity INT NOT NULL DEFAULT 0,
    unit_price NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_po_qty CHECK (quantity > 0 AND received_quantity >= 0)
);

CREATE TABLE acquisitions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    purchase_order_id UUID REFERENCES purchase_orders(id),
    acquisition_type VARCHAR(32) NOT NULL DEFAULT 'PURCHASE',
    donor_name VARCHAR(160),
    title_id UUID REFERENCES book_titles(id),
    quantity INT NOT NULL,
    total_cost NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    recorded_by UUID REFERENCES users(id),
    acquired_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE book_transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    copy_id UUID NOT NULL REFERENCES book_copies(id),
    from_branch_id UUID NOT NULL REFERENCES branches(id),
    to_branch_id UUID NOT NULL REFERENCES branches(id),
    status VARCHAR(32) NOT NULL DEFAULT 'IN_TRANSIT',
    initiated_by UUID REFERENCES users(id),
    received_by UUID REFERENCES users(id),
    notes TEXT,
    initiated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,
    CONSTRAINT chk_transfer_branches CHECK (from_branch_id <> to_branch_id),
    CONSTRAINT chk_transfer_status CHECK (status IN ('IN_TRANSIT', 'COMPLETED', 'CANCELLED'))
);

CREATE TABLE inventory_audits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    audit_name VARCHAR(160) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    started_by UUID REFERENCES users(id),
    completed_by UUID REFERENCES users(id),
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,
    total_expected INT NOT NULL DEFAULT 0,
    total_verified INT NOT NULL DEFAULT 0,
    total_missing INT NOT NULL DEFAULT 0
);

CREATE TABLE inventory_audit_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    audit_id UUID NOT NULL REFERENCES inventory_audits(id) ON DELETE CASCADE,
    copy_id UUID NOT NULL REFERENCES book_copies(id),
    expected_status VARCHAR(32) NOT NULL,
    found BOOLEAN NOT NULL DEFAULT FALSE,
    observed_condition VARCHAR(32),
    scanned_at TIMESTAMPTZ,
    notes TEXT,
    CONSTRAINT uq_audit_item_copy UNIQUE (audit_id, copy_id)
);

CREATE TABLE search_queries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    user_id UUID REFERENCES users(id),
    query_text VARCHAR(255) NOT NULL,
    result_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_search_queries_inst_text ON search_queries(institution_id, query_text);
