-- V4: tenant_template schema - leads, scoring models, assignment rules
-- ============================================================

-- ============================================================
-- Lead Sources lookup
-- ============================================================
CREATE TABLE tenant_template.lead_sources (
    id          SMALLINT    PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    category    VARCHAR(50),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order  SMALLINT     NOT NULL DEFAULT 0,
    CONSTRAINT uq_lead_sources_code UNIQUE (code)
);

INSERT INTO tenant_template.lead_sources (code, name, category) VALUES
    ('WEBSITE',         'Website',             'INBOUND'),
    ('REFERRAL',        'Referral',            'INBOUND'),
    ('COLD_CALL',       'Cold Call',           'OUTBOUND'),
    ('EMAIL_CAMPAIGN',  'Email Campaign',      'OUTBOUND'),
    ('SOCIAL_MEDIA',    'Social Media',        'INBOUND'),
    ('TRADE_SHOW',      'Trade Show',          'EVENT'),
    ('WEBINAR',         'Webinar',             'EVENT'),
    ('PARTNER',         'Partner',             'PARTNER'),
    ('WORD_OF_MOUTH',   'Word of Mouth',       'INBOUND'),
    ('PAID_ADS',        'Paid Advertising',    'OUTBOUND'),
    ('SEO',             'Organic Search',      'INBOUND'),
    ('OTHER',           'Other',               'OTHER');

-- ============================================================
-- Lead Scoring Models
-- ============================================================
CREATE TABLE tenant_template.lead_scoring_models (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    rules           JSONB        NOT NULL DEFAULT '[]',
    max_score       INT          NOT NULL DEFAULT 100,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE TRIGGER trg_lsm_updated_at
    BEFORE UPDATE ON tenant_template.lead_scoring_models
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Leads
-- ============================================================
CREATE TABLE tenant_template.leads (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Personal info
    first_name          VARCHAR(100) NOT NULL,
    last_name           VARCHAR(100) NOT NULL,
    email               TEXT,                        -- PII: encrypted at app layer
    email_hash          TEXT,
    phone               TEXT,                        -- PII: encrypted at app layer
    company_name        VARCHAR(255),
    title               VARCHAR(100),
    -- Classification
    status              VARCHAR(30)  NOT NULL DEFAULT 'NEW'
                                    CHECK (status IN ('NEW','CONTACTED','WORKING','QUALIFIED',
                                                      'UNQUALIFIED','CONVERTED','RECYCLED')),
    lead_source_id      SMALLINT     REFERENCES tenant_template.lead_sources(id),
    rating              VARCHAR(10)  DEFAULT 'COLD'
                                    CHECK (rating IN ('HOT','WARM','COLD')),
    industry_id         SMALLINT     REFERENCES crm_shared.industries(id),
    -- Scoring
    score               INT          NOT NULL DEFAULT 0 CHECK (score >= 0),
    scoring_model_id    UUID         REFERENCES tenant_template.lead_scoring_models(id),
    score_breakdown     JSONB        NOT NULL DEFAULT '{}',
    score_updated_at    TIMESTAMPTZ,
    -- Assignment
    owner_user_id       UUID,
    team_id             UUID         REFERENCES tenant_template.teams(id),
    -- Conversion
    converted           BOOLEAN      NOT NULL DEFAULT FALSE,
    converted_at        TIMESTAMPTZ,
    converted_account_id UUID        REFERENCES tenant_template.accounts(id),
    converted_contact_id UUID        REFERENCES tenant_template.contacts(id),
    converted_by        UUID,
    -- Qualification
    annual_revenue      NUMERIC(18,2),
    employee_count      INT,
    country_iso2        CHAR(2)      REFERENCES crm_shared.countries(iso2),
    website             VARCHAR(500),
    -- Campaign
    campaign_id         UUID,
    utm_source          VARCHAR(100),
    utm_medium          VARCHAR(100),
    utm_campaign        VARCHAR(100),
    -- Communication
    do_not_call         BOOLEAN      NOT NULL DEFAULT FALSE,
    do_not_email        BOOLEAN      NOT NULL DEFAULT FALSE,
    last_contacted_at   TIMESTAMPTZ,
    next_follow_up_at   TIMESTAMPTZ,
    -- Metadata
    description         TEXT,
    tags                TEXT[]       NOT NULL DEFAULT '{}',
    custom_fields       JSONB        NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    is_deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_leads_status       ON tenant_template.leads (status) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_owner        ON tenant_template.leads (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_team         ON tenant_template.leads (team_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_score        ON tenant_template.leads (score DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_email_hash   ON tenant_template.leads (email_hash);
CREATE INDEX idx_leads_source       ON tenant_template.leads (lead_source_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_leads_converted    ON tenant_template.leads (converted, converted_at) WHERE converted = TRUE;
CREATE INDEX idx_leads_name         ON tenant_template.leads USING gin
    ((first_name || ' ' || last_name) gin_trgm_ops);
CREATE INDEX idx_leads_company      ON tenant_template.leads USING gin (company_name gin_trgm_ops);
CREATE INDEX idx_leads_follow_up    ON tenant_template.leads (next_follow_up_at) WHERE is_deleted = FALSE AND converted = FALSE;
CREATE INDEX idx_leads_tags         ON tenant_template.leads USING gin (tags);

CREATE TRIGGER trg_leads_updated_at
    BEFORE UPDATE ON tenant_template.leads
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Lead Score Log (history of score changes)
-- ============================================================
CREATE TABLE tenant_template.lead_score_log (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    lead_id         UUID        NOT NULL REFERENCES tenant_template.leads(id) ON DELETE CASCADE,
    previous_score  INT         NOT NULL,
    new_score       INT         NOT NULL,
    delta           INT         GENERATED ALWAYS AS (new_score - previous_score) STORED,
    reason          VARCHAR(200),
    triggered_by    VARCHAR(50),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by      UUID
);

CREATE INDEX idx_score_log_lead ON tenant_template.lead_score_log (lead_id, created_at DESC);

-- ============================================================
-- Lead Assignment Rules
-- ============================================================
CREATE TABLE tenant_template.lead_assignment_rules (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    priority        INT          NOT NULL DEFAULT 0,
    criteria        JSONB        NOT NULL DEFAULT '{}',
    assign_to_user  UUID,
    assign_to_team  UUID         REFERENCES tenant_template.teams(id),
    round_robin     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID,
    version         BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_lar_active_priority ON tenant_template.lead_assignment_rules (is_active, priority)
    WHERE is_active = TRUE;

CREATE TRIGGER trg_lar_updated_at
    BEFORE UPDATE ON tenant_template.lead_assignment_rules
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
