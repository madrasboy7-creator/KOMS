-- KOMS Phase 6 Grand Master Portal — Additive, Non-Destructive Migration
-- Adds optional organisation profile, dojo branch, announcement status/category,
-- and Master revocation reason metadata without altering or deleting existing rows.

-- 1. Organisation profile metadata
ALTER TABLE public.organisations
  ADD COLUMN IF NOT EXISTS short_name         VARCHAR(60),
  ADD COLUMN IF NOT EXISTS description        TEXT,
  ADD COLUMN IF NOT EXISTS karate_style       VARCHAR(150),
  ADD COLUMN IF NOT EXISTS kobudo_affiliation VARCHAR(200),
  ADD COLUMN IF NOT EXISTS motto              VARCHAR(200),
  ADD COLUMN IF NOT EXISTS primary_contact    VARCHAR(150),
  ADD COLUMN IF NOT EXISTS contact_email      VARCHAR(255),
  ADD COLUMN IF NOT EXISTS official_phone     VARCHAR(30),
  ADD COLUMN IF NOT EXISTS official_address   TEXT,
  ADD COLUMN IF NOT EXISTS website            VARCHAR(255),
  ADD COLUMN IF NOT EXISTS logo_url           TEXT;

-- 2. Dojo branch metadata
ALTER TABLE public.dojos
  ADD COLUMN IF NOT EXISTS branch_identifier VARCHAR(80),
  ADD COLUMN IF NOT EXISTS district          VARCHAR(100),
  ADD COLUMN IF NOT EXISTS pin_code          VARCHAR(20),
  ADD COLUMN IF NOT EXISTS contact_number    VARCHAR(30),
  ADD COLUMN IF NOT EXISTS email             VARCHAR(255),
  ADD COLUMN IF NOT EXISTS cover_image_url   TEXT,
  ADD COLUMN IF NOT EXISTS training_info     TEXT;

-- 3. Master / role revocation metadata
ALTER TABLE public.user_role_assignments
  ADD COLUMN IF NOT EXISTS revocation_reason TEXT;

-- 4. Announcement workflow metadata (existing rows default to PUBLISHED)
ALTER TABLE public.announcements
  ADD COLUMN IF NOT EXISTS category VARCHAR(60),
  ADD COLUMN IF NOT EXISTS status   VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED';

-- 5. Supporting indexes for Grand Master directory, assignment & audit queries
CREATE INDEX IF NOT EXISTS user_role_assignments_org_active_idx
  ON public.user_role_assignments (organisation_id, is_active, revoked_at);

CREATE INDEX IF NOT EXISTS announcements_org_status_idx
  ON public.announcements (organisation_id, status);

CREATE INDEX IF NOT EXISTS dojos_org_active_idx
  ON public.dojos (organisation_id, is_active);

-- 6. RLS policy: allow Grand Master and owning Dojo Master to update announcements
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies
    WHERE schemaname = 'public'
      AND tablename = 'announcements'
      AND policyname = 'announcements_update_policy'
  ) THEN
    CREATE POLICY announcements_update_policy ON public.announcements
      FOR UPDATE TO koms_runtime
      USING (
        (select koms_security.is_org_grand_master(organisation_id))
        OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
      )
      WITH CHECK (
        (select koms_security.is_org_grand_master(organisation_id))
        OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
      );
  END IF;
END $$;

-- 7. Ensure audit_logs remains strictly append-only (no UPDATE/DELETE policies for koms_runtime)
-- (Already enforced by RLS enablement without UPDATE/DELETE policies on public.audit_logs.)
