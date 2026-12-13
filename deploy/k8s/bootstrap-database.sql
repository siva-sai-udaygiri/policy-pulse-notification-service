-- Run separately against each service's own database as its RDS administrator.
-- Provide psql variables app_user and app_password through a protected operator session.
-- This script creates a fresh owner; rerunning CREATE ROLE is intentionally an error.
-- Revoke shared PUBLIC access before assigning the service-owned public schema.
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password'
  NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database()) \gexec
SELECT format('GRANT CONNECT, TEMPORARY ON DATABASE %I TO %I', current_database(), :'app_user') \gexec
REVOKE ALL ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO :"app_user";
GRANT USAGE, CREATE ON SCHEMA public TO :"app_user";

