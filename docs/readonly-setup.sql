-- =============================================================================
-- SQL Query Coach - Managed PostgreSQL Read-Only Role Setup
-- =============================================================================
-- Managed PostgreSQL providers (Render, Railway, Neon, Supabase) do NOT run
-- Docker's /docker-entrypoint-initdb.d/ scripts. Run this script ONCE manually
-- as your database owner/admin user (using psql or the provider's SQL editor).
--
-- BEFORE RUNNING:
--   1. Replace "query_coach" with your actual database name.
--   2. Replace "query_admin" with your primary/admin database user.
--   3. Replace "query_readonly" and the password with your chosen credentials.
-- =============================================================================

-- 1. Create a restricted role that cannot create DBs, roles, or bypass permissions
CREATE ROLE query_readonly WITH
    LOGIN
    PASSWORD 'REPLACE_WITH_STRONG_READONLY_PASSWORD'
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOREPLICATION;

-- 2. Allow connecting to the database and reading object definitions in public schema
GRANT CONNECT ON DATABASE query_coach TO query_readonly;
GRANT USAGE ON SCHEMA public TO query_readonly;

-- 3. Explicitly prevent creating new tables, views, or functions in public
REVOKE CREATE ON SCHEMA public FROM query_readonly;

-- 4. Grant SELECT on all tables that already exist
GRANT SELECT ON ALL TABLES IN SCHEMA public TO query_readonly;

-- 5. Automatically grant SELECT on future tables created by your admin user (e.g., via schema.sql)
ALTER DEFAULT PRIVILEGES FOR ROLE query_admin IN SCHEMA public
    GRANT SELECT ON TABLES TO query_readonly;
