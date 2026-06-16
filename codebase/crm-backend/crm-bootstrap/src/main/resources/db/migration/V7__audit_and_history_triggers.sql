-- V7: History tables, audit triggers, account number sequence
-- ============================================================

-- ============================================================
-- Account number sequence and generation function
-- ============================================================
CREATE SEQUENCE IF NOT EXISTS tenant_template.account_number_seq
    START WITH 1000
    INCREMENT BY 1
    NO MAXVALUE
    CACHE 10;

CREATE OR REPLACE FUNCTION tenant_template.generate_account_number()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.account_number IS NULL OR NEW.account_number = '' THEN
        NEW.account_number := 'ACC-' || LPAD(nextval('tenant_template.account_number_seq')::TEXT, 6, '0');
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_accounts_account_number
    BEFORE INSERT ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.generate_account_number();

-- ============================================================
-- Generic history capture function (stores full row as JSONB)
-- ============================================================
CREATE OR REPLACE FUNCTION tenant_template.capture_history()
RETURNS TRIGGER AS $$
DECLARE
    history_table TEXT;
    row_data      JSONB;
BEGIN
    history_table := TG_TABLE_SCHEMA || '.' || TG_TABLE_NAME || '_history';
    IF TG_OP = 'DELETE' THEN
        row_data := to_jsonb(OLD);
    ELSE
        row_data := to_jsonb(NEW);
    END IF;

    EXECUTE format(
        'INSERT INTO %s (entity_id, operation, row_data, changed_at, changed_by)
         VALUES ($1, $2, $3, NOW(), $4)',
        history_table
    ) USING (row_data->>'id')::UUID, TG_OP, row_data,
             (current_setting('app.current_user_id', true))::UUID;

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ============================================================
-- History tables for auditable entities
-- ============================================================

-- Accounts history
CREATE TABLE tenant_template.accounts_history (
    id          BIGINT      PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    entity_id   UUID        NOT NULL,
    operation   VARCHAR(10)  NOT NULL,
    row_data    JSONB        NOT NULL,
    changed_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by  UUID
);
CREATE INDEX idx_accounts_hist_entity ON tenant_template.accounts_history (entity_id, changed_at DESC);

CREATE TRIGGER trg_accounts_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.accounts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.capture_history();

-- Contacts history
CREATE TABLE tenant_template.contacts_history (
    id          BIGINT      PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    entity_id   UUID        NOT NULL,
    operation   VARCHAR(10)  NOT NULL,
    row_data    JSONB        NOT NULL,
    changed_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by  UUID
);
CREATE INDEX idx_contacts_hist_entity ON tenant_template.contacts_history (entity_id, changed_at DESC);

CREATE TRIGGER trg_contacts_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.contacts
    FOR EACH ROW EXECUTE FUNCTION tenant_template.capture_history();

-- Leads history
CREATE TABLE tenant_template.leads_history (
    id          BIGINT      PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    entity_id   UUID        NOT NULL,
    operation   VARCHAR(10)  NOT NULL,
    row_data    JSONB        NOT NULL,
    changed_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by  UUID
);
CREATE INDEX idx_leads_hist_entity ON tenant_template.leads_history (entity_id, changed_at DESC);

CREATE TRIGGER trg_leads_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.leads
    FOR EACH ROW EXECUTE FUNCTION tenant_template.capture_history();

-- Opportunities history
CREATE TABLE tenant_template.opportunities_history (
    id          BIGINT      PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    entity_id   UUID        NOT NULL,
    operation   VARCHAR(10)  NOT NULL,
    row_data    JSONB        NOT NULL,
    changed_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by  UUID
);
CREATE INDEX idx_opp_hist_entity ON tenant_template.opportunities_history (entity_id, changed_at DESC);

CREATE TRIGGER trg_opportunities_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.opportunities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.capture_history();

-- Activities history
CREATE TABLE tenant_template.activities_history (
    id          BIGINT      PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    entity_id   UUID        NOT NULL,
    operation   VARCHAR(10)  NOT NULL,
    row_data    JSONB        NOT NULL,
    changed_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by  UUID
);
CREATE INDEX idx_act_hist_entity ON tenant_template.activities_history (entity_id, changed_at DESC);

CREATE TRIGGER trg_activities_history
    AFTER INSERT OR UPDATE OR DELETE ON tenant_template.activities
    FOR EACH ROW EXECUTE FUNCTION tenant_template.capture_history();
