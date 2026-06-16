# Enterprise CRM Platform — PostgreSQL DDL Schema

Complete PostgreSQL 15 schema for the Enterprise CRM platform.

```sql
-- =============================================================================
--  ENTERPRISE CRM PLATFORM — PostgreSQL DDL
--  Modules: Lead & Opportunity Management | Account & Contact Management
--           Activity & Communication Management
--
--  Architecture:  Schema-per-tenant multi-tenancy
--  PG Version:    PostgreSQL 15+
--  Conventions:
--    • Every tenant gets an isolated schema:  tenant_{uuid}
--    • crm_shared  schema holds cross-tenant lookup / enum tables
--    • crm_system  schema holds tenant registry and platform tables
--    • All PKs are UUIDs (gen_random_uuid())
--    • Every table carries: created_at, updated_at, created_by, updated_by
--    • History tables (_history) capture row-level change snapshots via triggers
--    • Audit tables (_audit) capture field-level diffs as JSONB for compliance
--    • Soft-delete via deleted_at / is_deleted; hard-purge via separate job
--    • Indexes named:  idx_{table}_{col(s)}[_{type}]
-- =============================================================================


-- =============================================================================
-- 0. EXTENSIONS
-- =============================================================================
CREATE EXTENSION IF NOT EXISTS "pgcrypto";       -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS "pg_trgm";        -- trigram indexes for fuzzy search
CREATE EXTENSION IF NOT EXISTS "btree_gin";      -- GIN on scalar columns
CREATE EXTENSION IF NOT EXISTS "unaccent";       -- accent-insensitive full-text search
CREATE EXTENSION IF NOT EXISTS "pg_stat_statements"; -- query performance monitoring


-- =============================================================================
-- 1. SYSTEM SCHEMA  (platform-wide, not per-tenant)
-- =============================================================================
CREATE SCHEMA IF NOT EXISTS crm_system;
CREATE SCHEMA IF NOT EXISTS crm_shared;

SET search_path = crm_system, public;

-- ---------------------------------------------------------------------------
-- 1.1  Tenant Registry
-- ---------------------------------------------------------------------------
CREATE TABLE crm_system.tenants (
    tenant_id           UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_slug         VARCHAR(100)    NOT NULL UNIQUE,          -- used as schema name suffix
    tenant_name         VARCHAR(255)    NOT NULL,
    plan_tier           VARCHAR(50)     NOT NULL DEFAULT 'professional'
                                        CHECK (plan_tier IN ('starter','professional','enterprise')),
    data_residency      VARCHAR(20)     NOT NULL DEFAULT 'us'
                                        CHECK (data_residency IN ('us','eu','apac','ca')),
    schema_name         VARCHAR(100)    NOT NULL UNIQUE,          -- e.g. tenant_abc123
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    trial_ends_at       TIMESTAMPTZ,
    contract_start_at   TIMESTAMPTZ,
    contract_end_at     TIMESTAMPTZ,
    max_users           INT             NOT NULL DEFAULT 50,
    max_storage_gb      INT             NOT NULL DEFAULT 10,
    custom_domain       VARCHAR(255),
    sso_provider        VARCHAR(100),
    metadata            JSONB           NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID
);

CREATE INDEX idx_tenants_slug         ON crm_system.tenants (tenant_slug);
CREATE INDEX idx_tenants_active       ON crm_system.tenants (is_active) WHERE is_active = TRUE;
CREATE INDEX idx_tenants_plan         ON crm_system.tenants (plan_tier);

-- ---------------------------------------------------------------------------
-- 1.2  Platform Users  (authentication layer — references per-tenant contacts)
-- ---------------------------------------------------------------------------
CREATE TABLE crm_system.platform_users (
    user_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID            NOT NULL REFERENCES crm_system.tenants(tenant_id) ON DELETE CASCADE,
    email               VARCHAR(320)    NOT NULL,
    email_verified      BOOLEAN         NOT NULL DEFAULT FALSE,
    password_hash       TEXT,                                    -- NULL for SSO-only users
    full_name           VARCHAR(255)    NOT NULL,
    avatar_url          TEXT,
    locale              VARCHAR(10)     NOT NULL DEFAULT 'en-US',
    timezone            VARCHAR(100)    NOT NULL DEFAULT 'UTC',
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    is_super_admin      BOOLEAN         NOT NULL DEFAULT FALSE,
    last_login_at       TIMESTAMPTZ,
    last_login_ip       INET,
    failed_login_count  SMALLINT        NOT NULL DEFAULT 0,
    locked_until        TIMESTAMPTZ,
    mfa_enabled         BOOLEAN         NOT NULL DEFAULT FALSE,
    mfa_secret_enc      TEXT,                                    -- encrypted TOTP secret
    sso_provider_id     VARCHAR(255),
    sso_subject         VARCHAR(500),
    metadata            JSONB           NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    deleted_at          TIMESTAMPTZ,
    UNIQUE (tenant_id, email)
);

CREATE INDEX idx_platform_users_tenant      ON crm_system.platform_users (tenant_id);
CREATE INDEX idx_platform_users_email       ON crm_system.platform_users (email);
CREATE INDEX idx_platform_users_active      ON crm_system.platform_users (tenant_id, is_active)
                                             WHERE is_active = TRUE AND deleted_at IS NULL;
CREATE INDEX idx_platform_users_sso         ON crm_system.platform_users (sso_provider_id, sso_subject)
                                             WHERE sso_provider_id IS NOT NULL;


-- =============================================================================
-- 2. SHARED / LOOKUP SCHEMA  (reference data shared across tenants)
-- =============================================================================
SET search_path = crm_shared, public;

CREATE TABLE crm_shared.industries (
    industry_id         SMALLINT        PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    name                VARCHAR(100)    NOT NULL UNIQUE,
    parent_id           SMALLINT        REFERENCES crm_shared.industries(industry_id),
    sic_code            VARCHAR(10),
    naics_code          VARCHAR(10),
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE
);

CREATE TABLE crm_shared.countries (
    country_code        CHAR(2)         PRIMARY KEY,             -- ISO 3166-1 alpha-2
    country_name        VARCHAR(100)    NOT NULL,
    region              VARCHAR(50),
    sub_region          VARCHAR(50),
    dialing_code        VARCHAR(10),
    currency_code       CHAR(3),
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE
);

CREATE TABLE crm_shared.currencies (
    currency_code       CHAR(3)         PRIMARY KEY,
    currency_name       VARCHAR(100)    NOT NULL,
    symbol              VARCHAR(5),
    decimal_places      SMALLINT        NOT NULL DEFAULT 2,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE
);

CREATE TABLE crm_shared.timezones (
    timezone_id         VARCHAR(100)    PRIMARY KEY,             -- IANA tz name
    utc_offset_minutes  SMALLINT        NOT NULL,
    display_name        VARCHAR(150)    NOT NULL,
    is_dst_observed     BOOLEAN         NOT NULL DEFAULT FALSE
);


-- =============================================================================
-- 3. TENANT SCHEMA TEMPLATE
--    The DDL below is executed inside each tenant's isolated schema.
--    Replace {SCHEMA} with the actual schema name (e.g. tenant_acme).
--    A schema-creation function at the end automates this.
-- =============================================================================

-- For documentation clarity, examples use literal schema "tenant_template".
-- The crm_system.provision_tenant() function executes this DDL dynamically.

CREATE SCHEMA IF NOT EXISTS tenant_template;
SET search_path = tenant_template, crm_shared, public;


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE A: ACCOUNT & CONTACT MANAGEMENT
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- A.1  Roles / Teams
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.teams (
    team_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(200)    NOT NULL,
    description         TEXT,
    team_type           VARCHAR(50)     NOT NULL DEFAULT 'sales'
                                        CHECK (team_type IN ('sales','service','marketing','partner','executive')),
    parent_team_id      UUID            REFERENCES tenant_template.teams(team_id),
    manager_user_id     UUID            NOT NULL,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    metadata            JSONB           NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ
);

CREATE INDEX idx_teams_manager         ON tenant_template.teams (manager_user_id);
CREATE INDEX idx_teams_parent          ON tenant_template.teams (parent_team_id) WHERE parent_team_id IS NOT NULL;
CREATE INDEX idx_teams_active          ON tenant_template.teams (is_active) WHERE is_active = TRUE AND deleted_at IS NULL;


-- ---------------------------------------------------------------------------
-- A.2  Accounts
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.accounts (
    account_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Identity
    name                VARCHAR(500)    NOT NULL,
    name_normalized     TEXT            GENERATED ALWAYS AS (lower(trim(name))) STORED,
    account_number      VARCHAR(100),
    type                VARCHAR(50)     NOT NULL DEFAULT 'prospect'
                                        CHECK (type IN ('prospect','customer','partner','competitor','reseller','vendor','other')),
    status              VARCHAR(50)     NOT NULL DEFAULT 'active'
                                        CHECK (status IN ('active','inactive','churned','suspended','pending_renewal')),

    -- Hierarchy
    parent_account_id   UUID            REFERENCES tenant_template.accounts(account_id),
    ultimate_parent_id  UUID            REFERENCES tenant_template.accounts(account_id),

    -- Classification
    industry_id         SMALLINT        REFERENCES crm_shared.industries(industry_id),
    sub_industry        VARCHAR(150),
    employee_count      INT,
    employee_band       VARCHAR(30)     -- '1-10','11-50','51-200','201-500','501-2000','2001-10000','10000+'
                                        CHECK (employee_band IN ('1-10','11-50','51-200','201-500','501-2000','2001-10000','10000+')),
    annual_revenue      NUMERIC(20,2),
    annual_revenue_currency CHAR(3)     REFERENCES crm_shared.currencies(currency_code),
    fiscal_year_end     SMALLINT        CHECK (fiscal_year_end BETWEEN 1 AND 12), -- month

    -- Location
    billing_street      VARCHAR(500),
    billing_city        VARCHAR(200),
    billing_state       VARCHAR(200),
    billing_postal_code VARCHAR(30),
    billing_country     CHAR(2)         REFERENCES crm_shared.countries(country_code),
    shipping_street     VARCHAR(500),
    shipping_city       VARCHAR(200),
    shipping_state      VARCHAR(200),
    shipping_postal_code VARCHAR(30),
    shipping_country    CHAR(2)         REFERENCES crm_shared.countries(country_code),
    geo_lat             DECIMAL(10,7),
    geo_lng             DECIMAL(10,7),

    -- Contact Info
    website             VARCHAR(2048),
    domain              VARCHAR(255),                           -- extracted from website for dedup
    phone               VARCHAR(50),
    fax                 VARCHAR(50),
    linkedin_url        VARCHAR(2048),
    twitter_handle      VARCHAR(100),

    -- Ownership
    owner_user_id       UUID            NOT NULL,
    team_id             UUID            REFERENCES tenant_template.teams(team_id),

    -- Scoring & Health
    health_score        SMALLINT        CHECK (health_score BETWEEN 0 AND 100),
    health_score_updated_at TIMESTAMPTZ,
    churn_risk_score    SMALLINT        CHECK (churn_risk_score BETWEEN 0 AND 100),
    nps_score           SMALLINT        CHECK (nps_score BETWEEN -100 AND 100),
    arr                 NUMERIC(20,2),
    arr_currency        CHAR(3)         REFERENCES crm_shared.currencies(currency_code),
    mrr                 NUMERIC(20,2),

    -- Enrichment
    enrichment_source   VARCHAR(100),   -- 'clearbit','zoominfo','manual'
    enrichment_at       TIMESTAMPTZ,
    enrichment_data     JSONB           NOT NULL DEFAULT '{}',

    -- Duplicate Detection
    dedup_fingerprint   VARCHAR(64),    -- SHA-256 of normalized key fields

    -- Compliance
    data_processing_agreement BOOLEAN  NOT NULL DEFAULT FALSE,
    dpa_signed_at       TIMESTAMPTZ,
    do_not_contact      BOOLEAN         NOT NULL DEFAULT FALSE,

    -- Misc
    description         TEXT,
    sic_code            VARCHAR(10),
    naics_code          VARCHAR(10),
    duns_number         VARCHAR(20),
    custom_fields       JSONB           NOT NULL DEFAULT '{}',
    tags                TEXT[]          NOT NULL DEFAULT '{}',
    metadata            JSONB           NOT NULL DEFAULT '{}',

    -- Audit
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    version             INT             NOT NULL DEFAULT 1
);

-- Core lookup indexes
CREATE INDEX idx_accounts_name_trgm         ON tenant_template.accounts USING GIN (name_normalized gin_trgm_ops);
CREATE INDEX idx_accounts_type_status       ON tenant_template.accounts (type, status) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_owner             ON tenant_template.accounts (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_team              ON tenant_template.accounts (team_id) WHERE team_id IS NOT NULL;
CREATE INDEX idx_accounts_parent            ON tenant_template.accounts (parent_account_id) WHERE parent_account_id IS NOT NULL;
CREATE INDEX idx_accounts_ultimate_parent   ON tenant_template.accounts (ultimate_parent_id) WHERE ultimate_parent_id IS NOT NULL;
CREATE INDEX idx_accounts_domain            ON tenant_template.accounts (domain) WHERE domain IS NOT NULL;
CREATE INDEX idx_accounts_dedup             ON tenant_template.accounts (dedup_fingerprint) WHERE dedup_fingerprint IS NOT NULL;
CREATE INDEX idx_accounts_industry          ON tenant_template.accounts (industry_id) WHERE industry_id IS NOT NULL;
CREATE INDEX idx_accounts_health_score      ON tenant_template.accounts (health_score DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_churn_risk        ON tenant_template.accounts (churn_risk_score DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_arr               ON tenant_template.accounts (arr DESC NULLS LAST) WHERE is_deleted = FALSE;
CREATE INDEX idx_accounts_created_at        ON tenant_template.accounts (created_at DESC);
CREATE INDEX idx_accounts_tags              ON tenant_template.accounts USING GIN (tags);
CREATE INDEX idx_accounts_custom_fields     ON tenant_template.accounts USING GIN (custom_fields);
CREATE INDEX idx_accounts_country           ON tenant_template.accounts (billing_country) WHERE billing_country IS NOT NULL;

-- Full-text search
CREATE INDEX idx_accounts_fts               ON tenant_template.accounts USING GIN (
    to_tsvector('english', coalesce(name,'') || ' ' || coalesce(website,'') || ' ' || coalesce(domain,''))
);

-- ---------------------------------------------------------------------------
-- A.2a  Account History
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.accounts_history (
    history_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id          UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),  -- Insert/Update/Delete
    version             INT             NOT NULL,
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    -- Full row snapshot at time of change
    row_data            JSONB           NOT NULL
);

CREATE INDEX idx_accounts_history_account   ON tenant_template.accounts_history (account_id, changed_at DESC);
CREATE INDEX idx_accounts_history_changed   ON tenant_template.accounts_history (changed_at DESC);

-- ---------------------------------------------------------------------------
-- A.2b  Account Audit (field-level diff for compliance)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.accounts_audit (
    audit_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id          UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    user_agent          TEXT,
    field_diffs         JSONB           NOT NULL,   -- [{"field":"name","old":"Acme","new":"Acme Corp"}]
    change_source       VARCHAR(50)     NOT NULL DEFAULT 'user_ui'
                                        CHECK (change_source IN ('user_ui','api','import','automation','system','migration'))
);

CREATE INDEX idx_accounts_audit_account     ON tenant_template.accounts_audit (account_id, changed_at DESC);
CREATE INDEX idx_accounts_audit_user        ON tenant_template.accounts_audit (changed_by, changed_at DESC);
CREATE INDEX idx_accounts_audit_changed     ON tenant_template.accounts_audit (changed_at DESC);
CREATE INDEX idx_accounts_audit_source      ON tenant_template.accounts_audit (change_source);


-- ---------------------------------------------------------------------------
-- A.3  Contacts
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.contacts (
    contact_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Identity
    salutation          VARCHAR(20),
    first_name          VARCHAR(200)    NOT NULL,
    last_name           VARCHAR(200)    NOT NULL,
    full_name           VARCHAR(500)    GENERATED ALWAYS AS (
                                            trim(coalesce(salutation,'') || ' ' || first_name || ' ' || last_name)
                                        ) STORED,
    full_name_normalized TEXT           GENERATED ALWAYS AS (
                                            lower(trim(first_name || ' ' || last_name))
                                        ) STORED,

    -- Account Link
    account_id          UUID            REFERENCES tenant_template.accounts(account_id) ON DELETE SET NULL,

    -- Professional
    job_title           VARCHAR(300),
    department          VARCHAR(200),
    seniority_level     VARCHAR(50)     CHECK (seniority_level IN (
                                            'c_suite','vp','director','manager','individual_contributor','intern','unknown')),
    decision_maker_role VARCHAR(50)     CHECK (decision_maker_role IN (
                                            'economic_buyer','technical_buyer','champion','influencer','end_user','blocker','unknown')),

    -- Contact Info
    email               VARCHAR(320),
    email_secondary     VARCHAR(320),
    email_opt_out       BOOLEAN         NOT NULL DEFAULT FALSE,
    email_bounced       BOOLEAN         NOT NULL DEFAULT FALSE,
    email_bounced_at    TIMESTAMPTZ,
    phone_mobile        VARCHAR(50),
    phone_work          VARCHAR(50),
    phone_home          VARCHAR(50),
    phone_fax           VARCHAR(50),
    phone_opt_out       BOOLEAN         NOT NULL DEFAULT FALSE,

    -- Location
    mailing_street      VARCHAR(500),
    mailing_city        VARCHAR(200),
    mailing_state       VARCHAR(200),
    mailing_postal_code VARCHAR(30),
    mailing_country     CHAR(2)         REFERENCES crm_shared.countries(country_code),

    -- Social
    linkedin_url        VARCHAR(2048),
    twitter_handle      VARCHAR(100),
    github_username     VARCHAR(100),

    -- Preferences
    preferred_language  VARCHAR(10),
    preferred_contact_method VARCHAR(20) DEFAULT 'email'
                                        CHECK (preferred_contact_method IN ('email','phone','linkedin','sms','postal')),
    timezone            VARCHAR(100),
    do_not_contact      BOOLEAN         NOT NULL DEFAULT FALSE,
    do_not_call         BOOLEAN         NOT NULL DEFAULT FALSE,

    -- Status
    contact_status      VARCHAR(50)     NOT NULL DEFAULT 'active'
                                        CHECK (contact_status IN ('active','inactive','deceased','unsubscribed','bounced')),

    -- Ownership
    owner_user_id       UUID            NOT NULL,
    team_id             UUID            REFERENCES tenant_template.teams(team_id),

    -- Scoring
    engagement_score    SMALLINT        CHECK (engagement_score BETWEEN 0 AND 100),

    -- Enrichment
    enrichment_source   VARCHAR(100),
    enrichment_at       TIMESTAMPTZ,
    enrichment_data     JSONB           NOT NULL DEFAULT '{}',

    -- Duplicate Detection
    dedup_fingerprint   VARCHAR(64),

    -- Consent (GDPR/CCPA)
    gdpr_consent        BOOLEAN,
    gdpr_consent_at     TIMESTAMPTZ,
    gdpr_consent_source VARCHAR(200),
    ccpa_opt_out        BOOLEAN         NOT NULL DEFAULT FALSE,
    ccpa_opt_out_at     TIMESTAMPTZ,

    -- Misc
    description         TEXT,
    birthdate           DATE,
    custom_fields       JSONB           NOT NULL DEFAULT '{}',
    tags                TEXT[]          NOT NULL DEFAULT '{}',
    metadata            JSONB           NOT NULL DEFAULT '{}',

    -- Audit
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    version             INT             NOT NULL DEFAULT 1
);

CREATE UNIQUE INDEX idx_contacts_email_unique       ON tenant_template.contacts (lower(email))
                                                     WHERE email IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_contacts_fullname_trgm             ON tenant_template.contacts USING GIN (full_name_normalized gin_trgm_ops);
CREATE INDEX idx_contacts_account                   ON tenant_template.contacts (account_id) WHERE account_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_contacts_owner                     ON tenant_template.contacts (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_contacts_email                     ON tenant_template.contacts (lower(email)) WHERE email IS NOT NULL;
CREATE INDEX idx_contacts_phone_mobile              ON tenant_template.contacts (phone_mobile) WHERE phone_mobile IS NOT NULL;
CREATE INDEX idx_contacts_dedup                     ON tenant_template.contacts (dedup_fingerprint) WHERE dedup_fingerprint IS NOT NULL;
CREATE INDEX idx_contacts_status                    ON tenant_template.contacts (contact_status) WHERE is_deleted = FALSE;
CREATE INDEX idx_contacts_seniority                 ON tenant_template.contacts (seniority_level) WHERE seniority_level IS NOT NULL;
CREATE INDEX idx_contacts_decision_maker            ON tenant_template.contacts (decision_maker_role) WHERE decision_maker_role IS NOT NULL;
CREATE INDEX idx_contacts_tags                      ON tenant_template.contacts USING GIN (tags);
CREATE INDEX idx_contacts_custom_fields             ON tenant_template.contacts USING GIN (custom_fields);
CREATE INDEX idx_contacts_created_at                ON tenant_template.contacts (created_at DESC);
CREATE INDEX idx_contacts_fts                       ON tenant_template.contacts USING GIN (
    to_tsvector('english',
        coalesce(first_name,'') || ' ' || coalesce(last_name,'') || ' ' ||
        coalesce(email,'') || ' ' || coalesce(job_title,'') || ' ' || coalesce(department,''))
);

-- ---------------------------------------------------------------------------
-- A.3a  Contacts History & Audit
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.contacts_history (
    history_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id          UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    version             INT             NOT NULL,
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    row_data            JSONB           NOT NULL
);

CREATE INDEX idx_contacts_history_contact       ON tenant_template.contacts_history (contact_id, changed_at DESC);
CREATE INDEX idx_contacts_history_changed       ON tenant_template.contacts_history (changed_at DESC);

CREATE TABLE tenant_template.contacts_audit (
    audit_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id          UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    user_agent          TEXT,
    field_diffs         JSONB           NOT NULL,
    change_source       VARCHAR(50)     NOT NULL DEFAULT 'user_ui'
                                        CHECK (change_source IN ('user_ui','api','import','automation','system','migration'))
);

CREATE INDEX idx_contacts_audit_contact         ON tenant_template.contacts_audit (contact_id, changed_at DESC);
CREATE INDEX idx_contacts_audit_user            ON tenant_template.contacts_audit (changed_by, changed_at DESC);
CREATE INDEX idx_contacts_audit_changed         ON tenant_template.contacts_audit (changed_at DESC);

-- ---------------------------------------------------------------------------
-- A.4  Contact Relationships  (org-chart / influence map)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.contact_relationships (
    relationship_id     UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    contact_id          UUID            NOT NULL REFERENCES tenant_template.contacts(contact_id) ON DELETE CASCADE,
    related_contact_id  UUID            NOT NULL REFERENCES tenant_template.contacts(contact_id) ON DELETE CASCADE,
    relationship_type   VARCHAR(50)     NOT NULL
                                        CHECK (relationship_type IN ('reports_to','peer','mentor','sponsor','influencer','blocker','decision_maker','economic_buyer')),
    strength            SMALLINT        CHECK (strength BETWEEN 1 AND 5),
    notes               TEXT,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    UNIQUE (contact_id, related_contact_id, relationship_type),
    CHECK (contact_id <> related_contact_id)
);

CREATE INDEX idx_contact_rel_contact            ON tenant_template.contact_relationships (contact_id);
CREATE INDEX idx_contact_rel_related            ON tenant_template.contact_relationships (related_contact_id);
CREATE INDEX idx_contact_rel_type               ON tenant_template.contact_relationships (relationship_type);

-- ---------------------------------------------------------------------------
-- A.5  Account Team Members
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.account_team_members (
    member_id           UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id          UUID            NOT NULL REFERENCES tenant_template.accounts(account_id) ON DELETE CASCADE,
    user_id             UUID            NOT NULL,
    role                VARCHAR(100)    NOT NULL DEFAULT 'member',  -- 'owner','ae','se','csm','sdr','exec_sponsor'
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,
    access_level        VARCHAR(20)     NOT NULL DEFAULT 'read_write'
                                        CHECK (access_level IN ('read_only','read_write','admin')),
    start_date          DATE,
    end_date            DATE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    UNIQUE (account_id, user_id)
);

CREATE INDEX idx_account_team_account           ON tenant_template.account_team_members (account_id);
CREATE INDEX idx_account_team_user              ON tenant_template.account_team_members (user_id);


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE B: LEAD MANAGEMENT
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- B.1  Lead Sources (lookup, tenant-configurable)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.lead_sources (
    source_id           UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(200)    NOT NULL UNIQUE,
    category            VARCHAR(50)     CHECK (category IN ('inbound','outbound','partner','event','paid','organic','referral','other')),
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    sort_order          SMALLINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL
);

-- ---------------------------------------------------------------------------
-- B.2  Lead Scoring Models
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.lead_scoring_models (
    model_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(200)    NOT NULL,
    description         TEXT,
    model_type          VARCHAR(30)     NOT NULL DEFAULT 'rule_based'
                                        CHECK (model_type IN ('rule_based','ml_logistic','ml_gradient_boost','hybrid')),
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    is_default          BOOLEAN         NOT NULL DEFAULT FALSE,
    config              JSONB           NOT NULL DEFAULT '{}',   -- scoring weights / rules
    ml_model_version    VARCHAR(50),
    ml_model_uri        TEXT,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL
);

-- ---------------------------------------------------------------------------
-- B.3  Leads
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.leads (
    lead_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Identity
    salutation          VARCHAR(20),
    first_name          VARCHAR(200)    NOT NULL,
    last_name           VARCHAR(200)    NOT NULL,
    full_name           VARCHAR(500)    GENERATED ALWAYS AS (
                                            trim(coalesce(salutation,'') || ' ' || first_name || ' ' || last_name)
                                        ) STORED,

    -- Company Info
    company_name        VARCHAR(500),
    job_title           VARCHAR(300),
    department          VARCHAR(200),
    employee_count      INT,
    annual_revenue      NUMERIC(20,2),
    annual_revenue_currency CHAR(3)     REFERENCES crm_shared.currencies(currency_code),
    industry_id         SMALLINT        REFERENCES crm_shared.industries(industry_id),
    website             VARCHAR(2048),

    -- Contact Info
    email               VARCHAR(320),
    email_opt_out       BOOLEAN         NOT NULL DEFAULT FALSE,
    phone               VARCHAR(50),
    phone_mobile        VARCHAR(50),
    phone_opt_out       BOOLEAN         NOT NULL DEFAULT FALSE,

    -- Address
    street              VARCHAR(500),
    city                VARCHAR(200),
    state               VARCHAR(200),
    postal_code         VARCHAR(30),
    country             CHAR(2)         REFERENCES crm_shared.countries(country_code),

    -- Social
    linkedin_url        VARCHAR(2048),
    twitter_handle      VARCHAR(100),

    -- Lead Lifecycle
    status              VARCHAR(50)     NOT NULL DEFAULT 'new'
                                        CHECK (status IN ('new','open','working','nurturing','qualified',
                                                          'unqualified','converted','recycled','junk','do_not_contact')),
    rating              VARCHAR(20)     CHECK (rating IN ('hot','warm','cold','unrated')),
    priority            VARCHAR(20)     NOT NULL DEFAULT 'medium'
                                        CHECK (priority IN ('critical','high','medium','low')),

    -- Source & Attribution
    source_id           UUID            REFERENCES tenant_template.lead_sources(source_id),
    source_detail       VARCHAR(500),   -- e.g. campaign name, keyword
    utm_source          VARCHAR(255),
    utm_medium          VARCHAR(255),
    utm_campaign        VARCHAR(255),
    utm_term            VARCHAR(255),
    utm_content         VARCHAR(255),
    referrer_url        TEXT,
    first_touch_at      TIMESTAMPTZ,
    last_touch_at       TIMESTAMPTZ,
    touch_count         INT             NOT NULL DEFAULT 0,

    -- Scoring
    lead_score          SMALLINT        NOT NULL DEFAULT 0 CHECK (lead_score BETWEEN 0 AND 100),
    lead_score_updated_at TIMESTAMPTZ,
    scoring_model_id    UUID            REFERENCES tenant_template.lead_scoring_models(model_id),
    demographic_score   SMALLINT        CHECK (demographic_score BETWEEN 0 AND 100),
    behavioral_score    SMALLINT        CHECK (behavioral_score BETWEEN 0 AND 100),
    firmographic_score  SMALLINT        CHECK (firmographic_score BETWEEN 0 AND 100),
    conversion_probability DECIMAL(5,4) CHECK (conversion_probability BETWEEN 0 AND 1),
    predicted_deal_value NUMERIC(20,2),

    -- Qualification (BANT / MEDDIC)
    budget_confirmed    BOOLEAN,
    authority_confirmed BOOLEAN,
    need_confirmed      BOOLEAN,
    timeline_confirmed  BOOLEAN,
    qualification_score SMALLINT        CHECK (qualification_score BETWEEN 0 AND 100),
    qualification_notes TEXT,

    -- Ownership & Assignment
    owner_user_id       UUID            NOT NULL,
    assigned_at         TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    team_id             UUID            REFERENCES tenant_template.teams(team_id),
    previous_owner_id   UUID,

    -- Conversion
    is_converted        BOOLEAN         NOT NULL DEFAULT FALSE,
    converted_at        TIMESTAMPTZ,
    converted_by        UUID,
    converted_account_id  UUID          REFERENCES tenant_template.accounts(account_id),
    converted_contact_id  UUID          REFERENCES tenant_template.contacts(contact_id),

    -- Unqualification
    disqualified_at     TIMESTAMPTZ,
    disqualified_by     UUID,
    disqualification_reason VARCHAR(200),

    -- Duplicate Detection
    dedup_fingerprint   VARCHAR(64),

    -- Compliance
    gdpr_consent        BOOLEAN,
    gdpr_consent_at     TIMESTAMPTZ,
    gdpr_consent_source VARCHAR(200),

    -- Misc
    description         TEXT,
    custom_fields       JSONB           NOT NULL DEFAULT '{}',
    tags                TEXT[]          NOT NULL DEFAULT '{}',
    metadata            JSONB           NOT NULL DEFAULT '{}',

    -- Audit
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    version             INT             NOT NULL DEFAULT 1
);

CREATE INDEX idx_leads_status               ON tenant_template.leads (status) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_owner                ON tenant_template.leads (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_score_desc           ON tenant_template.leads (lead_score DESC) WHERE is_deleted = FALSE AND is_converted = FALSE;
CREATE INDEX idx_leads_converted            ON tenant_template.leads (is_converted, converted_at) WHERE is_converted = TRUE;
CREATE INDEX idx_leads_account              ON tenant_template.leads (converted_account_id) WHERE converted_account_id IS NOT NULL;
CREATE INDEX idx_leads_contact              ON tenant_template.leads (converted_contact_id) WHERE converted_contact_id IS NOT NULL;
CREATE INDEX idx_leads_source               ON tenant_template.leads (source_id) WHERE source_id IS NOT NULL;
CREATE INDEX idx_leads_dedup                ON tenant_template.leads (dedup_fingerprint) WHERE dedup_fingerprint IS NOT NULL;
CREATE INDEX idx_leads_email                ON tenant_template.leads (lower(email)) WHERE email IS NOT NULL;
CREATE INDEX idx_leads_company_trgm         ON tenant_template.leads USING GIN (lower(company_name) gin_trgm_ops);
CREATE INDEX idx_leads_fullname_trgm        ON tenant_template.leads USING GIN (full_name gin_trgm_ops);
CREATE INDEX idx_leads_created_at           ON tenant_template.leads (created_at DESC);
CREATE INDEX idx_leads_assigned_at          ON tenant_template.leads (assigned_at DESC);
CREATE INDEX idx_leads_priority_score       ON tenant_template.leads (priority, lead_score DESC) WHERE is_deleted = FALSE AND status NOT IN ('converted','junk');
CREATE INDEX idx_leads_utm_campaign         ON tenant_template.leads (utm_campaign) WHERE utm_campaign IS NOT NULL;
CREATE INDEX idx_leads_industry             ON tenant_template.leads (industry_id) WHERE industry_id IS NOT NULL;
CREATE INDEX idx_leads_tags                 ON tenant_template.leads USING GIN (tags);
CREATE INDEX idx_leads_custom_fields        ON tenant_template.leads USING GIN (custom_fields);
CREATE INDEX idx_leads_fts                  ON tenant_template.leads USING GIN (
    to_tsvector('english',
        coalesce(first_name,'') || ' ' || coalesce(last_name,'') || ' ' ||
        coalesce(company_name,'') || ' ' || coalesce(email,'') || ' ' || coalesce(job_title,''))
);

-- ---------------------------------------------------------------------------
-- B.3a  Leads History & Audit
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.leads_history (
    history_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    lead_id             UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    version             INT             NOT NULL,
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    row_data            JSONB           NOT NULL
);

CREATE INDEX idx_leads_history_lead         ON tenant_template.leads_history (lead_id, changed_at DESC);
CREATE INDEX idx_leads_history_changed      ON tenant_template.leads_history (changed_at DESC);

CREATE TABLE tenant_template.leads_audit (
    audit_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    lead_id             UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    user_agent          TEXT,
    field_diffs         JSONB           NOT NULL,
    change_source       VARCHAR(50)     NOT NULL DEFAULT 'user_ui'
                                        CHECK (change_source IN ('user_ui','api','import','automation','system','migration'))
);

CREATE INDEX idx_leads_audit_lead           ON tenant_template.leads_audit (lead_id, changed_at DESC);
CREATE INDEX idx_leads_audit_user           ON tenant_template.leads_audit (changed_by, changed_at DESC);
CREATE INDEX idx_leads_audit_changed        ON tenant_template.leads_audit (changed_at DESC);

-- ---------------------------------------------------------------------------
-- B.4  Lead Score Log  (time-series score history for ML training)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.lead_score_log (
    score_log_id        UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    lead_id             UUID            NOT NULL REFERENCES tenant_template.leads(lead_id) ON DELETE CASCADE,
    scoring_model_id    UUID            REFERENCES tenant_template.lead_scoring_models(model_id),
    score_before        SMALLINT,
    score_after         SMALLINT        NOT NULL,
    demographic_score   SMALLINT,
    behavioral_score    SMALLINT,
    firmographic_score  SMALLINT,
    conversion_probability DECIMAL(5,4),
    score_reason        JSONB           NOT NULL DEFAULT '{}',  -- signal breakdown
    calculated_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    calculated_by       VARCHAR(50)     NOT NULL DEFAULT 'system'
);

CREATE INDEX idx_lead_score_log_lead        ON tenant_template.lead_score_log (lead_id, calculated_at DESC);
CREATE INDEX idx_lead_score_log_model       ON tenant_template.lead_score_log (scoring_model_id);

-- ---------------------------------------------------------------------------
-- B.5  Lead Assignment History
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.lead_assignment_history (
    assignment_id       UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    lead_id             UUID            NOT NULL REFERENCES tenant_template.leads(lead_id) ON DELETE CASCADE,
    assigned_from_user  UUID,
    assigned_to_user    UUID            NOT NULL,
    assigned_at         TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    assignment_reason   VARCHAR(200),   -- 'round_robin','territory','manual','escalation'
    assignment_rule_id  UUID,
    assigned_by         UUID            NOT NULL
);

CREATE INDEX idx_lead_assign_lead           ON tenant_template.lead_assignment_history (lead_id, assigned_at DESC);
CREATE INDEX idx_lead_assign_to_user        ON tenant_template.lead_assignment_history (assigned_to_user, assigned_at DESC);


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE C: OPPORTUNITY / PIPELINE MANAGEMENT
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- C.1  Pipelines  (per-team or global)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.pipelines (
    pipeline_id         UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(200)    NOT NULL,
    description         TEXT,
    currency_code       CHAR(3)         NOT NULL DEFAULT 'USD'
                                        REFERENCES crm_shared.currencies(currency_code),
    is_default          BOOLEAN         NOT NULL DEFAULT FALSE,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    team_id             UUID            REFERENCES tenant_template.teams(team_id),
    fiscal_year_start_month SMALLINT    DEFAULT 1 CHECK (fiscal_year_start_month BETWEEN 1 AND 12),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL
);

-- ---------------------------------------------------------------------------
-- C.2  Pipeline Stages
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.pipeline_stages (
    stage_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_id         UUID            NOT NULL REFERENCES tenant_template.pipelines(pipeline_id) ON DELETE CASCADE,
    name                VARCHAR(200)    NOT NULL,
    description         TEXT,
    stage_order         SMALLINT        NOT NULL,
    probability         SMALLINT        NOT NULL DEFAULT 0 CHECK (probability BETWEEN 0 AND 100),
    stage_type          VARCHAR(30)     NOT NULL DEFAULT 'open'
                                        CHECK (stage_type IN ('open','won','lost','abandoned')),
    is_won_stage        BOOLEAN         NOT NULL DEFAULT FALSE,
    is_lost_stage       BOOLEAN         NOT NULL DEFAULT FALSE,
    entry_criteria      JSONB           NOT NULL DEFAULT '{}',
    exit_criteria       JSONB           NOT NULL DEFAULT '{}',
    required_fields     TEXT[]          NOT NULL DEFAULT '{}',
    days_in_stage_warning INT,          -- alert if stuck longer than N days
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    UNIQUE (pipeline_id, stage_order)
);

CREATE INDEX idx_pipeline_stages_pipeline   ON tenant_template.pipeline_stages (pipeline_id, stage_order);

-- ---------------------------------------------------------------------------
-- C.3  Opportunities
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunities (
    opportunity_id      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Identity
    name                VARCHAR(500)    NOT NULL,

    -- Relationships
    account_id          UUID            NOT NULL REFERENCES tenant_template.accounts(account_id),
    primary_contact_id  UUID            REFERENCES tenant_template.contacts(contact_id),
    lead_id             UUID            REFERENCES tenant_template.leads(lead_id),  -- source lead

    -- Pipeline
    pipeline_id         UUID            NOT NULL REFERENCES tenant_template.pipelines(pipeline_id),
    stage_id            UUID            NOT NULL REFERENCES tenant_template.pipeline_stages(stage_id),
    stage_entered_at    TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    forecast_category   VARCHAR(50)     NOT NULL DEFAULT 'pipeline'
                                        CHECK (forecast_category IN ('pipeline','best_case','commit','closed_won','closed_lost','omitted')),

    -- Value
    amount              NUMERIC(20,2),
    amount_currency     CHAR(3)         NOT NULL DEFAULT 'USD'
                                        REFERENCES crm_shared.currencies(currency_code),
    amount_usd          NUMERIC(20,2),  -- normalized to USD for rollups
    recurring_amount    NUMERIC(20,2),
    recurring_type      VARCHAR(20)     CHECK (recurring_type IN ('monthly','quarterly','annual','one_time')),
    probability         SMALLINT        NOT NULL DEFAULT 0 CHECK (probability BETWEEN 0 AND 100),
    weighted_amount     NUMERIC(20,2)   GENERATED ALWAYS AS (
                                            CASE WHEN amount IS NOT NULL
                                            THEN (amount * probability / 100.0)
                                            ELSE NULL END
                                        ) STORED,
    expected_revenue    NUMERIC(20,2),
    contract_value      NUMERIC(20,2),  -- TCV for multi-year deals

    -- Timeline
    close_date          DATE            NOT NULL,
    predicted_close_date DATE,          -- AI-predicted
    created_date        DATE            NOT NULL DEFAULT CURRENT_DATE,
    qualification_date  DATE,
    proposal_date       DATE,

    -- Outcome
    is_closed           BOOLEAN         NOT NULL DEFAULT FALSE,
    is_won              BOOLEAN,
    closed_at           TIMESTAMPTZ,
    win_reason          VARCHAR(300),
    loss_reason         VARCHAR(300),
    loss_competitor     VARCHAR(200),
    loss_detail         TEXT,

    -- Ownership
    owner_user_id       UUID            NOT NULL,
    team_id             UUID            REFERENCES tenant_template.teams(team_id),

    -- Deal Metadata
    deal_type           VARCHAR(50)     CHECK (deal_type IN ('new_business','upsell','cross_sell','renewal','expansion','downgrade')),
    business_type       VARCHAR(50)     CHECK (business_type IN ('direct','channel','partner','self_serve')),
    product_category    VARCHAR(200),
    competitors         TEXT[]          NOT NULL DEFAULT '{}',

    -- Health & Scoring
    deal_health_score   SMALLINT        CHECK (deal_health_score BETWEEN 0 AND 100),
    risk_flags          TEXT[]          NOT NULL DEFAULT '{}',
    next_step           TEXT,
    next_step_date      DATE,

    -- Qualification (MEDDIC)
    meddic_metrics              TEXT,
    meddic_economic_buyer       TEXT,
    meddic_decision_criteria    TEXT,
    meddic_decision_process     TEXT,
    meddic_identify_pain        TEXT,
    meddic_champion             TEXT,

    -- Co-selling / Splits
    has_splits          BOOLEAN         NOT NULL DEFAULT FALSE,
    split_total_percent SMALLINT        CHECK (split_total_percent BETWEEN 0 AND 100),

    -- Misc
    description         TEXT,
    custom_fields       JSONB           NOT NULL DEFAULT '{}',
    tags                TEXT[]          NOT NULL DEFAULT '{}',
    metadata            JSONB           NOT NULL DEFAULT '{}',

    -- Audit
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    version             INT             NOT NULL DEFAULT 1
);

CREATE INDEX idx_opps_account               ON tenant_template.opportunities (account_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_owner                 ON tenant_template.opportunities (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_stage                 ON tenant_template.opportunities (stage_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_pipeline              ON tenant_template.opportunities (pipeline_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_close_date            ON tenant_template.opportunities (close_date) WHERE is_closed = FALSE AND is_deleted = FALSE;
CREATE INDEX idx_opps_forecast_category     ON tenant_template.opportunities (forecast_category) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_closed                ON tenant_template.opportunities (is_closed, is_won, closed_at) WHERE is_closed = TRUE;
CREATE INDEX idx_opps_amount_desc           ON tenant_template.opportunities (amount_usd DESC NULLS LAST) WHERE is_deleted = FALSE;
CREATE INDEX idx_opps_contact               ON tenant_template.opportunities (primary_contact_id) WHERE primary_contact_id IS NOT NULL;
CREATE INDEX idx_opps_lead                  ON tenant_template.opportunities (lead_id) WHERE lead_id IS NOT NULL;
CREATE INDEX idx_opps_team                  ON tenant_template.opportunities (team_id) WHERE team_id IS NOT NULL;
CREATE INDEX idx_opps_deal_type             ON tenant_template.opportunities (deal_type) WHERE deal_type IS NOT NULL;
CREATE INDEX idx_opps_health_score          ON tenant_template.opportunities (deal_health_score DESC) WHERE is_closed = FALSE AND is_deleted = FALSE;
CREATE INDEX idx_opps_name_trgm             ON tenant_template.opportunities USING GIN (lower(name) gin_trgm_ops);
CREATE INDEX idx_opps_tags                  ON tenant_template.opportunities USING GIN (tags);
CREATE INDEX idx_opps_custom_fields         ON tenant_template.opportunities USING GIN (custom_fields);
CREATE INDEX idx_opps_created_at            ON tenant_template.opportunities (created_at DESC);
-- Composite for pipeline board queries
CREATE INDEX idx_opps_pipeline_board        ON tenant_template.opportunities (pipeline_id, stage_id, owner_user_id)
                                             WHERE is_closed = FALSE AND is_deleted = FALSE;
-- Composite for forecasting queries
CREATE INDEX idx_opps_forecast              ON tenant_template.opportunities (pipeline_id, forecast_category, close_date)
                                             WHERE is_deleted = FALSE;

-- ---------------------------------------------------------------------------
-- C.3a  Opportunities History & Audit
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunities_history (
    history_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    version             INT             NOT NULL,
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    row_data            JSONB           NOT NULL
);

CREATE INDEX idx_opps_history_opp           ON tenant_template.opportunities_history (opportunity_id, changed_at DESC);
CREATE INDEX idx_opps_history_changed       ON tenant_template.opportunities_history (changed_at DESC);

CREATE TABLE tenant_template.opportunities_audit (
    audit_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    user_agent          TEXT,
    field_diffs         JSONB           NOT NULL,
    change_source       VARCHAR(50)     NOT NULL DEFAULT 'user_ui'
                                        CHECK (change_source IN ('user_ui','api','import','automation','system','migration'))
);

CREATE INDEX idx_opps_audit_opp             ON tenant_template.opportunities_audit (opportunity_id, changed_at DESC);
CREATE INDEX idx_opps_audit_user            ON tenant_template.opportunities_audit (changed_by, changed_at DESC);
CREATE INDEX idx_opps_audit_changed         ON tenant_template.opportunities_audit (changed_at DESC);

-- ---------------------------------------------------------------------------
-- C.4  Opportunity Stage History  (pipeline velocity / funnel analytics)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunity_stage_history (
    stage_history_id    UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE CASCADE,
    from_stage_id       UUID            REFERENCES tenant_template.pipeline_stages(stage_id),
    to_stage_id         UUID            NOT NULL REFERENCES tenant_template.pipeline_stages(stage_id),
    entered_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    exited_at           TIMESTAMPTZ,
    days_in_stage       INT             GENERATED ALWAYS AS (
                                            CASE WHEN exited_at IS NOT NULL
                                            THEN EXTRACT(DAY FROM exited_at - entered_at)::INT
                                            ELSE NULL END
                                        ) STORED,
    amount_at_entry     NUMERIC(20,2),
    probability_at_entry SMALLINT,
    moved_by            UUID            NOT NULL
);

CREATE INDEX idx_opp_stage_hist_opp         ON tenant_template.opportunity_stage_history (opportunity_id, entered_at DESC);
CREATE INDEX idx_opp_stage_hist_stage       ON tenant_template.opportunity_stage_history (to_stage_id, entered_at DESC);
CREATE INDEX idx_opp_stage_hist_active      ON tenant_template.opportunity_stage_history (opportunity_id)
                                             WHERE exited_at IS NULL;

-- ---------------------------------------------------------------------------
-- C.5  Opportunity Contacts  (many-to-many: all stakeholders on a deal)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunity_contacts (
    opp_contact_id      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE CASCADE,
    contact_id          UUID            NOT NULL REFERENCES tenant_template.contacts(contact_id) ON DELETE CASCADE,
    role                VARCHAR(100),   -- 'economic_buyer','champion','technical_evaluator'
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,
    influence_level     SMALLINT        CHECK (influence_level BETWEEN 1 AND 5),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    UNIQUE (opportunity_id, contact_id)
);

CREATE INDEX idx_opp_contacts_opp           ON tenant_template.opportunity_contacts (opportunity_id);
CREATE INDEX idx_opp_contacts_contact       ON tenant_template.opportunity_contacts (contact_id);

-- ---------------------------------------------------------------------------
-- C.6  Opportunity Team / Splits
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunity_team_members (
    opp_team_id         UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE CASCADE,
    user_id             UUID            NOT NULL,
    role                VARCHAR(100)    NOT NULL DEFAULT 'contributor',
    split_percent       SMALLINT        CHECK (split_percent BETWEEN 0 AND 100),
    access_level        VARCHAR(20)     NOT NULL DEFAULT 'read_write'
                                        CHECK (access_level IN ('read_only','read_write')),
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    UNIQUE (opportunity_id, user_id)
);

CREATE INDEX idx_opp_team_opp               ON tenant_template.opportunity_team_members (opportunity_id);
CREATE INDEX idx_opp_team_user              ON tenant_template.opportunity_team_members (user_id);

-- ---------------------------------------------------------------------------
-- C.7  Opportunity Products / Line Items
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.opportunity_line_items (
    line_item_id        UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id      UUID            NOT NULL REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE CASCADE,
    product_code        VARCHAR(100),
    product_name        VARCHAR(500)    NOT NULL,
    product_family      VARCHAR(200),
    quantity            NUMERIC(15,4)   NOT NULL DEFAULT 1,
    unit_price          NUMERIC(20,2),
    list_price          NUMERIC(20,2),
    discount_percent    DECIMAL(5,2),
    total_price         NUMERIC(20,2),
    recurring_price     NUMERIC(20,2),
    term_months         SMALLINT,
    start_date          DATE,
    end_date            DATE,
    description         TEXT,
    sort_order          SMALLINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL
);

CREATE INDEX idx_opp_line_items_opp         ON tenant_template.opportunity_line_items (opportunity_id);
CREATE INDEX idx_opp_line_items_product     ON tenant_template.opportunity_line_items (product_code) WHERE product_code IS NOT NULL;


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE D: ACTIVITY & COMMUNICATION MANAGEMENT
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- D.1  Activities  (polymorphic hub for all interaction types)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.activities (
    activity_id         UUID            PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Type
    activity_type       VARCHAR(50)     NOT NULL
                                        CHECK (activity_type IN (
                                            'email','call','meeting','task','note',
                                            'sms','linkedin_message','voicemail',
                                            'chat','video_call','demo','proposal_sent',
                                            'contract_sent','social_interaction','event_attendance',
                                            'web_visit','form_submission','document_viewed'
                                        )),

    -- Polymorphic parent: exactly ONE of these must be set (enforced by trigger)
    lead_id             UUID            REFERENCES tenant_template.leads(lead_id) ON DELETE CASCADE,
    contact_id          UUID            REFERENCES tenant_template.contacts(contact_id) ON DELETE SET NULL,
    account_id          UUID            REFERENCES tenant_template.accounts(account_id) ON DELETE SET NULL,
    opportunity_id      UUID            REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE SET NULL,

    -- Core Fields
    subject             VARCHAR(500),
    description         TEXT,
    body_html           TEXT,
    body_text           TEXT,
    direction           VARCHAR(10)     CHECK (direction IN ('inbound','outbound','internal')),
    status              VARCHAR(50)     NOT NULL DEFAULT 'completed'
                                        CHECK (status IN ('planned','in_progress','completed','cancelled','no_show','deferred')),
    priority            VARCHAR(20)     NOT NULL DEFAULT 'normal'
                                        CHECK (priority IN ('high','normal','low')),

    -- Timing
    activity_date       TIMESTAMPTZ,
    start_datetime      TIMESTAMPTZ,
    end_datetime        TIMESTAMPTZ,
    duration_seconds    INT,
    due_date            TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    reminder_at         TIMESTAMPTZ,

    -- Ownership & Participants
    owner_user_id       UUID            NOT NULL,
    assigned_to_user_id UUID,

    -- Source / Integration
    source_system       VARCHAR(100),   -- 'gmail','outlook','salesforce','manual'
    external_id         VARCHAR(500),   -- ID in the source system
    thread_id           VARCHAR(500),   -- email thread ID
    message_id          VARCHAR(1000),  -- RFC 2822 Message-ID

    -- Email-specific
    email_from          VARCHAR(320),
    email_to            TEXT[],
    email_cc            TEXT[],
    email_bcc           TEXT[],
    email_subject       VARCHAR(1000),
    open_count          INT             NOT NULL DEFAULT 0,
    click_count         INT             NOT NULL DEFAULT 0,
    reply_count         INT             NOT NULL DEFAULT 0,
    first_opened_at     TIMESTAMPTZ,
    last_opened_at      TIMESTAMPTZ,
    bounced             BOOLEAN         NOT NULL DEFAULT FALSE,
    bounce_type         VARCHAR(50),

    -- Call-specific
    call_duration_seconds INT,
    call_recording_url  TEXT,
    call_disposition    VARCHAR(100),   -- 'connected','voicemail','no_answer','busy','wrong_number'
    call_outcome        VARCHAR(100),
    voip_provider       VARCHAR(50),
    voip_call_sid       VARCHAR(200),
    transcript_url      TEXT,
    transcript_text     TEXT,
    sentiment_score     DECIMAL(4,3)    CHECK (sentiment_score BETWEEN -1 AND 1),
    sentiment_label     VARCHAR(20)     CHECK (sentiment_label IN ('positive','neutral','negative','mixed')),

    -- Meeting-specific
    meeting_type        VARCHAR(50)     CHECK (meeting_type IN ('discovery','demo','proposal','negotiation',
                                               'qbr','kickoff','check_in','internal','training','other')),
    meeting_location    VARCHAR(500),
    meeting_url         TEXT,           -- video conference link
    meeting_provider    VARCHAR(50),    -- 'zoom','teams','meet','webex'
    calendar_event_id   VARCHAR(500),
    attendee_count      SMALLINT,
    agenda              TEXT,
    meeting_notes       TEXT,
    ai_summary          TEXT,           -- LLM-generated meeting summary
    next_steps_extracted TEXT[],        -- AI-extracted action items

    -- AI / ML
    is_ai_enriched      BOOLEAN         NOT NULL DEFAULT FALSE,
    ai_enriched_at      TIMESTAMPTZ,
    predicted_next_action VARCHAR(200),
    engagement_signal_score SMALLINT    CHECK (engagement_signal_score BETWEEN 0 AND 100),

    -- Misc
    is_private          BOOLEAN         NOT NULL DEFAULT FALSE,
    custom_fields       JSONB           NOT NULL DEFAULT '{}',
    metadata            JSONB           NOT NULL DEFAULT '{}',

    -- Audit
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL,
    deleted_at          TIMESTAMPTZ,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    version             INT             NOT NULL DEFAULT 1
);

-- Core lookup
CREATE INDEX idx_activities_type_status     ON tenant_template.activities (activity_type, status) WHERE is_deleted = FALSE;
CREATE INDEX idx_activities_lead            ON tenant_template.activities (lead_id, activity_date DESC) WHERE lead_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_contact         ON tenant_template.activities (contact_id, activity_date DESC) WHERE contact_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_account         ON tenant_template.activities (account_id, activity_date DESC) WHERE account_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_opportunity     ON tenant_template.activities (opportunity_id, activity_date DESC) WHERE opportunity_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_owner           ON tenant_template.activities (owner_user_id, activity_date DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_activities_assigned        ON tenant_template.activities (assigned_to_user_id, due_date) WHERE assigned_to_user_id IS NOT NULL AND status NOT IN ('completed','cancelled');
CREATE INDEX idx_activities_date            ON tenant_template.activities (activity_date DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_activities_due             ON tenant_template.activities (due_date ASC) WHERE due_date IS NOT NULL AND status NOT IN ('completed','cancelled') AND is_deleted = FALSE;
-- Email threading
CREATE INDEX idx_activities_thread         ON tenant_template.activities (thread_id) WHERE thread_id IS NOT NULL;
CREATE INDEX idx_activities_external        ON tenant_template.activities (source_system, external_id) WHERE external_id IS NOT NULL;
-- Call analytics
CREATE INDEX idx_activities_call_sentiment  ON tenant_template.activities (sentiment_label, activity_date DESC)
                                             WHERE activity_type = 'call' AND sentiment_label IS NOT NULL;
-- Tasks dashboard
CREATE INDEX idx_activities_tasks           ON tenant_template.activities (owner_user_id, due_date, priority)
                                             WHERE activity_type = 'task' AND status NOT IN ('completed','cancelled') AND is_deleted = FALSE;
-- Timeline queries (all activity types for a record)
CREATE INDEX idx_activities_timeline_contact ON tenant_template.activities (contact_id, activity_type, activity_date DESC)
                                              WHERE contact_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_timeline_account ON tenant_template.activities (account_id, activity_type, activity_date DESC)
                                              WHERE account_id IS NOT NULL AND is_deleted = FALSE;
CREATE INDEX idx_activities_custom_fields    ON tenant_template.activities USING GIN (custom_fields);
CREATE INDEX idx_activities_fts              ON tenant_template.activities USING GIN (
    to_tsvector('english',
        coalesce(subject,'') || ' ' || coalesce(body_text,'') || ' ' ||
        coalesce(description,'') || ' ' || coalesce(meeting_notes,''))
);

-- ---------------------------------------------------------------------------
-- D.1a  Activities History & Audit
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.activities_history (
    history_id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id         UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    version             INT             NOT NULL,
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    row_data            JSONB           NOT NULL
);

CREATE INDEX idx_activities_history_act     ON tenant_template.activities_history (activity_id, changed_at DESC);
CREATE INDEX idx_activities_history_changed ON tenant_template.activities_history (changed_at DESC);

CREATE TABLE tenant_template.activities_audit (
    audit_id            UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id         UUID            NOT NULL,
    operation           CHAR(1)         NOT NULL CHECK (operation IN ('I','U','D')),
    changed_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    changed_by          UUID            NOT NULL,
    client_ip           INET,
    session_id          VARCHAR(100),
    user_agent          TEXT,
    field_diffs         JSONB           NOT NULL,
    change_source       VARCHAR(50)     NOT NULL DEFAULT 'user_ui'
                                        CHECK (change_source IN ('user_ui','api','import','automation','system','migration'))
);

CREATE INDEX idx_activities_audit_act       ON tenant_template.activities_audit (activity_id, changed_at DESC);
CREATE INDEX idx_activities_audit_user      ON tenant_template.activities_audit (changed_by, changed_at DESC);
CREATE INDEX idx_activities_audit_changed   ON tenant_template.activities_audit (changed_at DESC);

-- ---------------------------------------------------------------------------
-- D.2  Activity Participants  (attendees for meetings, CC recipients, etc.)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.activity_participants (
    participant_id      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id         UUID            NOT NULL REFERENCES tenant_template.activities(activity_id) ON DELETE CASCADE,
    participant_type    VARCHAR(20)     NOT NULL DEFAULT 'contact'
                                        CHECK (participant_type IN ('contact','user','lead','external')),
    contact_id          UUID            REFERENCES tenant_template.contacts(contact_id),
    user_id             UUID,
    lead_id             UUID            REFERENCES tenant_template.leads(lead_id),
    external_email      VARCHAR(320),
    external_name       VARCHAR(300),
    role                VARCHAR(50)     NOT NULL DEFAULT 'attendee'
                                        CHECK (role IN ('organizer','required_attendee','optional_attendee','cc','bcc','presenter','note_taker')),
    rsvp_status         VARCHAR(20)     CHECK (rsvp_status IN ('accepted','declined','tentative','no_response')),
    attended            BOOLEAN,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_activity_participants_act  ON tenant_template.activity_participants (activity_id);
CREATE INDEX idx_activity_participants_con  ON tenant_template.activity_participants (contact_id) WHERE contact_id IS NOT NULL;
CREATE INDEX idx_activity_participants_usr  ON tenant_template.activity_participants (user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_activity_participants_lead ON tenant_template.activity_participants (lead_id) WHERE lead_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- D.3  Activity Attachments
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.activity_attachments (
    attachment_id       UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id         UUID            NOT NULL REFERENCES tenant_template.activities(activity_id) ON DELETE CASCADE,
    file_name           VARCHAR(500)    NOT NULL,
    file_size_bytes     BIGINT,
    mime_type           VARCHAR(200),
    storage_bucket      VARCHAR(200),
    storage_key         TEXT            NOT NULL,
    storage_provider    VARCHAR(30)     NOT NULL DEFAULT 's3'
                                        CHECK (storage_provider IN ('s3','gcs','azure_blob','local')),
    checksum_sha256     VARCHAR(64),
    is_inline           BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL
);

CREATE INDEX idx_activity_attach_activity   ON tenant_template.activity_attachments (activity_id);

-- ---------------------------------------------------------------------------
-- D.4  Email Sync State  (per-mailbox sync cursor for integration)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.email_sync_state (
    sync_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID            NOT NULL,
    provider            VARCHAR(50)     NOT NULL CHECK (provider IN ('gmail','outlook','exchange','imap')),
    email_address       VARCHAR(320)    NOT NULL,
    sync_cursor         TEXT,           -- provider-specific: historyId (Gmail), deltaToken (Graph)
    last_sync_at        TIMESTAMPTZ,
    sync_status         VARCHAR(30)     NOT NULL DEFAULT 'idle'
                                        CHECK (sync_status IN ('idle','syncing','error','paused','disconnected')),
    error_message       TEXT,
    error_count         SMALLINT        NOT NULL DEFAULT 0,
    synced_message_count BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, provider, email_address)
);

CREATE INDEX idx_email_sync_user            ON tenant_template.email_sync_state (user_id);
CREATE INDEX idx_email_sync_status          ON tenant_template.email_sync_state (sync_status) WHERE sync_status NOT IN ('idle','disconnected');

-- ---------------------------------------------------------------------------
-- D.5  Tasks  (extended task model — subset of activities)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.tasks (
    task_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id         UUID            UNIQUE REFERENCES tenant_template.activities(activity_id) ON DELETE CASCADE,

    -- Context
    lead_id             UUID            REFERENCES tenant_template.leads(lead_id) ON DELETE CASCADE,
    contact_id          UUID            REFERENCES tenant_template.contacts(contact_id) ON DELETE SET NULL,
    account_id          UUID            REFERENCES tenant_template.accounts(account_id) ON DELETE SET NULL,
    opportunity_id      UUID            REFERENCES tenant_template.opportunities(opportunity_id) ON DELETE SET NULL,

    title               VARCHAR(500)    NOT NULL,
    description         TEXT,
    task_type           VARCHAR(50)     NOT NULL DEFAULT 'follow_up'
                                        CHECK (task_type IN ('follow_up','call_back','send_email','send_proposal',
                                               'schedule_meeting','research','data_entry','review','approval','other')),
    priority            VARCHAR(20)     NOT NULL DEFAULT 'normal'
                                        CHECK (priority IN ('critical','high','normal','low')),
    status              VARCHAR(30)     NOT NULL DEFAULT 'open'
                                        CHECK (status IN ('open','in_progress','completed','cancelled','deferred','waiting')),

    assigned_to         UUID            NOT NULL,
    assigned_by         UUID            NOT NULL,
    due_date            TIMESTAMPTZ     NOT NULL,
    reminder_at         TIMESTAMPTZ,
    completed_at        TIMESTAMPTZ,
    completed_by        UUID,
    estimated_minutes   INT,
    actual_minutes      INT,

    recurrence_rule     VARCHAR(500),   -- iCal RRULE string
    parent_task_id      UUID            REFERENCES tenant_template.tasks(task_id),
    sequence_order      SMALLINT,

    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL,
    updated_by          UUID            NOT NULL
);

CREATE INDEX idx_tasks_assigned             ON tenant_template.tasks (assigned_to, due_date) WHERE status NOT IN ('completed','cancelled');
CREATE INDEX idx_tasks_due_date             ON tenant_template.tasks (due_date ASC) WHERE status NOT IN ('completed','cancelled');
CREATE INDEX idx_tasks_lead                 ON tenant_template.tasks (lead_id) WHERE lead_id IS NOT NULL;
CREATE INDEX idx_tasks_contact              ON tenant_template.tasks (contact_id) WHERE contact_id IS NOT NULL;
CREATE INDEX idx_tasks_account              ON tenant_template.tasks (account_id) WHERE account_id IS NOT NULL;
CREATE INDEX idx_tasks_opportunity          ON tenant_template.tasks (opportunity_id) WHERE opportunity_id IS NOT NULL;
CREATE INDEX idx_tasks_parent               ON tenant_template.tasks (parent_task_id) WHERE parent_task_id IS NOT NULL;
CREATE INDEX idx_tasks_status_priority      ON tenant_template.tasks (status, priority, due_date);

-- ---------------------------------------------------------------------------
-- D.6  Sequences / Cadences  (multi-step nurture sequences)
-- ---------------------------------------------------------------------------
CREATE TABLE tenant_template.sequences (
    sequence_id         UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(300)    NOT NULL,
    description         TEXT,
    sequence_type       VARCHAR(50)     NOT NULL DEFAULT 'outbound'
                                        CHECK (sequence_type IN ('outbound','nurture','onboarding','renewal','win_back')),
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    owner_user_id       UUID            NOT NULL,
    step_count          SMALLINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    created_by          UUID            NOT NULL
);

CREATE TABLE tenant_template.sequence_steps (
    step_id             UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    sequence_id         UUID            NOT NULL REFERENCES tenant_template.sequences(sequence_id) ON DELETE CASCADE,
    step_number         SMALLINT        NOT NULL,
    step_type           VARCHAR(30)     NOT NULL CHECK (step_type IN ('email','call','linkedin','task','wait','sms')),
    wait_days           SMALLINT        NOT NULL DEFAULT 0,
    subject_template    VARCHAR(1000),
    body_template       TEXT,
    task_type           VARCHAR(50),
    call_script         TEXT,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    UNIQUE (sequence_id, step_number)
);

CREATE TABLE tenant_template.sequence_enrollments (
    enrollment_id       UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    sequence_id         UUID            NOT NULL REFERENCES tenant_template.sequences(sequence_id),
    lead_id             UUID            REFERENCES tenant_template.leads(lead_id) ON DELETE CASCADE,
    contact_id          UUID            REFERENCES tenant_template.contacts(contact_id) ON DELETE CASCADE,
    enrolled_by         UUID            NOT NULL,
    enrolled_at         TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    current_step        SMALLINT        NOT NULL DEFAULT 0,
    status              VARCHAR(30)     NOT NULL DEFAULT 'active'
                                        CHECK (status IN ('active','paused','completed','unenrolled','bounced','replied')),
    completed_at        TIMESTAMPTZ,
    unenrolled_at       TIMESTAMPTZ,
    unenroll_reason     VARCHAR(200),
    next_step_due_at    TIMESTAMPTZ,
    UNIQUE (sequence_id, lead_id),
    UNIQUE (sequence_id, contact_id),
    CHECK (lead_id IS NOT NULL OR contact_id IS NOT NULL)
);

CREATE INDEX idx_seq_enroll_sequence        ON tenant_template.sequence_enrollments (sequence_id, status);
CREATE INDEX idx_seq_enroll_lead            ON tenant_template.sequence_enrollments (lead_id) WHERE lead_id IS NOT NULL;
CREATE INDEX idx_seq_enroll_contact         ON tenant_template.sequence_enrollments (contact_id) WHERE contact_id IS NOT NULL;
CREATE INDEX idx_seq_enroll_next_step       ON tenant_template.sequence_enrollments (next_step_due_at)
                                             WHERE status = 'active' AND next_step_due_at IS NOT NULL;


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE E: TRIGGERS — HISTORY & AUDIT AUTOMATION
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- E.1  Generic History Trigger Function  (reusable for all main tables)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION tenant_template.fn_record_history()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_operation  CHAR(1);
    v_version    INT;
    v_row_data   JSONB;
BEGIN
    IF    TG_OP = 'INSERT' THEN v_operation := 'I'; v_version := 1;         v_row_data := to_jsonb(NEW);
    ELSIF TG_OP = 'UPDATE' THEN v_operation := 'U'; v_version := NEW.version; v_row_data := to_jsonb(NEW);
    ELSIF TG_OP = 'DELETE' THEN v_operation := 'D'; v_version := OLD.version; v_row_data := to_jsonb(OLD);
    END IF;

    -- Route to the correct history table based on the triggering table
    EXECUTE format(
        'INSERT INTO %I.%I (
            %I, operation, version, changed_at, changed_by, client_ip, session_id, row_data
         ) VALUES ($1, $2, $3, NOW(), $4, $5::inet, $6, $7)',
        TG_TABLE_SCHEMA,
        TG_TABLE_NAME || '_history',
        -- Primary key column name (first column of the source table)
        TG_ARGV[0]
    )
    USING
        CASE TG_OP WHEN 'DELETE' THEN (v_row_data->>(TG_ARGV[0]))::UUID
                   ELSE          (v_row_data->>(TG_ARGV[0]))::UUID END,
        v_operation,
        v_version,
        COALESCE(
            (CASE TG_OP WHEN 'DELETE' THEN OLD.updated_by ELSE NEW.updated_by END),
            '00000000-0000-0000-0000-000000000000'::UUID
        ),
        current_setting('app.client_ip',    TRUE),
        current_setting('app.session_id',   TRUE),
        v_row_data;

    IF TG_OP = 'DELETE' THEN RETURN OLD; ELSE RETURN NEW; END IF;
END;
$$;

-- ---------------------------------------------------------------------------
-- E.2  Generic Audit Trigger Function  (field-level diff)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION tenant_template.fn_record_audit()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_operation  CHAR(1);
    v_diffs      JSONB := '[]'::JSONB;
    v_old        JSONB;
    v_new        JSONB;
    v_key        TEXT;
    v_old_val    JSONB;
    v_new_val    JSONB;
BEGIN
    IF    TG_OP = 'INSERT' THEN v_operation := 'I'; v_old := '{}'::JSONB; v_new := to_jsonb(NEW);
    ELSIF TG_OP = 'UPDATE' THEN v_operation := 'U'; v_old := to_jsonb(OLD); v_new := to_jsonb(NEW);
    ELSIF TG_OP = 'DELETE' THEN v_operation := 'D'; v_old := to_jsonb(OLD); v_new := '{}'::JSONB;
    END IF;

    IF TG_OP = 'UPDATE' THEN
        -- Compute field-level diffs (exclude noise columns)
        FOR v_key IN
            SELECT key FROM jsonb_each(v_new)
            WHERE key NOT IN ('updated_at','version','metadata')
        LOOP
            v_old_val := v_old->v_key;
            v_new_val := v_new->v_key;
            IF v_old_val IS DISTINCT FROM v_new_val THEN
                v_diffs := v_diffs || jsonb_build_object(
                    'field', v_key,
                    'old',   v_old_val,
                    'new',   v_new_val
                );
            END IF;
        END LOOP;
        -- Skip if nothing changed
        IF jsonb_array_length(v_diffs) = 0 THEN
            RETURN NEW;
        END IF;
    ELSE
        v_diffs := jsonb_build_array(jsonb_build_object('full_snapshot', v_new));
    END IF;

    EXECUTE format(
        'INSERT INTO %I.%I (
            %I, operation, changed_at, changed_by, client_ip, session_id,
            user_agent, field_diffs, change_source
         ) VALUES ($1, $2, NOW(), $3, $4::inet, $5, $6, $7, $8)',
        TG_TABLE_SCHEMA,
        TG_TABLE_NAME || '_audit',
        TG_ARGV[0]
    )
    USING
        (CASE TG_OP WHEN 'DELETE' THEN (v_old->>(TG_ARGV[0]))::UUID
                    ELSE               (v_new->>(TG_ARGV[0]))::UUID END),
        v_operation,
        COALESCE(
            (CASE TG_OP WHEN 'DELETE' THEN OLD.updated_by ELSE NEW.updated_by END),
            '00000000-0000-0000-0000-000000000000'::UUID
        ),
        current_setting('app.client_ip',      TRUE),
        current_setting('app.session_id',     TRUE),
        current_setting('app.user_agent',     TRUE),
        v_diffs,
        COALESCE(current_setting('app.change_source', TRUE), 'system');

    IF TG_OP = 'DELETE' THEN RETURN OLD; ELSE RETURN NEW; END IF;
END;
$$;

-- ---------------------------------------------------------------------------
-- E.3  updated_at auto-maintenance
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION tenant_template.fn_set_updated_at()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := NOW();
    IF TG_OP = 'UPDATE' THEN
        NEW.version := OLD.version + 1;
    END IF;
    RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------------
-- E.4  Wire up triggers for all main tables
-- ---------------------------------------------------------------------------

-- Accounts
CREATE TRIGGER trg_accounts_updated_at
    BEFORE UPDATE ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_set_updated_at();

CREATE TRIGGER trg_accounts_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_history('account_id');

CREATE TRIGGER trg_accounts_audit
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_audit('account_id');

-- Contacts
CREATE TRIGGER trg_contacts_updated_at
    BEFORE UPDATE ON tenant_template.contacts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_set_updated_at();

CREATE TRIGGER trg_contacts_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.contacts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_history('contact_id');

CREATE TRIGGER trg_contacts_audit
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.contacts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_audit('contact_id');

-- Leads
CREATE TRIGGER trg_leads_updated_at
    BEFORE UPDATE ON tenant_template.leads
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_set_updated_at();

CREATE TRIGGER trg_leads_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.leads
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_history('lead_id');

CREATE TRIGGER trg_leads_audit
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.leads
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_audit('lead_id');

-- Opportunities
CREATE TRIGGER trg_opportunities_updated_at
    BEFORE UPDATE ON tenant_template.opportunities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_set_updated_at();

CREATE TRIGGER trg_opportunities_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.opportunities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_history('opportunity_id');

CREATE TRIGGER trg_opportunities_audit
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.opportunities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_audit('opportunity_id');

-- Activities
CREATE TRIGGER trg_activities_updated_at
    BEFORE UPDATE ON tenant_template.activities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_set_updated_at();

CREATE TRIGGER trg_activities_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.activities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_history('activity_id');

CREATE TRIGGER trg_activities_audit
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.activities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.fn_record_audit('activity_id');


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE F: TENANT PROVISIONING FUNCTION
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

CREATE OR REPLACE FUNCTION crm_system.provision_tenant(
    p_tenant_id     UUID,
    p_slug          VARCHAR,
    p_name          VARCHAR,
    p_plan_tier     VARCHAR DEFAULT 'professional',
    p_residency     VARCHAR DEFAULT 'us'
)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_schema    TEXT := 'tenant_' || replace(p_slug, '-', '_');
    v_sql       TEXT;
BEGIN
    -- 1. Register tenant
    INSERT INTO crm_system.tenants (
        tenant_id, tenant_slug, tenant_name, plan_tier,
        data_residency, schema_name
    ) VALUES (
        p_tenant_id, p_slug, p_name, p_plan_tier, p_residency, v_schema
    );

    -- 2. Create isolated schema
    EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I', v_schema);

    -- 3. Clone all DDL from tenant_template into new schema
    --    (In production: use pg_dump --schema=tenant_template | sed or a DDL migration tool)
    --    This function marks the schema as ready; actual DDL cloning is done by
    --    the application migration runner (Flyway / Liquibase) using the template schema.
    EXECUTE format(
        'COMMENT ON SCHEMA %I IS %L',
        v_schema,
        'tenant:' || p_tenant_id::TEXT || ' provisioned:' || NOW()::TEXT
    );

    RETURN v_schema;
END;
$$;


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE G: PERFORMANCE VIEWS & MATERIALIZED VIEWS
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- G.1  Pipeline Summary View  (used by pipeline board)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE VIEW tenant_template.v_pipeline_summary AS
SELECT
    o.pipeline_id,
    o.stage_id,
    ps.name                         AS stage_name,
    ps.stage_order,
    ps.probability                  AS stage_probability,
    COUNT(o.opportunity_id)         AS opportunity_count,
    SUM(o.amount_usd)               AS total_amount_usd,
    SUM(o.weighted_amount)          AS weighted_amount_usd,
    AVG(o.deal_health_score)        AS avg_health_score,
    MIN(o.close_date)               AS earliest_close_date
FROM   tenant_template.opportunities  o
JOIN   tenant_template.pipeline_stages ps ON o.stage_id = ps.stage_id
WHERE  o.is_closed  = FALSE
  AND  o.is_deleted = FALSE
GROUP BY o.pipeline_id, o.stage_id, ps.name, ps.stage_order, ps.probability;

-- ---------------------------------------------------------------------------
-- G.2  Materialized View — Account 360 Stats  (refresh every 30 minutes)
-- ---------------------------------------------------------------------------
CREATE MATERIALIZED VIEW tenant_template.mv_account_stats AS
SELECT
    a.account_id,
    a.name                                          AS account_name,
    COUNT(DISTINCT c.contact_id)                    AS contact_count,
    COUNT(DISTINCT l.lead_id)       FILTER (WHERE l.is_converted = FALSE AND l.is_deleted = FALSE)
                                                    AS open_leads_count,
    COUNT(DISTINCT o.opportunity_id) FILTER (WHERE o.is_closed = FALSE AND o.is_deleted = FALSE)
                                                    AS open_opp_count,
    SUM(o.amount_usd)               FILTER (WHERE o.is_closed = FALSE AND o.is_deleted = FALSE)
                                                    AS open_pipeline_usd,
    COUNT(DISTINCT o.opportunity_id) FILTER (WHERE o.is_won = TRUE AND o.is_deleted = FALSE
                                                AND o.closed_at >= NOW() - INTERVAL '12 months')
                                                    AS won_opps_12m,
    SUM(o.amount_usd)               FILTER (WHERE o.is_won = TRUE AND o.is_deleted = FALSE
                                                AND o.closed_at >= NOW() - INTERVAL '12 months')
                                                    AS won_revenue_12m_usd,
    COUNT(DISTINCT act.activity_id) FILTER (WHERE act.activity_date >= NOW() - INTERVAL '30 days'
                                                AND act.is_deleted = FALSE)
                                                    AS activities_30d,
    MAX(act.activity_date)          FILTER (WHERE act.is_deleted = FALSE)
                                                    AS last_activity_date,
    a.health_score,
    a.churn_risk_score,
    a.arr,
    a.updated_at
FROM   tenant_template.accounts      a
LEFT JOIN tenant_template.contacts   c   ON c.account_id  = a.account_id AND c.is_deleted = FALSE
LEFT JOIN tenant_template.leads      l   ON l.converted_account_id = a.account_id
LEFT JOIN tenant_template.opportunities o ON o.account_id = a.account_id
LEFT JOIN tenant_template.activities act ON act.account_id = a.account_id
WHERE  a.is_deleted = FALSE
GROUP BY a.account_id, a.name, a.health_score, a.churn_risk_score, a.arr, a.updated_at;

CREATE UNIQUE INDEX idx_mv_account_stats_pk     ON tenant_template.mv_account_stats (account_id);
CREATE INDEX        idx_mv_account_stats_arr    ON tenant_template.mv_account_stats (arr DESC NULLS LAST);
CREATE INDEX        idx_mv_account_stats_risk   ON tenant_template.mv_account_stats (churn_risk_score DESC);
CREATE INDEX        idx_mv_account_stats_pipe   ON tenant_template.mv_account_stats (open_pipeline_usd DESC NULLS LAST);

-- Refresh command (run by pg_cron or application scheduler):
-- REFRESH MATERIALIZED VIEW CONCURRENTLY tenant_template.mv_account_stats;

-- ---------------------------------------------------------------------------
-- G.3  Materialized View — Lead Funnel  (refresh every 15 minutes)
-- ---------------------------------------------------------------------------
CREATE MATERIALIZED VIEW tenant_template.mv_lead_funnel AS
SELECT
    l.source_id,
    ls.name                                         AS source_name,
    l.status,
    DATE_TRUNC('week', l.created_at)                AS week,
    l.owner_user_id,
    COUNT(*)                                        AS lead_count,
    AVG(l.lead_score)                               AS avg_lead_score,
    COUNT(*) FILTER (WHERE l.is_converted = TRUE)   AS converted_count,
    AVG(EXTRACT(EPOCH FROM (l.converted_at - l.created_at))/3600)
             FILTER (WHERE l.is_converted = TRUE)   AS avg_hours_to_convert
FROM   tenant_template.leads       l
LEFT JOIN tenant_template.lead_sources ls ON l.source_id = ls.source_id
WHERE  l.is_deleted = FALSE
GROUP BY l.source_id, ls.name, l.status, DATE_TRUNC('week', l.created_at), l.owner_user_id;

CREATE INDEX idx_mv_lead_funnel_source      ON tenant_template.mv_lead_funnel (source_id);
CREATE INDEX idx_mv_lead_funnel_week        ON tenant_template.mv_lead_funnel (week DESC);
CREATE INDEX idx_mv_lead_funnel_owner       ON tenant_template.mv_lead_funnel (owner_user_id);


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE H: ROW-LEVEL SECURITY (for shared-schema plans)
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================
-- NOTE: For schema-per-tenant (enterprise plan), RLS is a second safety net.
-- For row-per-tenant (starter plan), RLS is the primary isolation mechanism.

ALTER TABLE tenant_template.accounts          ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.contacts          ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.leads             ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.opportunities     ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.activities        ENABLE ROW LEVEL SECURITY;

-- Application must set: SET LOCAL app.current_user_id = '<uuid>';
--                       SET LOCAL app.current_team_ids = '["<uuid>"]';

CREATE POLICY pol_accounts_owner ON tenant_template.accounts
    FOR ALL
    USING (
        owner_user_id = current_setting('app.current_user_id', TRUE)::UUID
        OR team_id::TEXT = ANY(
            ARRAY(SELECT jsonb_array_elements_text(
                current_setting('app.current_team_ids', TRUE)::JSONB
            ))
        )
    );

CREATE POLICY pol_contacts_owner ON tenant_template.contacts
    FOR ALL
    USING (
        owner_user_id = current_setting('app.current_user_id', TRUE)::UUID
    );

CREATE POLICY pol_leads_owner ON tenant_template.leads
    FOR ALL
    USING (
        owner_user_id = current_setting('app.current_user_id', TRUE)::UUID
        OR team_id::TEXT = ANY(
            ARRAY(SELECT jsonb_array_elements_text(
                current_setting('app.current_team_ids', TRUE)::JSONB
            ))
        )
    );

CREATE POLICY pol_opportunities_owner ON tenant_template.opportunities
    FOR ALL
    USING (
        owner_user_id = current_setting('app.current_user_id', TRUE)::UUID
        OR opportunity_id IN (
            SELECT opportunity_id FROM tenant_template.opportunity_team_members
            WHERE  user_id = current_setting('app.current_user_id', TRUE)::UUID
        )
    );

CREATE POLICY pol_activities_owner ON tenant_template.activities
    FOR ALL
    USING (
        owner_user_id = current_setting('app.current_user_id', TRUE)::UUID
        OR is_private = FALSE
    );


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE I: PARTITIONING — for high-volume tables
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- Activity history is high-volume — partition by month
-- (Uncomment and use this pattern when a tenant's activities_history exceeds ~50M rows)

/*
CREATE TABLE tenant_template.activities_history_partitioned (
    LIKE tenant_template.activities_history INCLUDING ALL
) PARTITION BY RANGE (changed_at);

CREATE TABLE tenant_template.activities_history_2026_01
    PARTITION OF tenant_template.activities_history_partitioned
    FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');

CREATE TABLE tenant_template.activities_history_2026_02
    PARTITION OF tenant_template.activities_history_partitioned
    FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');

-- Future partitions created by pg_partman extension automatically
*/


-- ===========================================================================
-- ██████████████████████████████████████████████████████████████████████████
--  MODULE J: UTILITY — COMMON QUERY EXAMPLES
-- ██████████████████████████████████████████████████████████████████████████
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- J.1  Account 360 View (joins live tables — use mv_account_stats for dashboards)
-- ---------------------------------------------------------------------------
/*
SELECT
    a.account_id, a.name, a.type, a.status,
    a.arr, a.health_score, a.churn_risk_score,
    stats.contact_count,
    stats.open_opp_count,
    stats.open_pipeline_usd,
    stats.last_activity_date
FROM   tenant_template.accounts     a
JOIN   tenant_template.mv_account_stats stats USING (account_id)
WHERE  a.is_deleted = FALSE
ORDER  BY a.arr DESC NULLS LAST;
*/

-- ---------------------------------------------------------------------------
-- J.2  Lead Conversion Funnel
-- ---------------------------------------------------------------------------
/*
SELECT
    ls.name          AS source,
    COUNT(*)         AS total_leads,
    COUNT(*) FILTER (WHERE l.status = 'qualified')   AS qualified,
    COUNT(*) FILTER (WHERE l.is_converted = TRUE)    AS converted,
    ROUND(100.0 * COUNT(*) FILTER (WHERE l.is_converted)
          / NULLIF(COUNT(*),0), 1)                   AS conversion_pct,
    AVG(l.lead_score)                                AS avg_score
FROM   tenant_template.leads l
LEFT JOIN tenant_template.lead_sources ls ON l.source_id = ls.source_id
WHERE  l.is_deleted = FALSE
  AND  l.created_at >= NOW() - INTERVAL '90 days'
GROUP  BY ls.name
ORDER  BY converted DESC;
*/

-- ---------------------------------------------------------------------------
-- J.3  Opportunity Pipeline by Stage with Velocity
-- ---------------------------------------------------------------------------
/*
SELECT
    ps.name            AS stage,
    ps.stage_order,
    COUNT(o.*)         AS deals,
    SUM(o.amount_usd)  AS total_value,
    SUM(o.weighted_amount) AS weighted_value,
    AVG(sh.days_in_stage)  AS avg_days_in_stage
FROM   tenant_template.opportunities o
JOIN   tenant_template.pipeline_stages ps ON o.stage_id = ps.stage_id
LEFT JOIN tenant_template.opportunity_stage_history sh
       ON sh.opportunity_id = o.opportunity_id
      AND sh.to_stage_id    = o.stage_id
      AND sh.exited_at IS NULL
WHERE  o.is_closed  = FALSE
  AND  o.is_deleted = FALSE
GROUP  BY ps.stage_id, ps.name, ps.stage_order
ORDER  BY ps.stage_order;
*/

-- ---------------------------------------------------------------------------
-- J.4  Activity Timeline for a Contact
-- ---------------------------------------------------------------------------
/*
SELECT
    a.activity_type,
    a.subject,
    a.activity_date,
    a.status,
    a.duration_seconds,
    a.sentiment_label,
    a.ai_summary,
    a.owner_user_id
FROM   tenant_template.activities a
WHERE  a.contact_id  = '<contact_uuid>'
  AND  a.is_deleted  = FALSE
ORDER  BY a.activity_date DESC
LIMIT  50;
*/

-- ---------------------------------------------------------------------------
-- J.5  Full Change History for an Opportunity (last 10 changes)
-- ---------------------------------------------------------------------------
/*
SELECT
    h.changed_at,
    h.operation,
    h.version,
    h.changed_by,
    h.client_ip
FROM   tenant_template.opportunities_history h
WHERE  h.opportunity_id = '<opp_uuid>'
ORDER  BY h.changed_at DESC
LIMIT  10;
*/

-- ---------------------------------------------------------------------------
-- J.6  Field-Level Audit: Who changed the Opportunity Amount?
-- ---------------------------------------------------------------------------
/*
SELECT
    a.changed_at,
    a.changed_by,
    diff->>'old'  AS old_amount,
    diff->>'new'  AS new_amount,
    a.change_source,
    a.client_ip
FROM   tenant_template.opportunities_audit a,
       jsonb_array_elements(a.field_diffs) AS diff
WHERE  a.opportunity_id = '<opp_uuid>'
  AND  diff->>'field'   = 'amount'
ORDER  BY a.changed_at DESC;
*/


-- ===========================================================================
-- END OF DDL
-- Tenant count expected at GA: 500+
-- Estimated rows/tenant/year:
--   accounts: 50K | contacts: 200K | leads: 500K
--   opportunities: 100K | activities: 2M
--   history tables: ~5x above | audit tables: ~3x above
-- Review partitioning thresholds at 12-month mark.
-- =============================================================================

```
