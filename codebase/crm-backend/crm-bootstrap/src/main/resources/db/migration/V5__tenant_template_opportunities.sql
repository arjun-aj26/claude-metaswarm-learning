-- V5: tenant_template schema - pipelines, opportunities, stage transitions, line items
-- ============================================================

-- ============================================================
-- Pipelines
-- ============================================================
CREATE TABLE tenant_template.pipelines (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    currency_code   CHAR(3)      NOT NULL DEFAULT 'USD',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_pipelines_name UNIQUE (name)
);

CREATE TRIGGER trg_pipelines_updated_at
    BEFORE UPDATE ON tenant_template.pipelines
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Pipeline Stages
-- ============================================================
CREATE TABLE tenant_template.pipeline_stages (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    pipeline_id         UUID        NOT NULL REFERENCES tenant_template.pipelines(id) ON DELETE CASCADE,
    name                VARCHAR(100) NOT NULL,
    probability         SMALLINT     NOT NULL DEFAULT 0 CHECK (probability BETWEEN 0 AND 100),
    stage_type          VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                                    CHECK (stage_type IN ('OPEN','WON','LOST')),
    sort_order          SMALLINT     NOT NULL DEFAULT 0,
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    entry_criteria      JSONB        NOT NULL DEFAULT '{}',
    exit_criteria       JSONB        NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pipeline_stage_name UNIQUE (pipeline_id, name),
    CONSTRAINT uq_pipeline_stage_order UNIQUE (pipeline_id, sort_order)
);

CREATE INDEX idx_ps_pipeline ON tenant_template.pipeline_stages (pipeline_id, sort_order);

CREATE TRIGGER trg_ps_updated_at
    BEFORE UPDATE ON tenant_template.pipeline_stages
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Opportunities
-- ============================================================
CREATE TABLE tenant_template.opportunities (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(255) NOT NULL,
    account_id          UUID         NOT NULL REFERENCES tenant_template.accounts(id),
    pipeline_id         UUID         NOT NULL REFERENCES tenant_template.pipelines(id),
    stage_id            UUID         NOT NULL REFERENCES tenant_template.pipeline_stages(id),
    -- Financials
    amount              NUMERIC(18,2) NOT NULL DEFAULT 0,
    currency_code       CHAR(3)       NOT NULL DEFAULT 'USD',
    weighted_amount     NUMERIC(18,2) GENERATED ALWAYS AS (amount * probability / 100.0) STORED,
    probability         SMALLINT      NOT NULL DEFAULT 0 CHECK (probability BETWEEN 0 AND 100),
    forecast_category   VARCHAR(20)   NOT NULL DEFAULT 'PIPELINE'
                                     CHECK (forecast_category IN ('PIPELINE','BEST_CASE','COMMIT','CLOSED_WON','CLOSED_LOST','OMITTED')),
    -- Dates
    close_date          DATE          NOT NULL,
    actual_close_date   DATE,
    -- Status
    status              VARCHAR(20)   NOT NULL DEFAULT 'OPEN'
                                     CHECK (status IN ('OPEN','WON','LOST','CANCELLED')),
    loss_reason         VARCHAR(200),
    lost_to_competitor  VARCHAR(100),
    -- Associations
    primary_contact_id  UUID          REFERENCES tenant_template.contacts(id),
    owner_user_id       UUID,
    team_id             UUID          REFERENCES tenant_template.teams(id),
    lead_source_id      SMALLINT      REFERENCES tenant_template.lead_sources(id),
    -- Metadata
    description         TEXT,
    next_step           TEXT,
    tags                TEXT[]        NOT NULL DEFAULT '{}',
    custom_fields       JSONB         NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    is_deleted          BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_opp_account       ON tenant_template.opportunities (account_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_pipeline      ON tenant_template.opportunities (pipeline_id, stage_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_owner         ON tenant_template.opportunities (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_status        ON tenant_template.opportunities (status) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_close_date    ON tenant_template.opportunities (close_date) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_forecast      ON tenant_template.opportunities (forecast_category, close_date) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_amount        ON tenant_template.opportunities (amount DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_opp_name          ON tenant_template.opportunities USING gin (name gin_trgm_ops);
CREATE INDEX idx_opp_tags          ON tenant_template.opportunities USING gin (tags);

CREATE TRIGGER trg_opp_updated_at
    BEFORE UPDATE ON tenant_template.opportunities
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Opportunity Stage History
-- ============================================================
CREATE TABLE tenant_template.opportunity_stage_history (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id  UUID        NOT NULL REFERENCES tenant_template.opportunities(id) ON DELETE CASCADE,
    from_stage_id   UUID        REFERENCES tenant_template.pipeline_stages(id),
    to_stage_id     UUID        NOT NULL REFERENCES tenant_template.pipeline_stages(id),
    changed_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    changed_by      UUID,
    time_in_stage_seconds BIGINT,
    notes           TEXT
);

CREATE INDEX idx_osh_opportunity ON tenant_template.opportunity_stage_history (opportunity_id, changed_at DESC);

-- ============================================================
-- Opportunity Contacts (many-to-many with roles)
-- ============================================================
CREATE TABLE tenant_template.opportunity_contacts (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id  UUID        NOT NULL REFERENCES tenant_template.opportunities(id) ON DELETE CASCADE,
    contact_id      UUID        NOT NULL REFERENCES tenant_template.contacts(id) ON DELETE CASCADE,
    role            VARCHAR(50)  NOT NULL DEFAULT 'STAKEHOLDER'
                                CHECK (role IN ('DECISION_MAKER','INFLUENCER','CHAMPION','GATEKEEPER','EVALUATOR','STAKEHOLDER')),
    is_primary      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_opp_contact UNIQUE (opportunity_id, contact_id)
);

CREATE INDEX idx_oc_contact ON tenant_template.opportunity_contacts (contact_id);

-- ============================================================
-- Opportunity Team Members
-- ============================================================
CREATE TABLE tenant_template.opportunity_team_members (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id  UUID        NOT NULL REFERENCES tenant_template.opportunities(id) ON DELETE CASCADE,
    user_id         UUID        NOT NULL,
    role            VARCHAR(30)  NOT NULL DEFAULT 'COLLABORATOR'
                                CHECK (role IN ('OWNER','COLLABORATOR','VIEWER')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_otm UNIQUE (opportunity_id, user_id)
);

CREATE INDEX idx_otm_user ON tenant_template.opportunity_team_members (user_id);

-- ============================================================
-- Line Items (products / services on an opportunity)
-- ============================================================
CREATE TABLE tenant_template.line_items (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id  UUID        NOT NULL REFERENCES tenant_template.opportunities(id) ON DELETE CASCADE,
    product_code    VARCHAR(50),
    product_name    VARCHAR(255) NOT NULL,
    description     TEXT,
    quantity        NUMERIC(12,4) NOT NULL DEFAULT 1 CHECK (quantity > 0),
    unit_price      NUMERIC(18,2) NOT NULL DEFAULT 0,
    discount_pct    NUMERIC(5,2)  NOT NULL DEFAULT 0 CHECK (discount_pct BETWEEN 0 AND 100),
    total_price     NUMERIC(18,2) GENERATED ALWAYS AS
                    (quantity * unit_price * (1 - discount_pct / 100.0)) STORED,
    currency_code   CHAR(3)       NOT NULL DEFAULT 'USD',
    sort_order      SMALLINT      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_li_opportunity ON tenant_template.line_items (opportunity_id, sort_order);

CREATE TRIGGER trg_li_updated_at
    BEFORE UPDATE ON tenant_template.line_items
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
