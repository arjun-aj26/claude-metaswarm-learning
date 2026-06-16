#!/bin/bash
# Creates the required PostgreSQL roles used by Flyway migrations (V8__rls_policies.sql).
# Runs once on container first-start via docker-entrypoint-initdb.d.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL

    -- Application role (used by the Spring Boot service)
    DO \$\$ BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_app') THEN
            CREATE ROLE crm_app LOGIN PASSWORD 'dev_app_password';
        END IF;
    END \$\$;

    -- Read-only role (analytics, reporting)
    DO \$\$ BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_readonly') THEN
            CREATE ROLE crm_readonly LOGIN PASSWORD 'dev_readonly_password';
        END IF;
    END \$\$;

    -- Migration role (Flyway)
    DO \$\$ BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_migrator') THEN
            CREATE ROLE crm_migrator LOGIN PASSWORD 'dev_migrator_password' CREATEDB;
        END IF;
    END \$\$;

    -- Audit role (pgAudit consumers)
    DO \$\$ BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm_audit') THEN
            CREATE ROLE crm_audit LOGIN PASSWORD 'dev_audit_password';
        END IF;
    END \$\$;

    -- Grant connect + schema usage to app role
    GRANT CONNECT ON DATABASE crm TO crm_app;
    GRANT CONNECT ON DATABASE crm TO crm_readonly;
    GRANT CONNECT ON DATABASE crm TO crm_migrator;
    GRANT CONNECT ON DATABASE crm TO crm_audit;

EOSQL

echo "CRM roles initialized."
