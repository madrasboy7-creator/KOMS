-- Non-destructive migration for Prompt 03 Public Student Application & Transfer fields
ALTER TABLE "student_applications"
  ADD COLUMN IF NOT EXISTS "gender" VARCHAR(32),
  ADD COLUMN IF NOT EXISTS "blood_group" VARCHAR(16),
  ADD COLUMN IF NOT EXISTS "father_name" VARCHAR(200),
  ADD COLUMN IF NOT EXISTS "mother_name" VARCHAR(200),
  ADD COLUMN IF NOT EXISTS "whatsapp_number" VARCHAR(30),
  ADD COLUMN IF NOT EXISTS "alternate_number" VARCHAR(30),
  ADD COLUMN IF NOT EXISTS "address" TEXT,
  ADD COLUMN IF NOT EXISTS "profile_photo_url" TEXT,
  ADD COLUMN IF NOT EXISTS "is_transfer_request" BOOLEAN NOT NULL DEFAULT false;
