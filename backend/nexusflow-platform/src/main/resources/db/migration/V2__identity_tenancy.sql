-- V2: Phase 2 - tenancy, organizations, identity, RBAC, sessions, API keys.

CREATE TABLE tenants (
    id             UUID PRIMARY KEY,
    name           VARCHAR(200) NOT NULL,
    plan           VARCHAR(30)  NOT NULL DEFAULT 'STANDARD',
    status         VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    retention_days INT          NOT NULL DEFAULT 1095,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ,
    version        BIGINT       NOT NULL DEFAULT 0,
    deleted_at     TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_tenants_name ON tenants (name) WHERE deleted_at IS NULL;

CREATE TABLE organizations (
    id             UUID PRIMARY KEY,
    tenant_id      UUID NOT NULL REFERENCES tenants (id),
    name           VARCHAR(200) NOT NULL,
    slug           VARCHAR(100) NOT NULL,
    industry       VARCHAR(100),
    data_residency VARCHAR(30)  NOT NULL DEFAULT 'EU',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ,
    version        BIGINT       NOT NULL DEFAULT 0,
    deleted_at     TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_org_slug ON organizations (tenant_id, slug);
CREATE INDEX idx_org_tenant ON organizations (tenant_id);

CREATE TABLE users (
    id                UUID PRIMARY KEY,
    tenant_id         UUID NOT NULL REFERENCES tenants (id),
    org_id            UUID REFERENCES organizations (id),
    email             VARCHAR(320) NOT NULL,
    full_name         VARCHAR(200),
    password_hash     VARCHAR(255) NOT NULL,
    mfa_secret        VARCHAR(64),
    mfa_enabled       BOOLEAN      NOT NULL DEFAULT FALSE,
    status            VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ,
    version           BIGINT       NOT NULL DEFAULT 0,
    deleted_at        TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_users_email ON users (tenant_id, email) WHERE deleted_at IS NULL;
CREATE INDEX idx_users_org ON users (org_id);

CREATE TABLE roles (
    id          UUID PRIMARY KEY,
    name        VARCHAR(60)  NOT NULL UNIQUE,
    description VARCHAR(500)
);

CREATE TABLE permissions (
    id          UUID PRIMARY KEY,
    code        VARCHAR(80)  NOT NULL UNIQUE,
    description VARCHAR(300)
);

CREATE TABLE role_permissions (
    role_id       UUID NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions (id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE user_roles (
    id       UUID PRIMARY KEY,
    user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id  UUID NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    scope    VARCHAR(20) NOT NULL DEFAULT 'ORG',
    scope_id UUID NOT NULL,
    UNIQUE (user_id, role_id, scope, scope_id)
);
CREATE INDEX idx_user_roles_user ON user_roles (user_id);

CREATE TABLE sessions (
    id           UUID PRIMARY KEY,
    user_id      UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash   VARCHAR(128) NOT NULL UNIQUE,
    refresh_hash VARCHAR(128) NOT NULL UNIQUE,
    ip           VARCHAR(64),
    user_agent   VARCHAR(400),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ
);
CREATE INDEX idx_sessions_user ON sessions (user_id);
CREATE INDEX idx_sessions_expiry ON sessions (expires_at);

CREATE TABLE password_reset_tokens (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE api_keys (
    id          UUID PRIMARY KEY,
    tenant_id   UUID NOT NULL REFERENCES tenants (id),
    org_id      UUID REFERENCES organizations (id),
    name        VARCHAR(200) NOT NULL,
    key_hash    VARCHAR(128) NOT NULL,
    scopes      JSONB NOT NULL DEFAULT '[]',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ,
    revoked_at  TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_api_keys_name ON api_keys (tenant_id, name);

-- Reference data: the seven platform roles and their permission codes.
INSERT INTO roles (id, name, description) VALUES
  ('00000000-0000-0000-0000-000000000001', 'PLATFORM_ADMIN',      'Operates the SaaS across tenants'),
  ('00000000-0000-0000-0000-000000000002', 'ORG_ADMIN',           'Administers one organization'),
  ('00000000-0000-0000-0000-000000000003', 'BC_MANAGER',          'Owns the continuity program'),
  ('00000000-0000-0000-0000-000000000004', 'INCIDENT_MANAGER',   'Runs incidents'),
  ('00000000-0000-0000-0000-000000000005', 'OPERATIONS_ENGINEER','Executes approved recovery'),
  ('00000000-0000-0000-0000-000000000006', 'AUDITOR',             'Reviews evidence'),
  ('00000000-0000-0000-0000-000000000007', 'READ_ONLY',          'Observes dashboards');

INSERT INTO permissions (id, code, description) VALUES
  ('10000000-0000-0000-0000-000000000001', 'tenant.read',        'View tenant info'),
  ('10000000-0000-0000-0000-000000000002', 'tenant.write',       'Manage tenant settings'),
  ('10000000-0000-0000-0000-000000000003', 'org.read',           'View organizations'),
  ('10000000-0000-0000-0000-000000000004', 'org.write',          'Manage organizations'),
  ('10000000-0000-0000-0000-000000000005', 'user.read',          'List/view users'),
  ('10000000-0000-0000-0000-000000000006', 'user.write',         'Create/modify users'),
  ('10000000-0000-0000-0000-000000000007', 'asset.read',        'View assets and dependencies'),
  ('10000000-0000-0000-0000-000000000008', 'asset.write',       'Manage assets and dependencies'),
  ('10000000-0000-0000-0000-000000000009', 'incident.read',     'View incidents'),
  ('10000000-0000-0000-0000-000000000010', 'incident.write',    'Manage incidents'),
  ('10000000-0000-0000-0000-000000000011', 'recovery.execute',  'Execute approved recovery'),
  ('10000000-0000-0000-0000-000000000012', 'approval.decide',   'Approve/reject recovery'),
  ('10000000-0000-0000-0000-000000000013', 'audit.read',        'Read audit logs'),
  ('10000000-0000-0000-0000-000000000014', 'report.read',       'Read reports');

-- PLATFORM_ADMIN: everything.
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000001', id FROM permissions;

-- ORG_ADMIN: org/user/asset/incident/approval/report within own org.
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000002', id FROM permissions
WHERE code IN ('org.read','org.write','user.read','user.write','asset.read','asset.write',
               'incident.read','incident.write','approval.decide','report.read','audit.read');

-- BC_MANAGER
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000003', id FROM permissions
WHERE code IN ('org.read','user.read','asset.read','asset.write','incident.read','incident.write',
               'approval.decide','report.read','audit.read');

-- INCIDENT_MANAGER
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000004', id FROM permissions
WHERE code IN ('org.read','asset.read','incident.read','incident.write','report.read');

-- OPERATIONS_ENGINEER
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000005', id FROM permissions
WHERE code IN ('asset.read','incident.read','recovery.execute','report.read');

-- AUDITOR
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000006', id FROM permissions
WHERE code IN ('org.read','user.read','asset.read','incident.read','audit.read','report.read');

-- READ_ONLY
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000007', id FROM permissions
WHERE code IN ('asset.read','incident.read','report.read');
