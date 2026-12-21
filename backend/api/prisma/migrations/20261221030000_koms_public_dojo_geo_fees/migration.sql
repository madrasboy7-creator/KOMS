-- Non-destructive migration for Phase 2 Public Portal dojo geo, area, and published fee fields
ALTER TABLE "dojos"
  ADD COLUMN IF NOT EXISTS "area" VARCHAR(120),
  ADD COLUMN IF NOT EXISTS "latitude" DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS "longitude" DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS "entry_fee_inr" DECIMAL(12, 2),
  ADD COLUMN IF NOT EXISTS "monthly_fee_inr" DECIMAL(12, 2);

CREATE INDEX IF NOT EXISTS "dojos_area_idx" ON "dojos" ("area");
CREATE INDEX IF NOT EXISTS "dojos_pin_code_idx" ON "dojos" ("pin_code");
