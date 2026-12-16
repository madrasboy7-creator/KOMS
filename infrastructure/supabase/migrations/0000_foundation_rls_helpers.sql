-- KOMS Supabase PostgreSQL Foundation Migration (0000)
-- Ensures required PostgreSQL extensions and private security schema exist
-- before Phase 2 domain tables and Row-Level Security (RLS) policies are added.

CREATE SCHEMA IF NOT EXISTS koms_security;

CREATE EXTENSION IF NOT EXISTS "pgcrypto";
