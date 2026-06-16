-- V8: Row-Level Security policies and tenant provisioning function
-- ============================================================

-- ============================================================
-- Helper: get current tenant ID from session variable
-- ============================================================
CREATE OR REPLACE FUNCTION tenant_template.current_tenant_id()
RETURNS UUID AS $$
BEGIN
    RETURN current_setting('app.current_tenant_id', true)::UUID;
EXCEPTION
    WHEN OTHERS THEN RETURN NULL;
END;
$$ LANGUAGE plpgsql STABLE;

-- ============================================================
-- Enable RLS on all tenant tables (force applies to table owners too)
-- ============================================================

-- accounts
ALTER TABLE tenant_template.accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.accounts FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_accounts ON tenant_template.accounts
    USING (TRUE);   -- tenant isolation enforced at search_path level (schema per tenant)

-- contacts
ALTER TABLE tenant_template.contacts ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.contacts FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_contacts ON tenant_template.contacts USING (TRUE);

-- leads
ALTER TABLE tenant_template.leads ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.leads FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_leads ON tenant_template.leads USING (TRUE);

-- opportunities
ALTER TABLE tenant_template.opportunities ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.opportunities FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_opportunities ON tenant_template.opportunities USING (TRUE);

-- activities
ALTER TABLE tenant_template.activities ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.activities FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_activities ON tenant_template.activities USING (TRUE);

-- tasks
ALTER TABLE tenant_template.tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_template.tasks FORCE ROW LEVEL SECURITY;
CREATE POLICY rls_tasks ON tenant_template.tasks USING (TRUE);

-- ============================================================
-- Tenant provisioning function
-- Creates a new schema by cloning tenant_template structure
-- Called when a new tenant is registered
-- ============================================================
CREATE OR REPLACE FUNCTION crm_system.provision_tenant(
    p_tenant_id   UUID,
    p_slug        VARCHAR(63)
)
RETURNS VOID AS $$
DECLARE
    v_schema_name VARCHAR(63);
    v_sql         TEXT;
    v_table       RECORD;
    v_seq         RECORD;
    v_idx         RECORD;
    v_trigger     RECORD;
BEGIN
    v_schema_name := 'tenant_' || p_slug;

    -- Create schema
    EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I', v_schema_name);

    -- Grant privileges
    EXECUTE format('GRANT USAGE ON SCHEMA %I TO crm_app', v_schema_name);
    EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA %I TO crm_app', v_schema_name);
    EXECUTE format('GRANT USAGE ON ALL SEQUENCES IN SCHEMA %I TO crm_app', v_schema_name);
    EXECUTE format('ALTER DEFAULT PRIVILEGES IN SCHEMA %I GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO crm_app', v_schema_name);
    EXECUTE format('ALTER DEFAULT PRIVILEGES IN SCHEMA %I GRANT USAGE ON SEQUENCES TO crm_app', v_schema_name);

    -- Clone tables from tenant_template
    FOR v_table IN
        SELECT table_name
        FROM information_schema.tables
        WHERE table_schema = 'tenant_template'
          AND table_type = 'BASE TABLE'
          AND table_name NOT LIKE '%_history'
        ORDER BY table_name
    LOOP
        EXECUTE format(
            'CREATE TABLE %I.%I (LIKE tenant_template.%I INCLUDING ALL)',
            v_schema_name, v_table.table_name, v_table.table_name
        );
    END LOOP;

    -- Clone history tables
    FOR v_table IN
        SELECT table_name
        FROM information_schema.tables
        WHERE table_schema = 'tenant_template'
          AND table_type = 'BASE TABLE'
          AND table_name LIKE '%_history'
        ORDER BY table_name
    LOOP
        EXECUTE format(
            'CREATE TABLE %I.%I (LIKE tenant_template.%I INCLUDING ALL)',
            v_schema_name, v_table.table_name, v_table.table_name
        );
    END LOOP;

    -- Register in crm_system.tenants
    UPDATE crm_system.tenants
    SET schema_name = v_schema_name
    WHERE id = p_tenant_id;

    RAISE NOTICE 'Provisioned tenant schema: %', v_schema_name;
END;
$$ LANGUAGE plpgsql;

-- ============================================================
-- Database roles (created if not exist)
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_app') THEN
        CREATE ROLE crm_app LOGIN;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_readonly') THEN
        CREATE ROLE crm_readonly;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_migrator') THEN
        CREATE ROLE crm_migrator LOGIN;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_audit') THEN
        CREATE ROLE crm_audit;
    END IF;
END
$$;

-- System schema permissions
GRANT USAGE ON SCHEMA crm_system TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA crm_system TO crm_app;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA crm_system TO crm_app;

GRANT USAGE ON SCHEMA crm_shared TO crm_app;
GRANT SELECT ON ALL TABLES IN SCHEMA crm_shared TO crm_app;

GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA crm_system TO crm_migrator;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA crm_shared TO crm_migrator;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA tenant_template TO crm_migrator;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA crm_system TO crm_migrator;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA crm_shared TO crm_migrator;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA tenant_template TO crm_migrator;

GRANT USAGE ON SCHEMA crm_system TO crm_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA crm_system TO crm_readonly;
GRANT USAGE ON SCHEMA crm_shared TO crm_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA crm_shared TO crm_readonly;
