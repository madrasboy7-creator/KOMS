-- KOMS Phase 2 Security, Constraints, Triggers & Row-Level Security Migration
-- Target: PostgreSQL 15+ / Supabase PostgreSQL

-- ============================================================================
-- 1. NON-EXPOSED SECURITY SCHEMA & LEAST-PRIVILEGE RUNTIME ROLE
-- ============================================================================

CREATE SCHEMA IF NOT EXISTS koms_security;
REVOKE ALL ON SCHEMA koms_security FROM PUBLIC;

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'koms_runtime') THEN
    CREATE ROLE koms_runtime WITH
      NOSUPERUSER
      NOCREATEDB
      NOCREATEROLE
      NOBYPASSRLS
      NOREPLICATION
      NOLOGIN;
  END IF;
END $$;

GRANT USAGE ON SCHEMA public TO koms_runtime;
GRANT USAGE ON SCHEMA koms_security TO koms_runtime;

-- ============================================================================
-- 2. TRANSACTION-LOCAL CONTEXT & AUTHORIZATION HELPERS
-- ============================================================================

CREATE OR REPLACE FUNCTION koms_security.current_user_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $$
  SELECT COALESCE(
    NULLIF(current_setting('koms.user_id', true), '')::uuid,
    NULLIF(current_setting('request.jwt.claim.sub', true), '')::uuid
  );
$$;

CREATE OR REPLACE FUNCTION koms_security.current_portal_role()
RETURNS text
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $$
  SELECT COALESCE(NULLIF(current_setting('koms.portal_role', true), ''), 'PUBLIC');
$$;

CREATE OR REPLACE FUNCTION koms_security.current_organisation_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $$
  SELECT NULLIF(current_setting('koms.organisation_id', true), '')::uuid;
$$;

CREATE OR REPLACE FUNCTION koms_security.current_dojo_id()
RETURNS uuid
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $$
  SELECT NULLIF(current_setting('koms.dojo_id', true), '')::uuid;
$$;

CREATE OR REPLACE FUNCTION koms_security.is_org_grand_master(p_org_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_portal_role()) = 'GRAND_MASTER'
    AND (select koms_security.current_user_id()) IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.user_role_assignments ura
      JOIN public.roles r ON r.id = ura.role_id
      WHERE ura.user_id = (select koms_security.current_user_id())
        AND ura.organisation_id = p_org_id
        AND ura.dojo_id IS NULL
        AND ura.is_active = true
        AND ura.revoked_at IS NULL
        AND r.code = 'GRAND_MASTER'::public."RoleCode"
    );
$$;

CREATE OR REPLACE FUNCTION koms_security.is_dojo_master(p_org_id uuid, p_dojo_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_portal_role()) = 'MASTER'
    AND (select koms_security.current_user_id()) IS NOT NULL
    AND p_dojo_id IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.user_role_assignments ura
      JOIN public.roles r ON r.id = ura.role_id
      WHERE ura.user_id = (select koms_security.current_user_id())
        AND ura.organisation_id = p_org_id
        AND ura.dojo_id = p_dojo_id
        AND ura.is_active = true
        AND ura.revoked_at IS NULL
        AND r.code = 'MASTER'::public."RoleCode"
    );
$$;

CREATE OR REPLACE FUNCTION koms_security.has_senior_permission(
  p_org_id uuid,
  p_dojo_id uuid,
  p_perm_code text
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_portal_role()) = 'SENIOR'
    AND (select koms_security.current_user_id()) IS NOT NULL
    AND p_dojo_id IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.user_role_assignments ura
      JOIN public.roles r ON r.id = ura.role_id
      WHERE ura.user_id = (select koms_security.current_user_id())
        AND ura.organisation_id = p_org_id
        AND ura.dojo_id = p_dojo_id
        AND ura.is_active = true
        AND ura.revoked_at IS NULL
        AND r.code = 'SENIOR'::public."RoleCode"
    )
    AND EXISTS (
      SELECT 1
      FROM public.senior_permission_grants spg
      JOIN public.permissions p ON p.id = spg.permission_id
      WHERE spg.organisation_id = p_org_id
        AND spg.dojo_id = p_dojo_id
        AND spg.senior_user_id = (select koms_security.current_user_id())
        AND spg.is_active = true
        AND spg.revoked_at IS NULL
        AND (spg.expires_at IS NULL OR spg.expires_at > now())
        AND p.code = p_perm_code
    );
$$;

CREATE OR REPLACE FUNCTION koms_security.has_active_dojo_member(p_org_id uuid, p_dojo_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_portal_role()) = 'STUDENT'
    AND (select koms_security.current_user_id()) IS NOT NULL
    AND p_dojo_id IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.memberships m
      JOIN public.user_role_assignments ura
        ON ura.user_id = m.user_id
       AND ura.organisation_id = m.organisation_id
       AND ura.dojo_id = m.dojo_id
      JOIN public.roles r ON r.id = ura.role_id
      WHERE m.user_id = (select koms_security.current_user_id())
        AND m.organisation_id = p_org_id
        AND m.dojo_id = p_dojo_id
        AND m.status = 'ACTIVE'::public."MembershipStatus"
        AND ura.is_active = true
        AND ura.revoked_at IS NULL
        AND r.code = 'STUDENT'::public."RoleCode"
    );
$$;

CREATE OR REPLACE FUNCTION koms_security.is_active_member_self(p_membership_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_portal_role()) = 'STUDENT'
    AND (select koms_security.current_user_id()) IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.memberships m
      JOIN public.user_role_assignments ura
        ON ura.user_id = m.user_id
       AND ura.organisation_id = m.organisation_id
       AND ura.dojo_id = m.dojo_id
      JOIN public.roles r ON r.id = ura.role_id
      WHERE m.id = p_membership_id
        AND m.user_id = (select koms_security.current_user_id())
        AND m.status = 'ACTIVE'::public."MembershipStatus"
        AND ura.is_active = true
        AND ura.revoked_at IS NULL
        AND r.code = 'STUDENT'::public."RoleCode"
    );
$$;

CREATE OR REPLACE FUNCTION koms_security.is_dojo_participant_user(
  p_org_id uuid,
  p_dojo_id uuid,
  p_user_id uuid
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.user_role_assignments ura
    WHERE ura.user_id = p_user_id
      AND ura.organisation_id = p_org_id
      AND ura.is_active = true
      AND ura.revoked_at IS NULL
      AND (ura.dojo_id IS NULL OR ura.dojo_id = p_dojo_id)
  );
$$;

CREATE OR REPLACE FUNCTION koms_security.is_assigned_judge(p_category_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT (select koms_security.current_user_id()) IS NOT NULL
    AND EXISTS (
      SELECT 1
      FROM public.judge_assignments ja
      WHERE ja.category_id = p_category_id
        AND ja.judge_user_id = (select koms_security.current_user_id())
    );
$$;

REVOKE ALL ON FUNCTION koms_security.current_user_id() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.current_portal_role() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.current_organisation_id() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.current_dojo_id() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.is_org_grand_master(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.is_dojo_master(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.has_senior_permission(uuid, uuid, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.has_active_dojo_member(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.is_active_member_self(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.is_dojo_participant_user(uuid, uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.is_assigned_judge(uuid) FROM PUBLIC;

GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA koms_security TO koms_runtime;

-- ============================================================================
-- 3. CONSTRAINTS & PARTIAL UNIQUE INDEXES
-- ============================================================================

DO $$
DECLARE
  r record;
BEGIN
  FOR r IN
    SELECT table_name
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND column_name = 'updated_at'
  LOOP
    EXECUTE format('ALTER TABLE public.%I ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP', r.table_name);
  END LOOP;
END $$;

ALTER TABLE public.dojo_settings
  ADD CONSTRAINT dojo_settings_currency_inr_chk CHECK (currency_code = 'INR'),
  ADD CONSTRAINT dojo_settings_grace_minutes_chk CHECK (attendance_grace_minutes >= 0);

-- Prevent duplicate active applications per dojo by email or user_id
CREATE UNIQUE INDEX student_applications_pending_email_uq
  ON public.student_applications (dojo_id, LOWER(applicant_email))
  WHERE status IN ('PENDING'::public."ApplicationStatus", 'NEEDS_CORRECTION'::public."ApplicationStatus");

CREATE UNIQUE INDEX student_applications_pending_user_uq
  ON public.student_applications (dojo_id, applicant_user_id)
  WHERE applicant_user_id IS NOT NULL
    AND status IN ('PENDING'::public."ApplicationStatus", 'NEEDS_CORRECTION'::public."ApplicationStatus");

ALTER TABLE public.fee_types
  ADD CONSTRAINT fee_types_default_amount_nonneg_chk CHECK (default_amount_inr >= 0);

ALTER TABLE public.fee_assessments
  ADD CONSTRAINT fee_assessments_currency_inr_chk CHECK (currency_code = 'INR'),
  ADD CONSTRAINT fee_assessments_period_order_chk CHECK (billing_period_end >= billing_period_start),
  ADD CONSTRAINT fee_assessments_amount_due_nonneg_chk CHECK (amount_due_inr >= 0),
  ADD CONSTRAINT fee_assessments_amount_received_nonneg_chk CHECK (amount_received_inr >= 0),
  ADD CONSTRAINT fee_assessments_received_lte_due_chk CHECK (amount_received_inr <= amount_due_inr),
  ADD CONSTRAINT fee_assessments_balance_nonneg_chk CHECK (outstanding_balance_inr >= 0),
  ADD CONSTRAINT fee_assessments_status_consistency_chk CHECK (
    (status = 'PAID'::public."FeeStatus" AND amount_received_inr = amount_due_inr AND outstanding_balance_inr = 0)
    OR (status = 'PENDING'::public."FeeStatus" AND amount_received_inr = 0 AND amount_due_inr > 0 AND outstanding_balance_inr = amount_due_inr)
    OR (status = 'PARTIAL'::public."FeeStatus" AND amount_received_inr > 0 AND amount_received_inr < amount_due_inr AND outstanding_balance_inr = amount_due_inr - amount_received_inr)
    OR (status = 'WAIVED'::public."FeeStatus" AND outstanding_balance_inr = 0 AND amount_received_inr <= amount_due_inr)
  );

ALTER TABLE public.events
  ADD CONSTRAINT events_time_order_chk CHECK (ends_at >= starts_at),
  ADD CONSTRAINT events_max_participants_chk CHECK (max_participants IS NULL OR max_participants > 0);

ALTER TABLE public.tournament_categories
  ADD CONSTRAINT tournament_categories_kobudo_equipment_chk CHECK (
    (category_type = 'KOBUDO'::public."TournamentCategoryType" AND kobudo_equipment IS NOT NULL)
    OR (category_type <> 'KOBUDO'::public."TournamentCategoryType" AND kobudo_equipment IS NULL)
  );

ALTER TABLE public.judge_assignments
  ADD CONSTRAINT judge_assignments_slot_range_chk CHECK (judge_slot BETWEEN 1 AND 5);

ALTER TABLE public.judge_scores
  ADD CONSTRAINT judge_scores_range_chk CHECK (raw_score >= 1.00 AND raw_score <= 10.00);

ALTER TABLE public.tournament_results
  ADD CONSTRAINT tournament_results_judge_count_chk CHECK (judge_count = 5),
  ADD CONSTRAINT tournament_results_lowest_range_chk CHECK (dropped_lowest_score >= 1.00 AND dropped_lowest_score <= 10.00),
  ADD CONSTRAINT tournament_results_highest_range_chk CHECK (dropped_highest_score >= dropped_lowest_score AND dropped_highest_score <= 10.00),
  ADD CONSTRAINT tournament_results_final_range_chk CHECK (final_score >= 3.00 AND final_score <= 30.00);

ALTER TABLE public.media_objects
  ADD CONSTRAINT media_objects_byte_size_chk CHECK (byte_size >= 0);

-- ============================================================================
-- 4. BUSINESS INVARIANT & AUDIT HISTORY TRIGGERS
-- ============================================================================

-- 4A. Enforce role scope & active membership gate for STUDENT role
CREATE OR REPLACE FUNCTION koms_security.trg_validate_user_role_assignment()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_role_code public."RoleCode";
  v_has_active_membership boolean;
BEGIN
  SELECT r.code INTO v_role_code
  FROM public.roles r
  WHERE r.id = NEW.role_id;

  IF v_role_code IS NULL THEN
    RAISE EXCEPTION 'Invalid role_id: %', NEW.role_id;
  END IF;

  IF v_role_code = 'GRAND_MASTER'::public."RoleCode" AND NEW.dojo_id IS NOT NULL THEN
    RAISE EXCEPTION 'GRAND_MASTER assignment must be organisation-scoped (dojo_id must be NULL)';
  END IF;

  IF v_role_code <> 'GRAND_MASTER'::public."RoleCode" AND NEW.dojo_id IS NULL THEN
    RAISE EXCEPTION '% assignment must be dojo-scoped (dojo_id cannot be NULL)', v_role_code;
  END IF;

  IF v_role_code = 'STUDENT'::public."RoleCode" AND NEW.is_active = true AND NEW.revoked_at IS NULL THEN
    SELECT EXISTS (
      SELECT 1
      FROM public.memberships m
      WHERE m.user_id = NEW.user_id
        AND m.organisation_id = NEW.organisation_id
        AND m.dojo_id = NEW.dojo_id
        AND m.status = 'ACTIVE'::public."MembershipStatus"
    ) INTO v_has_active_membership;

    IF NOT v_has_active_membership THEN
      RAISE EXCEPTION 'STUDENT role requires an ACTIVE membership in the target dojo';
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_validate_user_role_assignment
  BEFORE INSERT OR UPDATE ON public.user_role_assignments
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_validate_user_role_assignment();

-- 4B. Validate senior permission grants belong to a dojo SENIOR granted by a dojo MASTER
CREATE OR REPLACE FUNCTION koms_security.trg_validate_senior_permission_grant()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_is_senior boolean;
  v_is_master boolean;
BEGIN
  SELECT EXISTS (
    SELECT 1
    FROM public.user_role_assignments ura
    JOIN public.roles r ON r.id = ura.role_id
    WHERE ura.user_id = NEW.senior_user_id
      AND ura.organisation_id = NEW.organisation_id
      AND ura.dojo_id = NEW.dojo_id
      AND ura.is_active = true
      AND ura.revoked_at IS NULL
      AND r.code = 'SENIOR'::public."RoleCode"
  ) INTO v_is_senior;

  IF NOT v_is_senior THEN
    RAISE EXCEPTION 'senior_user_id must hold an active SENIOR assignment in the target dojo';
  END IF;

  SELECT EXISTS (
    SELECT 1
    FROM public.user_role_assignments ura
    JOIN public.roles r ON r.id = ura.role_id
    WHERE ura.user_id = NEW.granted_by_master_id
      AND ura.organisation_id = NEW.organisation_id
      AND ura.dojo_id = NEW.dojo_id
      AND ura.is_active = true
      AND ura.revoked_at IS NULL
      AND r.code = 'MASTER'::public."RoleCode"
  ) INTO v_is_master;

  IF NOT v_is_master THEN
    RAISE EXCEPTION 'granted_by_master_id must hold an active MASTER assignment in the target dojo';
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_validate_senior_permission_grant
  BEFORE INSERT OR UPDATE ON public.senior_permission_grants
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_validate_senior_permission_grant();

-- 4C. Membership linked to an application requires APPROVED status in same org/dojo
CREATE OR REPLACE FUNCTION koms_security.trg_validate_membership_application()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_app_status public."ApplicationStatus";
  v_app_org uuid;
  v_app_dojo uuid;
BEGIN
  IF NEW.application_id IS NOT NULL THEN
    SELECT sa.status, sa.organisation_id, sa.dojo_id
    INTO v_app_status, v_app_org, v_app_dojo
    FROM public.student_applications sa
    WHERE sa.id = NEW.application_id;

    IF v_app_status IS NULL THEN
      RAISE EXCEPTION 'Referenced student application not found: %', NEW.application_id;
    END IF;

    IF v_app_status <> 'APPROVED'::public."ApplicationStatus" THEN
      RAISE EXCEPTION 'Membership cannot be activated from unapproved application status: %', v_app_status;
    END IF;

    IF v_app_org <> NEW.organisation_id OR v_app_dojo <> NEW.dojo_id THEN
      RAISE EXCEPTION 'Membership organisation/dojo does not match approved application';
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_validate_membership_application
  BEFORE INSERT OR UPDATE ON public.memberships
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_validate_membership_application();

-- 4D. Automatic immutable membership_history trail
CREATE OR REPLACE FUNCTION koms_security.trg_membership_history_audit()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF TG_OP = 'INSERT' THEN
    INSERT INTO public.membership_history (
      organisation_id, dojo_id, membership_id, previous_status, new_status, changed_by_user_id
    ) VALUES (
      NEW.organisation_id, NEW.dojo_id, NEW.id, NULL, NEW.status, koms_security.current_user_id()
    );
  ELSIF TG_OP = 'UPDATE' AND OLD.status IS DISTINCT FROM NEW.status THEN
    INSERT INTO public.membership_history (
      organisation_id, dojo_id, membership_id, previous_status, new_status, changed_by_user_id
    ) VALUES (
      NEW.organisation_id, NEW.dojo_id, NEW.id, OLD.status, NEW.status, koms_security.current_user_id()
    );
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_membership_history_audit
  AFTER INSERT OR UPDATE OF status ON public.memberships
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_membership_history_audit();

-- 4E. Automatic immutable attendance_record_history trail
CREATE OR REPLACE FUNCTION koms_security.trg_attendance_record_history()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF TG_OP = 'INSERT' THEN
    INSERT INTO public.attendance_record_history (
      organisation_id, dojo_id, attendance_record_id, previous_status, new_status, changed_by_user_id, notes
    ) VALUES (
      NEW.organisation_id, NEW.dojo_id, NEW.id, NULL, NEW.status, NEW.marked_by_user_id, NEW.notes
    );
  ELSIF TG_OP = 'UPDATE' AND (OLD.status IS DISTINCT FROM NEW.status OR OLD.notes IS DISTINCT FROM NEW.notes) THEN
    INSERT INTO public.attendance_record_history (
      organisation_id, dojo_id, attendance_record_id, previous_status, new_status, changed_by_user_id, notes
    ) VALUES (
      NEW.organisation_id, NEW.dojo_id, NEW.id, OLD.status, NEW.status, COALESCE(NEW.updated_by_user_id, koms_security.current_user_id()), NEW.notes
    );
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_attendance_record_history
  AFTER INSERT OR UPDATE ON public.attendance_records
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_attendance_record_history();

-- 4F. Automatic immutable fee_record_history trail
CREATE OR REPLACE FUNCTION koms_security.trg_fee_record_history()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF TG_OP = 'INSERT' THEN
    INSERT INTO public.fee_record_history (
      organisation_id,
      dojo_id,
      fee_assessment_id,
      previous_status,
      new_status,
      previous_amount_received_inr,
      new_amount_received_inr,
      delta_received_inr,
      recorded_by_user_id,
      reason
    ) VALUES (
      NEW.organisation_id,
      NEW.dojo_id,
      NEW.id,
      NULL,
      NEW.status,
      0,
      NEW.amount_received_inr,
      NEW.amount_received_inr,
      NEW.recorded_by_user_id,
      NEW.notes
    );
  ELSIF TG_OP = 'UPDATE' AND (
    OLD.status IS DISTINCT FROM NEW.status
    OR OLD.amount_received_inr IS DISTINCT FROM NEW.amount_received_inr
  ) THEN
    INSERT INTO public.fee_record_history (
      organisation_id,
      dojo_id,
      fee_assessment_id,
      previous_status,
      new_status,
      previous_amount_received_inr,
      new_amount_received_inr,
      delta_received_inr,
      recorded_by_user_id,
      reason
    ) VALUES (
      NEW.organisation_id,
      NEW.dojo_id,
      NEW.id,
      OLD.status,
      NEW.status,
      OLD.amount_received_inr,
      NEW.amount_received_inr,
      NEW.amount_received_inr - OLD.amount_received_inr,
      NEW.recorded_by_user_id,
      NEW.notes
    );
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_fee_record_history
  AFTER INSERT OR UPDATE ON public.fee_assessments
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_fee_record_history();

-- 4G. 5-Judge Tournament Scoring Calculation (drop 1 lowest + 1 highest, sum middle 3)
CREATE OR REPLACE FUNCTION koms_security.recalculate_tournament_participant_result(p_participant_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_org_id uuid;
  v_category_id uuid;
  v_count int;
  v_scores numeric(4,2)[];
  v_snapshot jsonb;
  v_lowest numeric(4,2);
  v_highest numeric(4,2);
  v_counted jsonb;
  v_final numeric(6,2);
BEGIN
  SELECT tp.organisation_id, tp.category_id
  INTO v_org_id, v_category_id
  FROM public.tournament_participants tp
  WHERE tp.id = p_participant_id;

  IF v_org_id IS NULL THEN
    RETURN;
  END IF;

  SELECT
    COUNT(*)::int,
    ARRAY_AGG(js.raw_score ORDER BY js.raw_score ASC, js.judge_assignment_id ASC),
    JSONB_AGG(
      JSONB_BUILD_OBJECT(
        'judgeAssignmentId', js.judge_assignment_id,
        'rawScore', js.raw_score
      )
      ORDER BY js.judge_assignment_id ASC
    )
  INTO v_count, v_scores, v_snapshot
  FROM public.judge_scores js
  WHERE js.participant_id = p_participant_id;

  IF v_count <> 5 THEN
    DELETE FROM public.tournament_results
    WHERE participant_id = p_participant_id;
    RETURN;
  END IF;

  v_lowest := v_scores[1];
  v_highest := v_scores[5];
  v_counted := JSONB_BUILD_ARRAY(v_scores[2], v_scores[3], v_scores[4]);
  v_final := (v_scores[2] + v_scores[3] + v_scores[4])::numeric(6,2);

  INSERT INTO public.tournament_results (
    organisation_id,
    category_id,
    participant_id,
    judge_count,
    raw_scores_snapshot,
    dropped_lowest_score,
    dropped_highest_score,
    counted_scores,
    final_score,
    calculated_at,
    updated_at
  ) VALUES (
    v_org_id,
    v_category_id,
    p_participant_id,
    5,
    v_snapshot,
    v_lowest,
    v_highest,
    v_counted,
    v_final,
    now(),
    now()
  )
  ON CONFLICT (participant_id) DO UPDATE SET
    judge_count = EXCLUDED.judge_count,
    raw_scores_snapshot = EXCLUDED.raw_scores_snapshot,
    dropped_lowest_score = EXCLUDED.dropped_lowest_score,
    dropped_highest_score = EXCLUDED.dropped_highest_score,
    counted_scores = EXCLUDED.counted_scores,
    final_score = EXCLUDED.final_score,
    calculated_at = EXCLUDED.calculated_at,
    updated_at = now();
END;
$$;

CREATE OR REPLACE FUNCTION koms_security.trg_judge_score_recalculate()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    PERFORM koms_security.recalculate_tournament_participant_result(OLD.participant_id);
  ELSE
    PERFORM koms_security.recalculate_tournament_participant_result(NEW.participant_id);
  END IF;
  RETURN NULL;
END;
$$;

CREATE TRIGGER trg_judge_score_recalculate
  AFTER INSERT OR UPDATE OR DELETE ON public.judge_scores
  FOR EACH ROW
  EXECUTE FUNCTION koms_security.trg_judge_score_recalculate();

REVOKE ALL ON FUNCTION koms_security.trg_validate_user_role_assignment() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_validate_senior_permission_grant() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_validate_membership_application() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_membership_history_audit() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_attendance_record_history() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_fee_record_history() FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.recalculate_tournament_participant_result(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION koms_security.trg_judge_score_recalculate() FROM PUBLIC;

-- ============================================================================
-- 5. TABLE PRIVILEGES FOR RUNTIME ROLE (NO OWNERSHIP, NO BYPASSRLS)
-- ============================================================================

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO koms_runtime;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO koms_runtime;

-- ============================================================================
-- 6. ENABLE ROW LEVEL SECURITY ON ALL TABLES
-- ============================================================================

ALTER TABLE public.organisations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.dojos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.dojo_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.roles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.role_permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_role_assignments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.senior_permission_grants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_applications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.membership_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.karate_styles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.belt_ranks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.grading_policies ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.grading_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.attendance_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.attendance_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.attendance_record_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fee_types ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fee_assessments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fee_record_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.events ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.event_registrations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tournaments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tournament_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tournament_participants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.judge_assignments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.judge_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tournament_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.achievements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_achievements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.certificates ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.announcements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.announcement_targets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_deliveries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_outbox ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.device_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.media_objects ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_settings ENABLE ROW LEVEL SECURITY;

-- ============================================================================
-- 7. ROW-LEVEL SECURITY POLICIES
-- ============================================================================

-- ORGANISATIONS
CREATE POLICY organisations_select_policy ON public.organisations
  FOR SELECT TO koms_runtime
  USING (is_active = true OR (select koms_security.is_org_grand_master(id)));

CREATE POLICY organisations_update_policy ON public.organisations
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_org_grand_master(id)))
  WITH CHECK ((select koms_security.is_org_grand_master(id)));

-- DOJOS
CREATE POLICY dojos_select_policy ON public.dojos
  FOR SELECT TO koms_runtime
  USING (
    is_active = true
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, id))
  );

CREATE POLICY dojos_insert_policy ON public.dojos
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY dojos_update_policy ON public.dojos
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, id))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, id))
  );

-- DOJO SETTINGS
CREATE POLICY dojo_settings_select_policy ON public.dojo_settings
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'DOJO_SETTINGS_VIEW'))
  );

CREATE POLICY dojo_settings_insert_policy ON public.dojo_settings
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

CREATE POLICY dojo_settings_update_policy ON public.dojo_settings
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

-- PROFILES (Self-owned; Masters/Grand Masters may see profiles linked to their scoped assignments;
-- Grand Master cannot browse unrestricted individual student profiles)
CREATE POLICY profiles_select_policy ON public.profiles
  FOR SELECT TO koms_runtime
  USING (
    id = (select koms_security.current_user_id())
    OR EXISTS (
      SELECT 1
      FROM public.user_role_assignments ura
      JOIN public.roles r ON r.id = ura.role_id
      WHERE ura.user_id = profiles.id
        AND ura.is_active = true
        AND (
          (
            (select koms_security.is_org_grand_master(ura.organisation_id))
            AND r.code IN ('GRAND_MASTER'::public."RoleCode", 'MASTER'::public."RoleCode", 'SENIOR'::public."RoleCode")
          )
          OR (
            ura.dojo_id IS NOT NULL
            AND (select koms_security.is_dojo_master(ura.organisation_id, ura.dojo_id))
          )
          OR (
            ura.dojo_id IS NOT NULL
            AND (select koms_security.has_senior_permission(ura.organisation_id, ura.dojo_id, 'STUDENT_VIEW'))
          )
        )
    )
  );

CREATE POLICY profiles_insert_policy ON public.profiles
  FOR INSERT TO koms_runtime
  WITH CHECK (id = (select koms_security.current_user_id()));

CREATE POLICY profiles_update_policy ON public.profiles
  FOR UPDATE TO koms_runtime
  USING (id = (select koms_security.current_user_id()))
  WITH CHECK (id = (select koms_security.current_user_id()));

-- ROLES, PERMISSIONS, ROLE_PERMISSIONS (Read-only reference catalog for authenticated users)
CREATE POLICY roles_select_policy ON public.roles
  FOR SELECT TO koms_runtime
  USING ((select koms_security.current_user_id()) IS NOT NULL);

CREATE POLICY permissions_select_policy ON public.permissions
  FOR SELECT TO koms_runtime
  USING ((select koms_security.current_user_id()) IS NOT NULL);

CREATE POLICY role_permissions_select_policy ON public.role_permissions
  FOR SELECT TO koms_runtime
  USING ((select koms_security.current_user_id()) IS NOT NULL);

-- USER_ROLE_ASSIGNMENTS
CREATE POLICY user_role_assignments_select_policy ON public.user_role_assignments
  FOR SELECT TO koms_runtime
  USING (
    user_id = (select koms_security.current_user_id())
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

CREATE POLICY user_role_assignments_insert_policy ON public.user_role_assignments
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (
      dojo_id IS NOT NULL
      AND (select koms_security.is_dojo_master(organisation_id, dojo_id))
      AND EXISTS (
        SELECT 1 FROM public.roles r
        WHERE r.id = role_id
          AND r.code IN ('SENIOR'::public."RoleCode", 'STUDENT'::public."RoleCode")
      )
    )
  );

CREATE POLICY user_role_assignments_update_policy ON public.user_role_assignments
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

-- SENIOR_PERMISSION_GRANTS (Strictly assigned by Dojo Master)
CREATE POLICY senior_permission_grants_select_policy ON public.senior_permission_grants
  FOR SELECT TO koms_runtime
  USING (
    senior_user_id = (select koms_security.current_user_id())
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

CREATE POLICY senior_permission_grants_insert_policy ON public.senior_permission_grants
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY senior_permission_grants_update_policy ON public.senior_permission_grants
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_dojo_master(organisation_id, dojo_id)))
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY senior_permission_grants_delete_policy ON public.senior_permission_grants
  FOR DELETE TO koms_runtime
  USING ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

-- STUDENT_APPLICATIONS (Public may submit PENDING applications; Master reviews/approves; Grand Master has no unrestricted individual access)
CREATE POLICY student_applications_select_policy ON public.student_applications
  FOR SELECT TO koms_runtime
  USING (
    (applicant_user_id IS NOT NULL AND applicant_user_id = (select koms_security.current_user_id()))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'APPLICATION_VIEW'))
  );

CREATE POLICY student_applications_insert_policy ON public.student_applications
  FOR INSERT TO koms_runtime
  WITH CHECK (
    status = 'PENDING'::public."ApplicationStatus"
    AND reviewed_by_master_id IS NULL
    AND reviewed_at IS NULL
    AND EXISTS (
      SELECT 1 FROM public.dojos d
      WHERE d.id = dojo_id
        AND d.organisation_id = organisation_id
        AND d.is_active = true
    )
    AND (
      applicant_user_id IS NULL
      OR applicant_user_id = (select koms_security.current_user_id())
    )
  );

CREATE POLICY student_applications_update_policy ON public.student_applications
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (
      applicant_user_id = (select koms_security.current_user_id())
      AND status = 'NEEDS_CORRECTION'::public."ApplicationStatus"
    )
  )
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (
      applicant_user_id = (select koms_security.current_user_id())
      AND status = 'PENDING'::public."ApplicationStatus"
    )
  );

-- MEMBERSHIPS (No unrestricted Grand Master access!)
CREATE POLICY memberships_select_policy ON public.memberships
  FOR SELECT TO koms_runtime
  USING (
    user_id = (select koms_security.current_user_id())
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'STUDENT_VIEW'))
  );

CREATE POLICY memberships_insert_policy ON public.memberships
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY memberships_update_policy ON public.memberships
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_dojo_master(organisation_id, dojo_id)))
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

-- MEMBERSHIP_HISTORY
CREATE POLICY membership_history_select_policy ON public.membership_history
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

-- KARATE_STYLES, BELT_RANKS, GRADING_POLICIES
CREATE POLICY karate_styles_select_policy ON public.karate_styles
  FOR SELECT TO koms_runtime
  USING (
    is_active = true
    OR (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY karate_styles_insert_policy ON public.karate_styles
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY karate_styles_update_policy ON public.karate_styles
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_org_grand_master(organisation_id)))
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY belt_ranks_select_policy ON public.belt_ranks
  FOR SELECT TO koms_runtime
  USING ((select koms_security.current_user_id()) IS NOT NULL);

CREATE POLICY belt_ranks_insert_policy ON public.belt_ranks
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY belt_ranks_update_policy ON public.belt_ranks
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_org_grand_master(organisation_id)))
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY grading_policies_select_policy ON public.grading_policies
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_active_dojo_member(organisation_id, dojo_id)))
  );

CREATE POLICY grading_policies_insert_policy ON public.grading_policies
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

CREATE POLICY grading_policies_update_policy ON public.grading_policies
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

-- GRADING_RECORDS
CREATE POLICY grading_records_select_policy ON public.grading_records
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'GRADING_VIEW'))
  );

CREATE POLICY grading_records_insert_policy ON public.grading_records
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'GRADING_RECORD'))
  );

-- ATTENDANCE_SESSIONS
CREATE POLICY attendance_sessions_select_policy ON public.attendance_sessions
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_VIEW'))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
    OR (select koms_security.has_active_dojo_member(organisation_id, dojo_id))
  );

CREATE POLICY attendance_sessions_insert_policy ON public.attendance_sessions
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  );

CREATE POLICY attendance_sessions_update_policy ON public.attendance_sessions
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  )
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  );

-- ATTENDANCE_RECORDS (Only Masters & explicitly permitted Seniors may mark/update; Student reads own; no Grand Master individual access)
CREATE POLICY attendance_records_select_policy ON public.attendance_records
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_VIEW'))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  );

CREATE POLICY attendance_records_insert_policy ON public.attendance_records
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  );

CREATE POLICY attendance_records_update_policy ON public.attendance_records
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  )
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_MARK'))
  );

CREATE POLICY attendance_record_history_select_policy ON public.attendance_record_history
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ATTENDANCE_VIEW'))
  );

-- FEE_TYPES, FEE_ASSESSMENTS, FEE_RECORD_HISTORY
CREATE POLICY fee_types_select_policy ON public.fee_types
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_VIEW'))
    OR (select koms_security.has_active_dojo_member(organisation_id, dojo_id))
  );

CREATE POLICY fee_types_insert_policy ON public.fee_types
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY fee_types_update_policy ON public.fee_types
  FOR UPDATE TO koms_runtime
  USING ((select koms_security.is_dojo_master(organisation_id, dojo_id)))
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY fee_assessments_select_policy ON public.fee_assessments
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_VIEW'))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
  );

CREATE POLICY fee_assessments_insert_policy ON public.fee_assessments
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
  );

CREATE POLICY fee_assessments_update_policy ON public.fee_assessments
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
  )
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_RECORD'))
  );

CREATE POLICY fee_record_history_select_policy ON public.fee_record_history
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'FEE_VIEW'))
  );

-- EVENTS & EVENT_REGISTRATIONS
CREATE POLICY events_select_policy ON public.events
  FOR SELECT TO koms_runtime
  USING (
    is_public = true
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE')))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_active_dojo_member(organisation_id, dojo_id)))
  );

CREATE POLICY events_insert_policy ON public.events
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE')))
  );

CREATE POLICY events_update_policy ON public.events
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE')))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE')))
  );

CREATE POLICY event_registrations_select_policy ON public.event_registrations
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE'))
  );

CREATE POLICY event_registrations_insert_policy ON public.event_registrations
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE'))
  );

CREATE POLICY event_registrations_update_policy ON public.event_registrations
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE'))
  )
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.has_senior_permission(organisation_id, dojo_id, 'EVENT_MANAGE'))
  );

-- TOURNAMENTS, CATEGORIES, PARTICIPANTS, JUDGES, SCORES, RESULTS
CREATE POLICY tournaments_select_policy ON public.tournaments
  FOR SELECT TO koms_runtime
  USING (
    is_public = true
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR (host_dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, host_dojo_id)))
    OR EXISTS (
      SELECT 1 FROM public.user_role_assignments ura
      WHERE ura.user_id = (select koms_security.current_user_id())
        AND ura.organisation_id = tournaments.organisation_id
        AND ura.is_active = true
    )
  );

CREATE POLICY tournaments_insert_policy ON public.tournaments
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (host_dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, host_dojo_id)))
  );

CREATE POLICY tournaments_update_policy ON public.tournaments
  FOR UPDATE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (host_dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, host_dojo_id)))
  )
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (host_dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, host_dojo_id)))
  );

CREATE POLICY tournament_categories_select_policy ON public.tournament_categories
  FOR SELECT TO koms_runtime
  USING (
    EXISTS (
      SELECT 1 FROM public.tournaments t
      WHERE t.id = tournament_categories.tournament_id
    )
  );

CREATE POLICY tournament_categories_insert_policy ON public.tournament_categories
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.tournaments t
      WHERE t.id = tournament_id
        AND t.host_dojo_id IS NOT NULL
        AND (select koms_security.is_dojo_master(t.organisation_id, t.host_dojo_id))
    )
  );

CREATE POLICY tournament_participants_select_policy ON public.tournament_participants
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.is_assigned_judge(category_id))
    OR (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY tournament_participants_insert_policy ON public.tournament_participants
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_dojo_master(organisation_id, dojo_id))
    OR (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY judge_assignments_select_policy ON public.judge_assignments
  FOR SELECT TO koms_runtime
  USING (
    judge_user_id = (select koms_security.current_user_id())
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.tournaments t
      WHERE t.id = judge_assignments.tournament_id
        AND t.host_dojo_id IS NOT NULL
        AND (select koms_security.is_dojo_master(t.organisation_id, t.host_dojo_id))
    )
  );

CREATE POLICY judge_assignments_insert_policy ON public.judge_assignments
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.tournaments t
      WHERE t.id = tournament_id
        AND t.host_dojo_id IS NOT NULL
        AND (select koms_security.is_dojo_master(t.organisation_id, t.host_dojo_id))
    )
  );

CREATE POLICY judge_assignments_delete_policy ON public.judge_assignments
  FOR DELETE TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.tournaments t
      WHERE t.id = judge_assignments.tournament_id
        AND t.host_dojo_id IS NOT NULL
        AND (select koms_security.is_dojo_master(t.organisation_id, t.host_dojo_id))
    )
  );

CREATE POLICY judge_scores_select_policy ON public.judge_scores
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_assigned_judge(category_id))
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.tournament_participants tp
      WHERE tp.id = judge_scores.participant_id
        AND (select koms_security.is_dojo_master(tp.organisation_id, tp.dojo_id))
    )
  );

CREATE POLICY judge_scores_insert_policy ON public.judge_scores
  FOR INSERT TO koms_runtime
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM public.judge_assignments ja
      WHERE ja.id = judge_assignment_id
        AND ja.category_id = category_id
        AND ja.judge_user_id = (select koms_security.current_user_id())
    )
    OR (select koms_security.has_senior_permission(organisation_id, (select koms_security.current_dojo_id()), 'TOURNAMENT_SCORE'))
  );

CREATE POLICY judge_scores_update_policy ON public.judge_scores
  FOR UPDATE TO koms_runtime
  USING (
    EXISTS (
      SELECT 1 FROM public.judge_assignments ja
      WHERE ja.id = judge_scores.judge_assignment_id
        AND ja.judge_user_id = (select koms_security.current_user_id())
    )
  )
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM public.judge_assignments ja
      WHERE ja.id = judge_scores.judge_assignment_id
        AND ja.judge_user_id = (select koms_security.current_user_id())
    )
  );

CREATE POLICY tournament_results_select_policy ON public.tournament_results
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (select koms_security.is_assigned_judge(category_id))
    OR EXISTS (
      SELECT 1 FROM public.tournament_participants tp
      WHERE tp.id = tournament_results.participant_id
        AND (
          (select koms_security.is_active_member_self(tp.membership_id))
          OR (select koms_security.is_dojo_master(tp.organisation_id, tp.dojo_id))
        )
    )
  );

-- ACHIEVEMENTS, STUDENT_ACHIEVEMENTS, CERTIFICATES
CREATE POLICY achievements_select_policy ON public.achievements
  FOR SELECT TO koms_runtime
  USING ((select koms_security.current_user_id()) IS NOT NULL);

CREATE POLICY achievements_insert_policy ON public.achievements
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_org_grand_master(organisation_id)));

CREATE POLICY student_achievements_select_policy ON public.student_achievements
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

CREATE POLICY student_achievements_insert_policy ON public.student_achievements
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

CREATE POLICY certificates_select_policy ON public.certificates
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_active_member_self(membership_id))
    OR (select koms_security.is_dojo_master(organisation_id, dojo_id))
  );

CREATE POLICY certificates_insert_policy ON public.certificates
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.is_dojo_master(organisation_id, dojo_id)));

-- ANNOUNCEMENTS, TARGETS, NOTIFICATIONS, DELIVERIES, OUTBOX, DEVICE_TOKENS
CREATE POLICY announcements_select_policy ON public.announcements
  FOR SELECT TO koms_runtime
  USING (
    is_public = true
    OR (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_active_dojo_member(organisation_id, dojo_id)))
  );

CREATE POLICY announcements_insert_policy ON public.announcements
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
    OR (dojo_id IS NOT NULL AND (select koms_security.has_senior_permission(organisation_id, dojo_id, 'ANNOUNCEMENT_PUBLISH')))
  );

CREATE POLICY announcement_targets_select_policy ON public.announcement_targets
  FOR SELECT TO koms_runtime
  USING (
    EXISTS (
      SELECT 1 FROM public.announcements a
      WHERE a.id = announcement_targets.announcement_id
    )
  );

CREATE POLICY announcement_targets_insert_policy ON public.announcement_targets
  FOR INSERT TO koms_runtime
  WITH CHECK (
    (select koms_security.is_org_grand_master(organisation_id))
    OR (target_dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, target_dojo_id)))
  );

CREATE POLICY notifications_select_policy ON public.notifications
  FOR SELECT TO koms_runtime
  USING (recipient_user_id = (select koms_security.current_user_id()));

CREATE POLICY notifications_update_policy ON public.notifications
  FOR UPDATE TO koms_runtime
  USING (recipient_user_id = (select koms_security.current_user_id()))
  WITH CHECK (recipient_user_id = (select koms_security.current_user_id()));

CREATE POLICY notification_deliveries_select_policy ON public.notification_deliveries
  FOR SELECT TO koms_runtime
  USING (
    EXISTS (
      SELECT 1 FROM public.notifications n
      WHERE n.id = notification_deliveries.notification_id
        AND n.recipient_user_id = (select koms_security.current_user_id())
    )
  );

CREATE POLICY notification_outbox_select_policy ON public.notification_outbox
  FOR SELECT TO koms_runtime
  USING (
    (select koms_security.is_org_grand_master(organisation_id))
    OR EXISTS (
      SELECT 1 FROM public.notifications n
      WHERE n.id = notification_outbox.notification_id
        AND n.dojo_id IS NOT NULL
        AND (select koms_security.is_dojo_master(n.organisation_id, n.dojo_id))
    )
  );

CREATE POLICY device_tokens_select_policy ON public.device_tokens
  FOR SELECT TO koms_runtime
  USING (user_id = (select koms_security.current_user_id()));

CREATE POLICY device_tokens_insert_policy ON public.device_tokens
  FOR INSERT TO koms_runtime
  WITH CHECK (user_id = (select koms_security.current_user_id()));

CREATE POLICY device_tokens_update_policy ON public.device_tokens
  FOR UPDATE TO koms_runtime
  USING (user_id = (select koms_security.current_user_id()))
  WITH CHECK (user_id = (select koms_security.current_user_id()));

CREATE POLICY device_tokens_delete_policy ON public.device_tokens
  FOR DELETE TO koms_runtime
  USING (user_id = (select koms_security.current_user_id()));

-- MEDIA_OBJECTS
CREATE POLICY media_objects_select_policy ON public.media_objects
  FOR SELECT TO koms_runtime
  USING (
    visibility = 'PUBLIC'
    OR owner_user_id = (select koms_security.current_user_id())
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

CREATE POLICY media_objects_insert_policy ON public.media_objects
  FOR INSERT TO koms_runtime
  WITH CHECK (owner_user_id = (select koms_security.current_user_id()));

CREATE POLICY media_objects_delete_policy ON public.media_objects
  FOR DELETE TO koms_runtime
  USING (
    owner_user_id = (select koms_security.current_user_id())
    OR (dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

-- AUDIT_LOGS (Grand Master org oversight + Master dojo oversight)
CREATE POLICY audit_logs_select_policy ON public.audit_logs
  FOR SELECT TO koms_runtime
  USING (
    (organisation_id IS NOT NULL AND (select koms_security.is_org_grand_master(organisation_id)))
    OR (organisation_id IS NOT NULL AND dojo_id IS NOT NULL AND (select koms_security.is_dojo_master(organisation_id, dojo_id)))
  );

CREATE POLICY audit_logs_insert_policy ON public.audit_logs
  FOR INSERT TO koms_runtime
  WITH CHECK ((select koms_security.current_user_id()) IS NOT NULL);

-- APP_SETTINGS
CREATE POLICY app_settings_select_policy ON public.app_settings
  FOR SELECT TO koms_runtime
  USING (
    organisation_id IS NULL
    OR (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY app_settings_insert_policy ON public.app_settings
  FOR INSERT TO koms_runtime
  WITH CHECK (
    organisation_id IS NOT NULL
    AND (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY app_settings_update_policy ON public.app_settings
  FOR UPDATE TO koms_runtime
  USING (
    organisation_id IS NOT NULL
    AND (select koms_security.is_org_grand_master(organisation_id))
  )
  WITH CHECK (
    organisation_id IS NOT NULL
    AND (select koms_security.is_org_grand_master(organisation_id))
  );

CREATE POLICY app_settings_delete_policy ON public.app_settings
  FOR DELETE TO koms_runtime
  USING (
    organisation_id IS NOT NULL
    AND (select koms_security.is_org_grand_master(organisation_id))
  );
