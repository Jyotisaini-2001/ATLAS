\set ON_ERROR_STOP on
\getenv atlas_password ATLAS_DB_PASSWORD

-- Run with a local PostgreSQL administrative connection.
-- psql quotes the password as an SQL literal; do not put credentials in this file.
SELECT format('CREATE ROLE atlas_app LOGIN PASSWORD %L', :'atlas_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'atlas_app') \gexec

SELECT 'CREATE DATABASE atlas OWNER atlas_app'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'atlas') \gexec

SELECT 'CREATE DATABASE atlas_test OWNER atlas_app'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'atlas_test') \gexec
