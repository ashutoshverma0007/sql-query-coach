#!/bin/sh
set -eu

# Creates the dedicated read-only PostgreSQL user used by SQL Query Coach
# to execute student and LLM-generated SELECT queries safely.
psql -v ON_ERROR_STOP=1 \
     -v ro_user="$DB_READONLY_USER" \
     -v ro_pass="$DB_READONLY_PASSWORD" \
     -v admin_user="$POSTGRES_USER" \
     -v db_name="$POSTGRES_DB" \
     --username "$POSTGRES_USER" \
     --dbname "$POSTGRES_DB" <<'EOSQL'
CREATE USER :"ro_user" WITH
    PASSWORD :'ro_pass'
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOREPLICATION;

GRANT CONNECT ON DATABASE :"db_name" TO :"ro_user";
GRANT USAGE ON SCHEMA public TO :"ro_user";
REVOKE CREATE ON SCHEMA public FROM :"ro_user";

-- Grant SELECT on any existing tables and automatically on future tables created by the admin user
GRANT SELECT ON ALL TABLES IN SCHEMA public TO :"ro_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"admin_user" IN SCHEMA public
    GRANT SELECT ON TABLES TO :"ro_user";
EOSQL
