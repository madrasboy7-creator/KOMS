-- KOMS Phase 1 — Master Authorisations & Dojo Registration Approvals (Additive, Non-Destructive)

CREATE TABLE IF NOT EXISTS public.master_authorisations (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id     UUID NOT NULL REFERENCES public.organisations(id) ON DELETE CASCADE,
  user_id             UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  status              VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  qualification       TEXT,
  experience_years    INT,
  trained_under       VARCHAR(200),
  achievements        TEXT,
  notes               TEXT,
  reviewed_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  reviewed_at         TIMESTAMPTZ(6),
  created_at          TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT master_authorisations_org_user_uq UNIQUE (organisation_id, user_id),
  CONSTRAINT master_authorisations_status_chk CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED'))
);

CREATE INDEX IF NOT EXISTS master_authorisations_org_status_idx
  ON public.master_authorisations (organisation_id, status);

CREATE TABLE IF NOT EXISTS public.dojo_applications (
  id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id         UUID NOT NULL REFERENCES public.organisations(id) ON DELETE CASCADE,
  master_authorisation_id UUID REFERENCES public.master_authorisations(id) ON DELETE SET NULL,
  applicant_user_id       UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  proposed_name           VARCHAR(200) NOT NULL,
  proposed_code           VARCHAR(50) NOT NULL,
  address                 TEXT,
  city                    VARCHAR(100),
  area                    VARCHAR(120),
  district                VARCHAR(100),
  state                   VARCHAR(100),
  pin_code                VARCHAR(20),
  contact_number          VARCHAR(30),
  email                   VARCHAR(255),
  master_experience       TEXT,
  trained_under           VARCHAR(200),
  achievements            TEXT,
  training_timings        TEXT,
  entry_fee_inr           DECIMAL(12, 2),
  monthly_fee_inr         DECIMAL(12, 2),
  photo_urls              JSONB NOT NULL DEFAULT '[]'::jsonb,
  status                  VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  review_notes            TEXT,
  approved_dojo_id        UUID,
  reviewed_by_user_id     UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  reviewed_at             TIMESTAMPTZ(6),
  submitted_at            TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at              TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at              TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT dojo_applications_status_chk CHECK (status IN ('PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED'))
);

CREATE INDEX IF NOT EXISTS dojo_applications_org_status_idx
  ON public.dojo_applications (organisation_id, status);

CREATE INDEX IF NOT EXISTS dojo_applications_applicant_idx
  ON public.dojo_applications (applicant_user_id);

-- Least-privilege grants + Row Level Security
GRANT SELECT, INSERT, UPDATE ON public.master_authorisations TO koms_runtime;
GRANT SELECT, INSERT, UPDATE ON public.dojo_applications TO koms_runtime;

ALTER TABLE public.master_authorisations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.dojo_applications ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='master_authorisations' AND policyname='master_auth_select') THEN
    CREATE POLICY master_auth_select ON public.master_authorisations
      FOR SELECT TO koms_runtime
      USING (user_id = (select koms_security.current_user_id()) OR (select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='master_authorisations' AND policyname='master_auth_gm_write') THEN
    CREATE POLICY master_auth_gm_write ON public.master_authorisations
      FOR ALL TO koms_runtime
      USING ((select koms_security.is_org_grand_master(organisation_id)))
      WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='dojo_applications' AND policyname='dojo_app_select') THEN
    CREATE POLICY dojo_app_select ON public.dojo_applications
      FOR SELECT TO koms_runtime
      USING (applicant_user_id = (select koms_security.current_user_id()) OR (select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='dojo_applications' AND policyname='dojo_app_insert') THEN
    CREATE POLICY dojo_app_insert ON public.dojo_applications
      FOR INSERT TO koms_runtime
      WITH CHECK (
        applicant_user_id = (select koms_security.current_user_id())
        AND status = 'PENDING'
        AND EXISTS (
          SELECT 1 FROM public.master_authorisations ma
          WHERE ma.user_id = applicant_user_id
            AND ma.organisation_id = organisation_id
            AND ma.status = 'APPROVED'
        )
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='dojo_applications' AND policyname='dojo_app_gm_update') THEN
    CREATE POLICY dojo_app_gm_update ON public.dojo_applications
      FOR UPDATE TO koms_runtime
      USING ((select koms_security.is_org_grand_master(organisation_id)))
      WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));
  END IF;
END $$;
