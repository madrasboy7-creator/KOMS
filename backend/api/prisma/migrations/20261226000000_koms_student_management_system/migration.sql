-- Non-destructive additive migration for Complete Student Management System
-- (Student Profiles, Documents, Training Batches, Offline-safe Attendance, Manual INR Fee Payments & Receipts)

-- 1. Granular Senior Permissions (all disabled by default until explicitly granted by Dojo Master)
INSERT INTO public.permissions (code, name, description, scope_level)
VALUES
  ('STUDENT_EDIT', 'Edit Student Profiles', 'Create or update student personal and karate biodata within assigned dojo.', 'DOJO'),
  ('ATTENDANCE_EDIT', 'Edit Marked Attendance', 'Modify previously marked attendance entries with audit trail within assigned dojo.', 'DOJO'),
  ('FEE_CONFIG', 'Configure Dojo Fees', 'Create and update dojo-specific fee categories and default INR amounts.', 'DOJO'),
  ('REPORT_VIEW', 'View Dojo Reports', 'View and export dojo-specific student, attendance, and manual INR fee reports.', 'DOJO')
ON CONFLICT (code) DO NOTHING;

-- 2. Training Batches per Dojo
CREATE TABLE IF NOT EXISTS public.training_batches (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id   UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  dojo_id           UUID NOT NULL,
  name              VARCHAR(120) NOT NULL,
  code              VARCHAR(40) NOT NULL,
  schedule_summary  VARCHAR(255),
  start_time        VARCHAR(16),
  end_time          VARCHAR(16),
  instructor_name   VARCHAR(150),
  max_capacity      INT,
  is_active         BOOLEAN NOT NULL DEFAULT true,
  created_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  updated_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at        TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  updated_at        TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT training_batches_org_dojo_fk
    FOREIGN KEY (organisation_id, dojo_id) REFERENCES public.dojos(organisation_id, id) ON DELETE RESTRICT,
  CONSTRAINT training_batches_org_dojo_id_uq UNIQUE (organisation_id, dojo_id, id),
  CONSTRAINT training_batches_dojo_code_uq UNIQUE (dojo_id, code),
  CONSTRAINT training_batches_capacity_chk CHECK (max_capacity IS NULL OR max_capacity > 0)
);

CREATE INDEX IF NOT EXISTS training_batches_org_idx ON public.training_batches (organisation_id);
CREATE INDEX IF NOT EXISTS training_batches_dojo_active_idx ON public.training_batches (dojo_id, is_active);

-- 3. Extended Student Personal & Karate Profiles (1:1 per Dojo Membership)
CREATE TABLE IF NOT EXISTS public.student_profiles (
  id                         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id            UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  dojo_id                    UUID NOT NULL,
  membership_id              UUID NOT NULL UNIQUE,
  user_id                    UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  date_of_birth              DATE,
  gender                     VARCHAR(32),
  blood_group                VARCHAR(16),
  photo_url                  TEXT,
  photo_media_id             UUID REFERENCES public.media_objects(id) ON DELETE SET NULL,
  father_name                VARCHAR(200),
  mother_name                VARCHAR(200),
  primary_whatsapp           VARCHAR(30),
  alternate_phone            VARCHAR(30),
  residential_address        TEXT,
  branch_code                VARCHAR(80),
  assigned_master_user_id    UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  assigned_senior_user_id    UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  karate_style_id            UUID REFERENCES public.karate_styles(id) ON DELETE SET NULL,
  dan_kyu_grade              VARCHAR(64),
  previous_grading_date      DATE,
  next_grading_eligible_date DATE,
  training_batch_id          UUID,
  registration_date          DATE,
  emergency_contact          VARCHAR(120),
  medical_notes              TEXT,
  created_by_user_id         UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  updated_by_user_id         UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at                 TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  updated_at                 TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT student_profiles_org_dojo_fk
    FOREIGN KEY (organisation_id, dojo_id) REFERENCES public.dojos(organisation_id, id) ON DELETE RESTRICT,
  CONSTRAINT student_profiles_membership_fk
    FOREIGN KEY (organisation_id, dojo_id, membership_id) REFERENCES public.memberships(organisation_id, dojo_id, id) ON DELETE CASCADE,
  CONSTRAINT student_profiles_org_dojo_membership_uq
    UNIQUE (organisation_id, dojo_id, membership_id),
  CONSTRAINT student_profiles_batch_fk
    FOREIGN KEY (training_batch_id) REFERENCES public.training_batches(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS student_profiles_org_idx ON public.student_profiles (organisation_id);
CREATE INDEX IF NOT EXISTS student_profiles_dojo_batch_idx ON public.student_profiles (dojo_id, training_batch_id);
CREATE INDEX IF NOT EXISTS student_profiles_user_idx ON public.student_profiles (user_id);

-- 4. Student Supporting Documents (ID Proof, Medical, Consent, Passport Photo Archive)
CREATE TABLE IF NOT EXISTS public.student_documents (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id    UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  dojo_id            UUID NOT NULL,
  membership_id      UUID NOT NULL,
  document_type      VARCHAR(64) NOT NULL DEFAULT 'OTHER',
  title              VARCHAR(160) NOT NULL,
  media_object_id    UUID REFERENCES public.media_objects(id) ON DELETE SET NULL,
  file_url           TEXT NOT NULL,
  uploaded_by_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT student_documents_membership_fk
    FOREIGN KEY (organisation_id, dojo_id, membership_id) REFERENCES public.memberships(organisation_id, dojo_id, id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS student_documents_dojo_membership_idx
  ON public.student_documents (dojo_id, membership_id);

-- 5. Additive Attendance Columns (Batch linking & idempotent offline sync deduplication)
ALTER TABLE public.attendance_sessions
  ADD COLUMN IF NOT EXISTS training_batch_id UUID;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'attendance_sessions_batch_fk'
  ) THEN
    ALTER TABLE public.attendance_sessions
      ADD CONSTRAINT attendance_sessions_batch_fk
      FOREIGN KEY (training_batch_id)
      REFERENCES public.training_batches(id)
      ON DELETE SET NULL;
  END IF;
END $$;

-- Enforce same-dojo integrity when training_batch_id is assigned without nullable-column SET NULL trap
CREATE OR REPLACE FUNCTION koms_security.trg_validate_training_batch_dojo()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_batch_dojo uuid;
BEGIN
  IF NEW.training_batch_id IS NOT NULL THEN
    SELECT tb.dojo_id INTO v_batch_dojo
    FROM public.training_batches tb
    WHERE tb.id = NEW.training_batch_id;

    IF v_batch_dojo IS NULL OR v_batch_dojo <> NEW.dojo_id THEN
      RAISE EXCEPTION 'training_batch_id % does not belong to dojo %', NEW.training_batch_id, NEW.dojo_id;
    END IF;
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_student_profiles_batch_dojo ON public.student_profiles;
CREATE TRIGGER trg_student_profiles_batch_dojo
  BEFORE INSERT OR UPDATE OF training_batch_id, dojo_id ON public.student_profiles
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_validate_training_batch_dojo();

DROP TRIGGER IF EXISTS trg_attendance_sessions_batch_dojo ON public.attendance_sessions;
CREATE TRIGGER trg_attendance_sessions_batch_dojo
  BEFORE INSERT OR UPDATE OF training_batch_id, dojo_id ON public.attendance_sessions
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_validate_training_batch_dojo();

CREATE INDEX IF NOT EXISTS attendance_sessions_dojo_batch_idx
  ON public.attendance_sessions (dojo_id, training_batch_id, session_date);

CREATE UNIQUE INDEX IF NOT EXISTS attendance_sessions_dojo_date_batch_uq
  ON public.attendance_sessions (dojo_id, session_date, training_batch_id)
  WHERE training_batch_id IS NOT NULL;

ALTER TABLE public.attendance_records
  ADD COLUMN IF NOT EXISTS client_mutation_id VARCHAR(120),
  ADD COLUMN IF NOT EXISTS client_marked_at TIMESTAMPTZ(6);

CREATE UNIQUE INDEX IF NOT EXISTS attendance_records_client_mutation_uq
  ON public.attendance_records (client_mutation_id)
  WHERE client_mutation_id IS NOT NULL;

-- 6. Fee Categories Extension & Permanent Immutable Manual Fee Payments + Receipts
ALTER TABLE public.fee_types
  ADD COLUMN IF NOT EXISTS fee_category VARCHAR(48) NOT NULL DEFAULT 'OTHER',
  ADD COLUMN IF NOT EXISTS description TEXT;

CREATE TABLE IF NOT EXISTS public.fee_payments (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id   UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  dojo_id           UUID NOT NULL,
  fee_assessment_id UUID NOT NULL,
  membership_id     UUID NOT NULL,
  amount_paid_inr   DECIMAL(12, 2) NOT NULL,
  payment_method    VARCHAR(32) NOT NULL DEFAULT 'CASH',
  payment_date      DATE NOT NULL DEFAULT CURRENT_DATE,
  reference_note    VARCHAR(200),
  remarks           TEXT,
  is_waiver         BOOLEAN NOT NULL DEFAULT false,
  recorded_by_user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  recorded_at       TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  created_at        TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  CONSTRAINT fee_payments_org_dojo_id_uq UNIQUE (organisation_id, dojo_id, id),
  CONSTRAINT fee_payments_assessment_fk
    FOREIGN KEY (organisation_id, dojo_id, fee_assessment_id) REFERENCES public.fee_assessments(organisation_id, dojo_id, id) ON DELETE RESTRICT,
  CONSTRAINT fee_payments_membership_fk
    FOREIGN KEY (organisation_id, dojo_id, membership_id) REFERENCES public.memberships(organisation_id, dojo_id, id) ON DELETE RESTRICT,
  CONSTRAINT fee_payments_amount_nonneg_chk CHECK (amount_paid_inr >= 0),
  CONSTRAINT fee_payments_method_chk CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'OTHER'))
);

CREATE INDEX IF NOT EXISTS fee_payments_dojo_date_idx ON public.fee_payments (dojo_id, payment_date DESC);
CREATE INDEX IF NOT EXISTS fee_payments_assessment_idx ON public.fee_payments (fee_assessment_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS fee_payments_membership_idx ON public.fee_payments (membership_id, recorded_at DESC);

CREATE TABLE IF NOT EXISTS public.fee_receipts (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  organisation_id   UUID NOT NULL REFERENCES public.organisations(id) ON DELETE RESTRICT,
  dojo_id           UUID NOT NULL,
  fee_payment_id    UUID NOT NULL UNIQUE,
  fee_assessment_id UUID NOT NULL,
  membership_id     UUID NOT NULL,
  receipt_number    VARCHAR(80) NOT NULL UNIQUE,
  currency_code     CHAR(3) NOT NULL DEFAULT 'INR',
  amount_paid_inr   DECIMAL(12, 2) NOT NULL,
  balance_after_inr DECIMAL(12, 2) NOT NULL,
  payment_method    VARCHAR(32) NOT NULL DEFAULT 'CASH',
  payment_date      DATE NOT NULL DEFAULT CURRENT_DATE,
  issued_by_user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  issued_at         TIMESTAMPTZ(6) NOT NULL DEFAULT now(),
  snapshot          JSONB NOT NULL DEFAULT '{}'::jsonb,
  CONSTRAINT fee_receipts_payment_fk
    FOREIGN KEY (organisation_id, dojo_id, fee_payment_id) REFERENCES public.fee_payments(organisation_id, dojo_id, id) ON DELETE RESTRICT,
  CONSTRAINT fee_receipts_assessment_fk
    FOREIGN KEY (organisation_id, dojo_id, fee_assessment_id) REFERENCES public.fee_assessments(organisation_id, dojo_id, id) ON DELETE RESTRICT,
  CONSTRAINT fee_receipts_membership_fk
    FOREIGN KEY (organisation_id, dojo_id, membership_id) REFERENCES public.memberships(organisation_id, dojo_id, id) ON DELETE RESTRICT,
  CONSTRAINT fee_receipts_org_dojo_payment_uq UNIQUE (organisation_id, dojo_id, fee_payment_id),
  CONSTRAINT fee_receipts_currency_inr_chk CHECK (currency_code = 'INR')
);

CREATE INDEX IF NOT EXISTS fee_receipts_membership_idx ON public.fee_receipts (membership_id, issued_at DESC);
CREATE INDEX IF NOT EXISTS fee_receipts_dojo_idx ON public.fee_receipts (dojo_id, issued_at DESC);

-- 7. Immutability protection trigger for fee_payments and fee_receipts
CREATE OR REPLACE FUNCTION koms_security.trg_prevent_immutable_fee_ledger()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  RAISE EXCEPTION 'Fee payment and receipt ledger records are permanent and cannot be modified or deleted';
END;
$$;

DROP TRIGGER IF EXISTS trg_fee_payments_immutable ON public.fee_payments;
CREATE TRIGGER trg_fee_payments_immutable
  BEFORE UPDATE OR DELETE ON public.fee_payments
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_prevent_immutable_fee_ledger();

DROP TRIGGER IF EXISTS trg_fee_receipts_immutable ON public.fee_receipts;
CREATE TRIGGER trg_fee_receipts_immutable
  BEFORE UPDATE OR DELETE ON public.fee_receipts
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_prevent_immutable_fee_ledger();

-- 8. Row Level Security & Least-Privilege Grants to koms_runtime
GRANT SELECT, INSERT, UPDATE, DELETE ON public.training_batches TO koms_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.student_profiles TO koms_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.student_documents TO koms_runtime;
GRANT SELECT, INSERT ON public.fee_payments TO koms_runtime;
GRANT SELECT, INSERT ON public.fee_receipts TO koms_runtime;

ALTER TABLE public.training_batches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_documents ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fee_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fee_receipts ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
  -- TRAINING_BATCHES
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='training_batches' AND policyname='training_batches_select') THEN
    CREATE POLICY training_batches_select ON public.training_batches
      FOR SELECT TO koms_runtime
      USING (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_VIEW'))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_VIEW'))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
        OR (select koms_security.has_active_dojo_member(organisation_id, dojo_id))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='training_batches' AND policyname='training_batches_write') THEN
    CREATE POLICY training_batches_write ON public.training_batches
      FOR ALL TO koms_runtime
      USING ((select koms_security.is_dojo_master(organisation_id, dojo_id)))
      WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));
  END IF;

  -- STUDENT_PROFILES (No Grand Master unrestricted access)
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='student_profiles' AND policyname='student_profiles_select') THEN
    CREATE POLICY student_profiles_select ON public.student_profiles
      FOR SELECT TO koms_runtime
      USING (
        user_id = (select koms_security.current_user_id())
        OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_VIEW'))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='student_profiles' AND policyname='student_profiles_insert') THEN
    CREATE POLICY student_profiles_insert ON public.student_profiles
      FOR INSERT TO koms_runtime
      WITH CHECK (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='student_profiles' AND policyname='student_profiles_update') THEN
    CREATE POLICY student_profiles_update ON public.student_profiles
      FOR UPDATE TO koms_runtime
      USING (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      )
      WITH CHECK (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      );
  END IF;

  -- STUDENT_DOCUMENTS
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='student_documents' AND policyname='student_documents_select') THEN
    CREATE POLICY student_documents_select ON public.student_documents
      FOR SELECT TO koms_runtime
      USING (
        (select koms_security.is_active_member_self(membership_id))
        OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_VIEW'))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='student_documents' AND policyname='student_documents_write') THEN
    CREATE POLICY student_documents_write ON public.student_documents
      FOR ALL TO koms_runtime
      USING (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      )
      WITH CHECK (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_EDIT'))
      );
  END IF;

  -- FEE_PAYMENTS (Permanent Append-Only Ledger)
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='fee_payments' AND policyname='fee_payments_select') THEN
    CREATE POLICY fee_payments_select ON public.fee_payments
      FOR SELECT TO koms_runtime
      USING (
        (select koms_security.is_active_member_self(membership_id))
        OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_VIEW'))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='fee_payments' AND policyname='fee_payments_insert') THEN
    CREATE POLICY fee_payments_insert ON public.fee_payments
      FOR INSERT TO koms_runtime
      WITH CHECK (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
      );
  END IF;

  -- FEE_RECEIPTS (Permanent Append-Only Receipts)
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='fee_receipts' AND policyname='fee_receipts_select') THEN
    CREATE POLICY fee_receipts_select ON public.fee_receipts
      FOR SELECT TO koms_runtime
      USING (
        (select koms_security.is_active_member_self(membership_id))
        OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_VIEW'))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
      );
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='fee_receipts' AND policyname='fee_receipts_insert') THEN
    CREATE POLICY fee_receipts_insert ON public.fee_receipts
      FOR INSERT TO koms_runtime
      WITH CHECK (
        (select koms_security.is_dojo_master(organisation_id, dojo_id))
        OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
      );
  END IF;
END $$;
