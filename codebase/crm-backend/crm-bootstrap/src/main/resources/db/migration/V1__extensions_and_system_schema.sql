-- V1: PostgreSQL extensions, crm_system schema, core platform tables
-- ============================================================

-- Required extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS btree_gin;
CREATE EXTENSION IF NOT EXISTS pgaudit;

-- Schemas
CREATE SCHEMA IF NOT EXISTS crm_system;
CREATE SCHEMA IF NOT EXISTS crm_shared;

-- Shared trigger function: auto-update updated_at on every mutation
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ============================================================
-- crm_system.tenants: one row per tenant organisation
-- ============================================================
CREATE TABLE crm_system.tenants (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    slug            VARCHAR(63)  NOT NULL,          -- used as schema suffix: tenant_{slug}
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                CHECK (status IN ('ACTIVE','SUSPENDED','TRIAL','CANCELLED')),
    plan_tier       VARCHAR(20)  NOT NULL DEFAULT 'STARTER'
                                CHECK (plan_tier IN ('STARTER','PROFESSIONAL','ENTERPRISE')),
    schema_name     VARCHAR(63)  NOT NULL,          -- e.g. tenant_acme
    max_users       INT          NOT NULL DEFAULT 5,
    storage_gb      INT          NOT NULL DEFAULT 10,
    features        JSONB        NOT NULL DEFAULT '{}',
    metadata        JSONB        NOT NULL DEFAULT '{}',
    trial_ends_at   TIMESTAMPTZ,
    suspended_at    TIMESTAMPTZ,
    suspended_reason TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_tenants_slug        UNIQUE (slug),
    CONSTRAINT uq_tenants_schema_name UNIQUE (schema_name)
);

CREATE INDEX idx_tenants_status    ON crm_system.tenants (status);
CREATE INDEX idx_tenants_plan_tier ON crm_system.tenants (plan_tier);

CREATE TRIGGER trg_tenants_updated_at
    BEFORE UPDATE ON crm_system.tenants
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- crm_system.platform_users: super-admin / support users
-- ============================================================
CREATE TABLE crm_system.platform_users (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    email           TEXT        NOT NULL,
    password_hash   TEXT        NOT NULL,
    full_name       VARCHAR(255),
    role            VARCHAR(30)  NOT NULL DEFAULT 'SUPPORT'
                                CHECK (role IN ('SUPER_ADMIN','SUPPORT','BILLING_ADMIN')),
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_platform_users_email UNIQUE (email)
);

CREATE TRIGGER trg_platform_users_updated_at
    BEFORE UPDATE ON crm_system.platform_users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- pgaudit configuration
-- ============================================================
ALTER SYSTEM SET pgaudit.log = 'write, ddl, role, misc_set';
SELECT pg_reload_conf();
