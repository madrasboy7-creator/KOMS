# KOMS Infrastructure

This directory organizes environment configuration and database/messaging foundations for KOMS.

## Directory Layout

- `supabase/` — Supabase project configuration and PostgreSQL Row-Level Security (RLS) / SQL migrations (`migrations/`).
- `firebase/` — Firebase Cloud Messaging (FCM) configuration templates and setup guidance.

## Security Rules

- Never commit live Supabase service-role keys, database passwords, or Firebase service-account JSON credentials.
- Inject runtime credentials via environment variables or secret managers only.
