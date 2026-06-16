-- V6: tenant_template schema - activities, tasks, participants, attachments
-- ============================================================

-- ============================================================
-- Activities (calls, emails, meetings, notes, LinkedIn messages)
-- ============================================================
CREATE TABLE tenant_template.activities (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_type       VARCHAR(30)  NOT NULL
                                    CHECK (activity_type IN ('CALL','EMAIL','MEETING','NOTE',
                                                             'LINKEDIN_MSG','SMS','TASK','OTHER')),
    subject             VARCHAR(500) NOT NULL,
    description         TEXT,
    status              VARCHAR(20)  NOT NULL DEFAULT 'PLANNED'
                                    CHECK (status IN ('PLANNED','IN_PROGRESS','COMPLETED','CANCELLED','NO_SHOW')),
    direction           VARCHAR(10)
                                    CHECK (direction IN ('INBOUND','OUTBOUND')),
    outcome             VARCHAR(50),
    -- Scheduling
    start_at            TIMESTAMPTZ,
    end_at              TIMESTAMPTZ,
    duration_minutes    INT          CHECK (duration_minutes >= 0),
    timezone_id         SMALLINT     REFERENCES crm_shared.timezones(id),
    location            VARCHAR(500),
    is_virtual          BOOLEAN      NOT NULL DEFAULT FALSE,
    virtual_link        VARCHAR(1000),
    -- CRM associations
    account_id          UUID         REFERENCES tenant_template.accounts(id),
    contact_id          UUID         REFERENCES tenant_template.contacts(id),
    lead_id             UUID         REFERENCES tenant_template.leads(id),
    opportunity_id      UUID         REFERENCES tenant_template.opportunities(id),
    -- Ownership
    owner_user_id       UUID,
    -- Outcome tracking
    completed_at        TIMESTAMPTZ,
    completed_by        UUID,
    ai_summary          TEXT,
    ai_sentiment        VARCHAR(20)  CHECK (ai_sentiment IN ('POSITIVE','NEUTRAL','NEGATIVE')),
    ai_next_steps       TEXT[],
    -- Metadata
    tags                TEXT[]       NOT NULL DEFAULT '{}',
    custom_fields       JSONB        NOT NULL DEFAULT '{}',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          UUID,
    updated_by          UUID,
    is_deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_activity_end_after_start CHECK (end_at IS NULL OR start_at IS NULL OR end_at >= start_at)
);

CREATE INDEX idx_act_type          ON tenant_template.activities (activity_type) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_status        ON tenant_template.activities (status) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_account       ON tenant_template.activities (account_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_contact       ON tenant_template.activities (contact_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_lead          ON tenant_template.activities (lead_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_opportunity   ON tenant_template.activities (opportunity_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_owner         ON tenant_template.activities (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_start         ON tenant_template.activities (start_at) WHERE is_deleted = FALSE;
CREATE INDEX idx_act_tags          ON tenant_template.activities USING gin (tags);

CREATE TRIGGER trg_act_updated_at
    BEFORE UPDATE ON tenant_template.activities
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================
-- Activity Participants
-- ============================================================
CREATE TABLE tenant_template.activity_participants (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id     UUID        NOT NULL REFERENCES tenant_template.activities(id) ON DELETE CASCADE,
    participant_type VARCHAR(20) NOT NULL CHECK (participant_type IN ('USER','CONTACT','LEAD')),
    participant_id  UUID        NOT NULL,
    rsvp_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                CHECK (rsvp_status IN ('PENDING','ACCEPTED','DECLINED','TENTATIVE')),
    is_organizer    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_activity_participant UNIQUE (activity_id, participant_type, participant_id)
);

CREATE INDEX idx_ap_participant ON tenant_template.activity_participants (participant_id, participant_type);

-- ============================================================
-- Activity Attachments
-- ============================================================
CREATE TABLE tenant_template.activity_attachments (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id     UUID        NOT NULL REFERENCES tenant_template.activities(id) ON DELETE CASCADE,
    file_name       VARCHAR(500) NOT NULL,
    file_size_bytes BIGINT,
    content_type    VARCHAR(200),
    s3_bucket       VARCHAR(200) NOT NULL,
    s3_key          TEXT         NOT NULL,
    s3_etag         VARCHAR(100),
    uploaded_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    uploaded_by     UUID,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMPTZ
);

CREATE INDEX idx_aa_activity ON tenant_template.activity_attachments (activity_id) WHERE is_deleted = FALSE;

-- ============================================================
-- Tasks (standalone to-do items distinct from activity tasks)
-- ============================================================
CREATE TABLE tenant_template.tasks (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    subject             VARCHAR(500) NOT NULL,
    description         TEXT,
    status              VARCHAR(20)  NOT NULL DEFAULT 'NOT_STARTED'
                                    CHECK (status IN ('NOT_STARTED','IN_PROGRESS','COMPLETED','DEFERRED','CANCELLED')),
    priority            VARCHAR(10)  NOT NULL DEFAULT 'NORMAL'
                                    CHECK (priority IN ('HIGH','NORMAL','LOW')),
    due_date            DATE,
    due_time            TIME,
    reminder_at         TIMESTAMPTZ,
    -- CRM associations
    account_id          UUID         REFERENCES tenant_template.accounts(id),
    contact_id          UUID         REFERENCES tenant_template.contacts(id),
    lead_id             UUID         REFERENCES tenant_template.leads(id),
    opportunity_id      UUID         REFERENCES tenant_template.opportunities(id),
    activity_id         UUID         REFERENCES tenant_template.activities(id),
    -- Ownership
    assigned_to_user    UUID,
    owner_user_id       UUID,
    -- Completion
    completed_at        TIMESTAMPTZ,
    completed_by        UUID,
    recurrence_rule     VARCHAR(200),
    parent_task_id      UUID         REFERENCES tenant_template.tasks(id),
    -- Metadata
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

CREATE INDEX idx_tasks_status       ON tenant_template.tasks (status) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_priority     ON tenant_template.tasks (priority) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_due          ON tenant_template.tasks (due_date) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_assigned     ON tenant_template.tasks (assigned_to_user) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_owner        ON tenant_template.tasks (owner_user_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_account      ON tenant_template.tasks (account_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_lead         ON tenant_template.tasks (lead_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_tasks_opportunity  ON tenant_template.tasks (opportunity_id) WHERE is_deleted = FALSE;

CREATE TRIGGER trg_tasks_updated_at
    BEFORE UPDATE ON tenant_template.tasks
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
