-- V3: tenant_template schema - teams, accounts, contacts, relationships
-- Applied once here; provisioning function copies to tenant_{slug} schemas
-- ============================================================

CREATE SCHEMA IF NOT EXISTS tenant_template;

-- ============================================================
-- Teams
-- ============================================================
CREATE TABLE tenant_template.teams (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    team_type       VARCHAR(30)  NOT NULL DEFAULT 'SALES'
                                CHECK (team_type IN ('SALES','SUPPORT','ACCOUNT_MANAGEMENT','CUSTOM')),
    parent_team_id  UUID         REFERENCES tenant_template.teams(id),
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    metadata        JSONB        NOT NULL DEFAULT '{}',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID,
    updated_by      UUID,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMPTZ,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_teams_name UNIQUE (name)
);

CREATE INDEX idx_teams_parent   ON tenant_template.teams (parent_team_id) WHERE parent_team_id IS NOT NULL;
CREATE INDEX idx_teams_active   ON tenant_template.teams (is_active) WHERE is_deleted = FALSE;

CREATE TRIGGER trg_teams_updated_at
    BEFORE UPDATE ON tenant_template.teams
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Team Members (users belong to teams)
-- ============================================================
CREATE TABLE tenant_template.team_members (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id     UUID        NOT NULL REFERENCES tenant_template.teams(id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL,
    role        VARCHAR(30)  NOT NULL DEFAULT 'MEMBER'
                            CHECK (role IN ('LEADER','MEMBER')),
    joined_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_team_members UNIQUE (team_id, user_id)
);

CREATE INDEX idx_team_members_user ON tenant_template.team_members (user_id);

-- ============================================================
-- Accounts
-- ============================================================
CREATE TABLE tenant_template.accounts (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    account_number      VARCHAR(20)  NOT NULL,
    name                VARCHAR(255) NOT NULL,
    account_type        VARCHAR(30)  NOT NULL DEFAULT 'PROSPECT'
                                    CHECK (account_type IN ('PROSPECT','CUSTOMER','PARTNER','VENDOR','COMPETITOR','OTHER')),
    industry_id         SMALLINT     REFERENCES crm_shared.industries(id),
    website             VARCHAR(500),
    phone               VARCHAR(30),
    employee_count      INT,
    annual_revenue      NUMERIC(18,2),
    currency_code       CHAR(3)      NOT NULL DEFAULT 'USD',
    country_iso2        CHAR(2)      REFERENCES crm_shared.countries(iso2),
    billing_street      TEXT,
    billing_city        VARCHAR(100),
    billing_state       VARCHAR(100),
    billing_postal_code VARCHAR(20),
    billing_country     CHAR(2),
    shipping_street     TEXT,
    shipping_city       VARCHAR(100),
    shipping_state      VARCHAR(100),
    shipping_postal_code VARCHAR(20),
    shipping_country    CHAR(2),
    parent_account_id   UUID         REFERENCES tenant_template.accounts(id),
    owner_user_id       UUID,
    team_id             UUID         REFERENCES tenant_template.teams(id),
    sla_tier            VARCHAR(20)  NOT NULL DEFAULT 'STANDARD'
                                    CHECK (sla_tier IN ('STANDARD','PREMIUM','ENTERPRISE')),
    health_score        SMALLINT     CHECK (health_score BETWEEN 0 AND 100),
    tags                TEXT[]       NOT NULL DEFAULT '{}',
    custom_fields       JSONB        NOT NULL DEFAULT '{}',
    description         TEXT,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    is_deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_accounts_account_number UNIQUE (account_number)
);

CREATE INDEX idx_accounts_name         ON tenant_template.accounts USING gin (name gin_trgm_ops);
CREATE INDEX idx_accounts_owner        ON tenant_template.accounts (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_team         ON tenant_template.accounts (team_id)      WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_type         ON tenant_template.accounts (account_type) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_industry     ON tenant_template.accounts (industry_id)  WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_parent       ON tenant_template.accounts (parent_account_id) WHERE parent_account_id IS NOT NULL;
CREATE INDEX idx_accounts_tags         ON tenant_template.accounts USING gin (tags);
CREATE INDEX idx_accounts_custom       ON tenant_template.accounts USING gin (custom_fields);

CREATE TRIGGER trg_accounts_updated_at
    BEFORE UPDATE ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Account Team Members
-- ============================================================
CREATE TABLE tenant_template.account_team_members (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id  UUID        NOT NULL REFERENCES tenant_template.accounts(id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL,
    role        VARCHAR(30)  NOT NULL DEFAULT 'MEMBER'
                            CHECK (role IN ('OWNER','COLLABORATOR','MEMBER')),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_account_team_members UNIQUE (account_id, user_id)
);

CREATE INDEX idx_atm_user ON tenant_template.account_team_members (user_id);

-- ============================================================
-- Contacts
-- ============================================================
CREATE TABLE tenant_template.contacts (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id          UUID         REFERENCES tenant_template.accounts(id),
    first_name          VARCHAR(100) NOT NULL,
    last_name           VARCHAR(100) NOT NULL,
    email               TEXT,                        -- PII: AES-256-GCM via pgcrypto at app layer
    email_hash          TEXT,                        -- SHA-256 for dedup lookups
    phone_mobile        TEXT,                        -- PII: encrypted at app layer
    phone_work          VARCHAR(30),
    title               VARCHAR(100),
    department          VARCHAR(100),
    linkedin_url        VARCHAR(500),
    twitter_handle      VARCHAR(100),
    mailing_street      TEXT,
    mailing_city        VARCHAR(100),
    mailing_state       VARCHAR(100),
    mailing_postal_code VARCHAR(20),
    mailing_country     CHAR(2),
    owner_user_id       UUID,
    lead_source         VARCHAR(50),
    do_not_contact      BOOLEAN      NOT NULL DEFAULT FALSE,
    preferred_channel   VARCHAR(20)  DEFAULT 'EMAIL'
                                    CHECK (preferred_channel IN ('EMAIL','PHONE','SMS','ANY')),
    timezone_id         SMALLINT     REFERENCES crm_shared.timezones(id),
    tags                TEXT[]       NOT NULL DEFAULT '{}',
    custom_fields       JSONB        NOT NULL DEFAULT '{}',
    description         TEXT,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    is_deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_contacts_account     ON tenant_template.contacts (account_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_contacts_email_hash  ON tenant_template.contacts (email_hash);
CREATE INDEX idx_contacts_owner       ON tenant_template.contacts (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_contacts_name        ON tenant_template.contacts USING gin
    ((first_name || ' ' || last_name) gin_trgm_ops);
CREATE INDEX idx_contacts_tags        ON tenant_template.contacts USING gin (tags);
CREATE INDEX idx_contacts_dnc         ON tenant_template.contacts (do_not_contact) WHERE is_deleted = FALSE;

CREATE TRIGGER trg_contacts_updated_at
    BEFORE UPDATE ON tenant_template.contacts
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Contact Relationships
-- ============================================================
CREATE TABLE tenant_template.contact_relationships (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id          UUID        NOT NULL REFERENCES tenant_template.contacts(id) ON DELETE CASCADE,
    related_contact_id  UUID        NOT NULL REFERENCES tenant_template.contacts(id) ON DELETE CASCADE,
    relationship_type   VARCHAR(50)  NOT NULL,
    is_primary          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_contact_relationships UNIQUE (contact_id, related_contact_id, relationship_type),
    CONSTRAINT chk_no_self_relationship CHECK (contact_id <> related_contact_id)
);

CREATE INDEX idx_cr_related ON tenant_template.contact_relationships (related_contact_id);

-- ============================================================
-- Consent Events (GDPR / data privacy)
-- ============================================================
CREATE TABLE tenant_template.consent_events (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id      UUID        NOT NULL REFERENCES tenant_template.contacts(id) ON DELETE CASCADE,
    consent_type    VARCHAR(50)  NOT NULL
                                CHECK (consent_type IN ('EMAIL_MARKETING','SMS_MARKETING','PHONE_MARKETING',
                                                        'DATA_PROCESSING','DATA_SHARING','COOKIES','GENERAL')),
    granted         BOOLEAN      NOT NULL,
    source          VARCHAR(50)  NOT NULL DEFAULT 'MANUAL',
    ip_address      INET,
    user_agent      TEXT,
    legal_basis     VARCHAR(50),
    expires_at      TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID
);

CREATE INDEX idx_consent_contact ON tenant_template.consent_events (contact_id, consent_type);
CREATE INDEX idx_consent_type    ON tenant_template.consent_events (consent_type, granted);
