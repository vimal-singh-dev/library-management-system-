-- V1: Core Multi-Tenancy, IAM, RBAC, Auth Sessions, MFA & Audit Logs

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE institutions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    institution_type VARCHAR(40) NOT NULL DEFAULT 'UNIVERSITY',
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE branches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    code VARCHAR(32) NOT NULL,
    name VARCHAR(200) NOT NULL,
    address TEXT,
    phone VARCHAR(32),
    email VARCHAR(160),
    is_main BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_branches_institution_code UNIQUE (institution_id, code)
);

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    primary_branch_id UUID REFERENCES branches(id),
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    phone VARCHAR(32),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_secret_encrypted TEXT,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    token_version INT NOT NULL DEFAULT 0,
    last_login_at TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_users_status CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DEACTIVATED'))
);

CREATE INDEX idx_users_institution ON users(institution_id);
CREATE INDEX idx_users_branch ON users(primary_branch_id);

CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    code VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_roles_code UNIQUE (code)
);

CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(96) NOT NULL UNIQUE,
    module VARCHAR(64) NOT NULL,
    description TEXT
);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE user_roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    assigned_by UUID REFERENCES users(id),
    CONSTRAINT uq_user_role_branch UNIQUE (user_id, role_id, branch_id)
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    family_id UUID NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by_id UUID,
    ip_address VARCHAR(64),
    user_agent VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_family ON refresh_tokens(family_id);

CREATE TABLE auth_action_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_type VARCHAR(32) NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_auth_token_type CHECK (token_type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
);

CREATE TABLE mfa_recovery_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code_hash VARCHAR(128) NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE login_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    email_attempted VARCHAR(255) NOT NULL,
    success BOOLEAN NOT NULL,
    failure_reason VARCHAR(120),
    ip_address VARCHAR(64),
    user_agent VARCHAR(512),
    suspicious BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_login_history_user ON login_history(user_id, created_at DESC);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    branch_id UUID REFERENCES branches(id),
    actor_user_id UUID REFERENCES users(id),
    actor_email VARCHAR(255),
    action VARCHAR(96) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64),
    correlation_id VARCHAR(64),
    ip_address VARCHAR(64),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_institution_created ON audit_logs(institution_id, created_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id);

CREATE TABLE application_settings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID REFERENCES institutions(id),
    setting_key VARCHAR(120) NOT NULL,
    setting_value TEXT NOT NULL,
    value_type VARCHAR(32) NOT NULL DEFAULT 'STRING',
    description TEXT,
    updated_by UUID REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_app_settings_inst_key UNIQUE (institution_id, setting_key)
);

-- Seed canonical roles & permissions
INSERT INTO roles (id, code, name, description, is_system) VALUES
('11111111-1111-1111-1111-111111111101', 'SUPER_ADMIN', 'Super Administrator', 'Full multi-branch and system administration', TRUE),
('11111111-1111-1111-1111-111111111102', 'LIBRARY_ADMIN', 'Library Administrator', 'Branch policies, librarians, waivers, reports, inventory', TRUE),
('11111111-1111-1111-1111-111111111103', 'LIBRARIAN', 'Librarian', 'Circulation desk, catalog updates, reservations, fine collection', TRUE),
('11111111-1111-1111-1111-111111111104', 'FACULTY', 'Faculty', 'Extended borrowing, course reading lists, academic resources', TRUE),
('11111111-1111-1111-1111-111111111105', 'STUDENT', 'Student / Member', 'Search, reserve, borrow, renew, pay fines, reading lists', TRUE),
('11111111-1111-1111-1111-111111111106', 'GUEST', 'Guest', 'Public catalog search and membership registration request', TRUE);

INSERT INTO permissions (code, module, description) VALUES
('SYSTEM_MANAGE', 'iam', 'Manage institutions, branches, backups, global settings'),
('ADMIN_MANAGE', 'iam', 'Create and manage administrators'),
('USER_MANAGE', 'iam', 'Manage librarians and staff users'),
('ROLE_MANAGE', 'iam', 'Manage roles and permissions'),
('AUDIT_READ', 'iam', 'View audit logs and security login history'),
('BRANCH_MANAGE', 'iam', 'Create and update library branches'),
('POLICY_MANAGE', 'circulation', 'Configure borrowing policies and holidays'),
('CATALOG_READ', 'catalog', 'Read bibliographic catalog and availability'),
('CATALOG_WRITE', 'catalog', 'Create, update, import/export bibliographic records'),
('INVENTORY_MANAGE', 'inventory', 'Manage physical copies, shelves, transfers, audits'),
('ACQUISITION_MANAGE', 'inventory', 'Manage suppliers, purchase requests and orders'),
('MEMBER_READ', 'membership', 'View member profiles and borrowing history'),
('MEMBER_WRITE', 'membership', 'Register, approve, renew, suspend members'),
('CIRCULATION_ISSUE', 'circulation', 'Issue physical copies to members'),
('CIRCULATION_RETURN', 'circulation', 'Return physical copies and assess condition'),
('CIRCULATION_RENEW', 'circulation', 'Renew loans (librarian override or member self-request)'),
('RESERVATION_READ', 'reservation', 'View reservations'),
('RESERVATION_WRITE', 'reservation', 'Place, cancel, or manage reservations'),
('FINE_READ', 'finance', 'View fines and payment receipts'),
('FINE_COLLECT', 'finance', 'Record payments and sandbox settlements'),
('FINE_WAIVE', 'finance', 'Approve fine waivers and refunds'),
('DIGITAL_READ', 'digital', 'Access authorized digital library resources'),
('DIGITAL_WRITE', 'digital', 'Upload and manage digital library assets'),
('ANALYTICS_READ', 'analytics', 'View branch and institution analytics & export reports'),
('NOTIFICATION_MANAGE', 'notification', 'Configure templates and broadcast announcements');

-- Grant all permissions to SUPER_ADMIN
INSERT INTO role_permissions (role_id, permission_id)
SELECT '11111111-1111-1111-1111-111111111101', id FROM permissions;

-- Grant LIBRARY_ADMIN permissions (everything except SYSTEM_MANAGE and ADMIN_MANAGE)
INSERT INTO role_permissions (role_id, permission_id)
SELECT '11111111-1111-1111-1111-111111111102', id FROM permissions
WHERE code NOT IN ('SYSTEM_MANAGE', 'ADMIN_MANAGE');

-- Grant LIBRARIAN operational permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT '11111111-1111-1111-1111-111111111103', id FROM permissions
WHERE code IN (
    'CATALOG_READ', 'CATALOG_WRITE', 'INVENTORY_MANAGE',
    'MEMBER_READ', 'MEMBER_WRITE',
    'CIRCULATION_ISSUE', 'CIRCULATION_RETURN', 'CIRCULATION_RENEW',
    'RESERVATION_READ', 'RESERVATION_WRITE',
    'FINE_READ', 'FINE_COLLECT', 'DIGITAL_READ', 'ANALYTICS_READ'
);

-- Grant FACULTY & STUDENT member permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code IN ('FACULTY', 'STUDENT')
  AND p.code IN ('CATALOG_READ', 'CIRCULATION_RENEW', 'RESERVATION_READ', 'RESERVATION_WRITE', 'FINE_READ', 'FINE_COLLECT', 'DIGITAL_READ');

-- Grant GUEST public catalog read
INSERT INTO role_permissions (role_id, permission_id)
SELECT '11111111-1111-1111-1111-111111111106', id FROM permissions
WHERE code IN ('CATALOG_READ');
