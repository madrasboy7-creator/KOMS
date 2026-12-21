-- KOMS Prompt 5 — Native Public Portal CMS (Additive, Non-Destructive)
-- Stores structured JSON configuration only (zero HTML/CSS/JS execution).
-- Reuses existing media_objects, events, tournaments, notifications, notification_outbox, audit_logs.

CREATE TABLE IF NOT EXISTS public.public_content_pages (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id    UUID NOT NULL REFERENCES public.organisations(id) ON DELETE CASCADE,
  page_key           VARCHAR(80) NOT NULL,
  title              VARCHAR(200) NOT NULL,
  subtitle           VARCHAR(300),
  status             VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
  draft_config       JSONB NOT NULL DEFAULT '{}'::jsonb,
  published_config   JSONB,
  version            INT NOT NULL DEFAULT 1,
  updated_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  published_at       TIMESTAMPTZ(6),
  created_at         TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT public_content_pages_org_key_uq UNIQUE (organisation_id, page_key)
);

CREATE INDEX IF NOT EXISTS public_content_pages_org_status_idx
  ON public.public_content_pages (organisation_id, status);

CREATE TABLE IF NOT EXISTS public.public_content_sections (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  page_id      UUID NOT NULL REFERENCES public.public_content_pages(id) ON DELETE CASCADE,
  section_key  VARCHAR(80) NOT NULL,
  section_type VARCHAR(48) NOT NULL,
  title        VARCHAR(200),
  sort_order   INT NOT NULL DEFAULT 0,
  is_visible   BOOLEAN NOT NULL DEFAULT true,
  config       JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at   TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT public_content_sections_page_key_uq UNIQUE (page_id, section_key)
);

CREATE INDEX IF NOT EXISTS public_content_sections_page_order_idx
  ON public.public_content_sections (page_id, sort_order);

CREATE TABLE IF NOT EXISTS public.content_revisions (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  page_id            UUID NOT NULL REFERENCES public.public_content_pages(id) ON DELETE CASCADE,
  version            INT NOT NULL,
  snapshot           JSONB NOT NULL,
  change_note        VARCHAR(500),
  created_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at         TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT content_revisions_page_version_uq UNIQUE (page_id, version)
);

CREATE INDEX IF NOT EXISTS content_revisions_page_idx
  ON public.content_revisions (page_id);

-- Least-privilege grants + Row Level Security
GRANT SELECT, INSERT, UPDATE, DELETE ON public.public_content_pages TO koms_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.public_content_sections TO koms_runtime;
GRANT SELECT, INSERT ON public.content_revisions TO koms_runtime;

ALTER TABLE public.public_content_pages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.public_content_sections ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.content_revisions ENABLE ROW LEVEL SECURITY;

-- Public reads ONLY published pages; Grand Master reads & manages all pages in own org
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_content_pages' AND policyname='public_content_pages_select') THEN
    CREATE POLICY public_content_pages_select ON public.public_content_pages
      FOR SELECT TO koms_runtime
      USING (status = 'PUBLISHED' OR (select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_content_pages' AND policyname='public_content_pages_write') THEN
    CREATE POLICY public_content_pages_write ON public.public_content_pages
      FOR ALL TO koms_runtime
      USING ((select koms_security.is_org_grand_master(organisation_id)))
      WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_content_sections' AND policyname='public_content_sections_select') THEN
    CREATE POLICY public_content_sections_select ON public.public_content_sections
      FOR SELECT TO koms_runtime
      USING (EXISTS (SELECT 1 FROM public.public_content_pages p WHERE p.id = public_content_sections.page_id));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='public_content_sections' AND policyname='public_content_sections_write') THEN
    CREATE POLICY public_content_sections_write ON public.public_content_sections
      FOR ALL TO koms_runtime
      USING (EXISTS (SELECT 1 FROM public.public_content_pages p WHERE p.id = public_content_sections.page_id AND (select koms_security.is_org_grand_master(p.organisation_id))))
      WITH CHECK (EXISTS (SELECT 1 FROM public.public_content_pages p WHERE p.id = public_content_sections.page_id AND (select koms_security.is_org_grand_master(p.organisation_id))));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='content_revisions' AND policyname='content_revisions_select') THEN
    CREATE POLICY content_revisions_select ON public.content_revisions
      FOR SELECT TO koms_runtime
      USING (EXISTS (SELECT 1 FROM public.public_content_pages p WHERE p.id = content_revisions.page_id AND (select koms_security.is_org_grand_master(p.organisation_id))));
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='content_revisions' AND policyname='content_revisions_insert') THEN
    CREATE POLICY content_revisions_insert ON public.content_revisions
      FOR INSERT TO koms_runtime
      WITH CHECK (EXISTS (SELECT 1 FROM public.public_content_pages p WHERE p.id = content_revisions.page_id AND (select koms_security.is_org_grand_master(p.organisation_id))));
  END IF;
END $$;
