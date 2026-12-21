-- Non-destructive migration for Master Account Creation & Dojo Registration Module
ALTER TABLE "profiles"
  ADD COLUMN IF NOT EXISTS "avatar_url" TEXT,
  ADD COLUMN IF NOT EXISTS "age" INTEGER,
  ADD COLUMN IF NOT EXISTS "professional_work" VARCHAR(200),
  ADD COLUMN IF NOT EXISTS "account_code" VARCHAR(40),
  ADD COLUMN IF NOT EXISTS "password_hash" TEXT,
  ADD COLUMN IF NOT EXISTS "must_change_password" BOOLEAN NOT NULL DEFAULT false;

CREATE UNIQUE INDEX IF NOT EXISTS "profiles_account_code_key" ON "profiles" ("account_code");

ALTER TABLE "dojos"
  ADD COLUMN IF NOT EXISTS "approval_status" VARCHAR(32) NOT NULL DEFAULT 'APPROVED',
  ADD COLUMN IF NOT EXISTS "google_maps_url" TEXT,
  ADD COLUMN IF NOT EXISTS "class_days" JSONB NOT NULL DEFAULT '[]'::jsonb,
  ADD COLUMN IF NOT EXISTS "rejection_reason" TEXT,
  ADD COLUMN IF NOT EXISTS "approved_by_user_id" UUID,
  ADD COLUMN IF NOT EXISTS "approved_at" TIMESTAMPTZ(6);

CREATE INDEX IF NOT EXISTS "dojos_approval_status_idx" ON "dojos" ("approval_status");

ALTER TABLE "master_authorisations"
  ADD COLUMN IF NOT EXISTS "master_code" VARCHAR(40),
  ADD COLUMN IF NOT EXISTS "age" INTEGER,
  ADD COLUMN IF NOT EXISTS "professional_work" VARCHAR(200),
  ADD COLUMN IF NOT EXISTS "profile_image_url" TEXT;

ALTER TABLE "dojo_applications"
  ADD COLUMN IF NOT EXISTS "google_maps_url" TEXT,
  ADD COLUMN IF NOT EXISTS "class_days" JSONB NOT NULL DEFAULT '[]'::jsonb;

CREATE TABLE IF NOT EXISTS "dojo_instructors" (
  "id" UUID NOT NULL DEFAULT gen_random_uuid(),
  "organisation_id" UUID NOT NULL,
  "dojo_id" UUID NOT NULL,
  "user_id" UUID,
  "full_name" VARCHAR(200) NOT NULL,
  "phone" VARCHAR(30),
  "belt_rank" VARCHAR(80),
  "experience_years" INTEGER,
  "profile_image_url" TEXT,
  "is_primary" BOOLEAN NOT NULL DEFAULT false,
  "status" VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  "updated_at" TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT "dojo_instructors_pkey" PRIMARY KEY ("id"),
  CONSTRAINT "dojo_instructors_org_dojo_fkey" FOREIGN KEY ("organisation_id", "dojo_id")
    REFERENCES "dojos" ("organisation_id", "id") ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS "dojo_instructors_dojo_id_idx" ON "dojo_instructors" ("dojo_id");
CREATE INDEX IF NOT EXISTS "dojo_instructors_org_dojo_primary_idx" ON "dojo_instructors" ("organisation_id", "dojo_id", "is_primary");
