-- Non-destructive additive migration for Grand Master Public UI Management & Dojo Master Approvals

CREATE TABLE IF NOT EXISTS public.public_categories (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id    UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  name               VARCHAR(120) NOT NULL,
  code               VARCHAR(40) NOT NULL,
  description        TEXT,
  image_url          TEXT,
  status             VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
  display_order      INT NOT NULL DEFAULT 0,
  created_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT public_categories_org_code_uq UNIQUE (organisation_id, code)
);

CREATE INDEX IF NOT EXISTS public_categories_org_status_order_idx
  ON public.public_categories (organisation_id, status, display_order);

ALTER TABLE public.karate_styles
  ADD COLUMN IF NOT EXISTS category_id UUID REFERENCES public.public_categories(id) ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS image_url TEXT,
  ADD COLUMN IF NOT EXISTS features JSONB NOT NULL DEFAULT '[]'::jsonb,
  ADD COLUMN IF NOT EXISTS status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
  ADD COLUMN IF NOT EXISTS display_order INT NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS created_by_user_id UUID;

CREATE INDEX IF NOT EXISTS karate_styles_category_id_idx
  ON public.karate_styles (category_id);

ALTER TABLE public.dojos
  ADD COLUMN IF NOT EXISTS logo_url TEXT,
  ADD COLUMN IF NOT EXISTS description TEXT,
  ADD COLUMN IF NOT EXISTS category_id UUID REFERENCES public.public_categories(id) ON DELETE SET NULL,
  ADD COLUMN IF NOT EXISTS style_names JSONB NOT NULL DEFAULT '[]'::jsonb,
  ADD COLUMN IF NOT EXISTS social_links JSONB NOT NULL DEFAULT '{}'::jsonb,
  ADD COLUMN IF NOT EXISTS is_public BOOLEAN NOT NULL DEFAULT true;

ALTER TABLE public.announcements
  ADD COLUMN IF NOT EXISTS short_description VARCHAR(300),
  ADD COLUMN IF NOT EXISTS cover_image_url TEXT,
  ADD COLUMN IF NOT EXISTS scheduled_at TIMESTAMPTZ(6);

ALTER TABLE public.events
  ADD COLUMN IF NOT EXISTS banner_url TEXT,
  ADD COLUMN IF NOT EXISTS registration_info TEXT,
  ADD COLUMN IF NOT EXISTS contact_info TEXT,
  ADD COLUMN IF NOT EXISTS status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED';

ALTER TABLE public.master_authorisations
  ADD COLUMN IF NOT EXISTS application_code VARCHAR(40),
  ADD COLUMN IF NOT EXISTS address TEXT,
  ADD COLUMN IF NOT EXISTS category_id UUID,
  ADD COLUMN IF NOT EXISTS category_name VARCHAR(120),
  ADD COLUMN IF NOT EXISTS style_id UUID,
  ADD COLUMN IF NOT EXISTS style_name VARCHAR(120),
  ADD COLUMN IF NOT EXISTS dojo_name VARCHAR(200),
  ADD COLUMN IF NOT EXISTS dojo_logo_url TEXT,
  ADD COLUMN IF NOT EXISTS dojo_address TEXT,
  ADD COLUMN IF NOT EXISTS dojo_description TEXT,
  ADD COLUMN IF NOT EXISTS supporting_docs JSONB NOT NULL DEFAULT '[]'::jsonb,
  ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS phone_verified BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
  ADD COLUMN IF NOT EXISTS correction_notes TEXT;

-- Expand allowed status check constraint to include ACTION_REQUIRED
ALTER TABLE public.master_authorisations
  DROP CONSTRAINT IF EXISTS master_authorisations_status_chk;
ALTER TABLE public.master_authorisations
  ADD CONSTRAINT master_authorisations_status_chk
  CHECK (status IN ('PENDING', 'ACTION_REQUIRED', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED'));

CREATE TABLE IF NOT EXISTS public.master_approval_history (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id     UUID NOT NULL REFERENCES public.organisations(id) ON DELETE CASCADE,
  authorisation_id    UUID NOT NULL REFERENCES public.master_authorisations(id) ON DELETE CASCADE,
  dojo_application_id UUID,
  previous_status     VARCHAR(32),
  new_status          VARCHAR(32) NOT NULL,
  action_by_user_id   UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  action_date         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  remarks             TEXT
);

CREATE INDEX IF NOT EXISTS master_approval_history_org_auth_idx
  ON public.master_approval_history (organisation_id, authorisation_id);

-- Least-privilege grants + Row Level Security
GRANT SELECT, INSERT, UPDATE, DELETE ON public.public_categories TO koms_runtime;
GRANT SELECT, INSERT ON public.master_approval_history TO koms_runtime;

ALTER TABLE public.public_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.master_approval_history ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_categories' AND policyname='public_categories_select') THEN
    CREATE POLICY public_categories_select ON public.public_categories
      FOR SELECT TO koms_runtime
      USING (status = 'PUBLISHED' OR (select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_categories' AND policyname='public_categories_write') THEN
    CREATE POLICY public_categories_write ON public.public_categories
      FOR ALL TO koms_runtime
      USING ((select koms_security.is_org_grand_master(organisation_id)))
      WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='master_approval_history' AND policyname='master_approval_history_select') THEN
    CREATE POLICY master_approval_history_select ON public.master_approval_history
      FOR SELECT TO koms_runtime
      USING (
        (select koms_security.is_org_grand_master(organisation_id))
        OR EXISTS (
          SELECT 1 FROM public.master_authorisations ma
          WHERE ma.id = master_approval_history.authorisation_id
            AND ma.user_id = (select koms_security.current_user_id())
        )
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='master_approval_history' AND policyname='master_approval_history_insert') THEN
    CREATE POLICY master_approval_history_insert ON public.master_approval_history
      FOR INSERT TO koms_runtime
      WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));
  END IF;
END $$;
