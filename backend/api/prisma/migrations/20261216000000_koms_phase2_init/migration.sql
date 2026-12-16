-- CreateSchema
CREATE SCHEMA IF NOT EXISTS "public";

-- CreateEnum
CREATE TYPE "RoleCode" AS ENUM ('GRAND_MASTER', 'MASTER', 'SENIOR', 'STUDENT');

-- CreateEnum
CREATE TYPE "ApplicationStatus" AS ENUM ('PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED');

-- CreateEnum
CREATE TYPE "MembershipStatus" AS ENUM ('ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE');

-- CreateEnum
CREATE TYPE "AttendanceStatus" AS ENUM ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED');

-- CreateEnum
CREATE TYPE "FeeStatus" AS ENUM ('PAID', 'PENDING', 'PARTIAL', 'WAIVED');

-- CreateEnum
CREATE TYPE "TournamentCategoryType" AS ENUM ('KATA', 'KUMITE', 'KOBUDO');

-- CreateEnum
CREATE TYPE "KobudoEquipment" AS ENUM ('NUNCHAKU', 'SAI', 'BO', 'TEKKO');

-- CreateEnum
CREATE TYPE "OutboxStatus" AS ENUM ('PENDING', 'PROCESSING', 'SENT', 'FAILED');

-- CreateEnum
CREATE TYPE "DeliveryStatus" AS ENUM ('PENDING', 'SENT', 'DELIVERED', 'FAILED');

-- CreateTable
CREATE TABLE "organisations" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "name" VARCHAR(200) NOT NULL,
    "slug" VARCHAR(120) NOT NULL,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "organisations_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "dojos" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "name" VARCHAR(200) NOT NULL,
    "code" VARCHAR(50) NOT NULL,
    "address" TEXT,
    "city" VARCHAR(100),
    "state" VARCHAR(100),
    "country" VARCHAR(100) NOT NULL DEFAULT 'India',
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "dojos_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "dojo_settings" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "timezone" VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    "currency_code" CHAR(3) NOT NULL DEFAULT 'INR',
    "attendance_grace_minutes" INTEGER NOT NULL DEFAULT 15,
    "allow_public_registration" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "dojo_settings_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "profiles" (
    "id" UUID NOT NULL,
    "full_name" VARCHAR(200) NOT NULL,
    "email" VARCHAR(255) NOT NULL,
    "phone" VARCHAR(30),
    "avatar_media_id" UUID,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "profiles_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "roles" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "code" "RoleCode" NOT NULL,
    "name" VARCHAR(100) NOT NULL,
    "description" TEXT,
    "hierarchy_rank" INTEGER NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "roles_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "permissions" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "code" VARCHAR(100) NOT NULL,
    "name" VARCHAR(150) NOT NULL,
    "description" TEXT,
    "scope_level" VARCHAR(32) NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "permissions_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "role_permissions" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "role_id" UUID NOT NULL,
    "permission_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "role_permissions_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "user_role_assignments" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "user_id" UUID NOT NULL,
    "role_id" UUID NOT NULL,
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "assigned_by_user_id" UUID,
    "assigned_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "revoked_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "user_role_assignments_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "senior_permission_grants" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "senior_user_id" UUID NOT NULL,
    "permission_id" UUID NOT NULL,
    "granted_by_master_id" UUID NOT NULL,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "granted_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "revoked_at" TIMESTAMPTZ(6),
    "expires_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "senior_permission_grants_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "student_applications" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "applicant_user_id" UUID,
    "applicant_name" VARCHAR(200) NOT NULL,
    "applicant_email" VARCHAR(255) NOT NULL,
    "applicant_phone" VARCHAR(30) NOT NULL,
    "date_of_birth" DATE,
    "guardian_name" VARCHAR(200),
    "previous_experience" TEXT,
    "status" "ApplicationStatus" NOT NULL DEFAULT 'PENDING',
    "review_notes" TEXT,
    "reviewed_by_master_id" UUID,
    "reviewed_at" TIMESTAMPTZ(6),
    "submitted_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "student_applications_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "memberships" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "application_id" UUID,
    "membership_number" VARCHAR(64) NOT NULL,
    "status" "MembershipStatus" NOT NULL DEFAULT 'ACTIVE',
    "current_belt_rank_id" UUID,
    "joined_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "ended_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "memberships_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "membership_history" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "previous_status" "MembershipStatus",
    "new_status" "MembershipStatus" NOT NULL,
    "reason" TEXT,
    "changed_by_user_id" UUID,
    "changed_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "membership_history_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "karate_styles" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "name" VARCHAR(120) NOT NULL,
    "code" VARCHAR(40) NOT NULL,
    "description" TEXT,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "karate_styles_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "belt_ranks" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "karate_style_id" UUID NOT NULL,
    "name" VARCHAR(100) NOT NULL,
    "rank_order" INTEGER NOT NULL,
    "color_hex" VARCHAR(16),
    "is_dan" BOOLEAN NOT NULL DEFAULT false,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "belt_ranks_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "grading_policies" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "karate_style_id" UUID NOT NULL,
    "target_belt_rank_id" UUID NOT NULL,
    "min_attendance_sessions" INTEGER NOT NULL DEFAULT 0,
    "min_months_in_rank" INTEGER NOT NULL DEFAULT 0,
    "notes" TEXT,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "grading_policies_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "grading_records" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "from_belt_rank_id" UUID,
    "to_belt_rank_id" UUID NOT NULL,
    "assessed_by_user_id" UUID NOT NULL,
    "grading_date" DATE NOT NULL,
    "passed" BOOLEAN NOT NULL,
    "remarks" TEXT,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "grading_records_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "attendance_sessions" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "session_date" DATE NOT NULL,
    "session_title" VARCHAR(150) NOT NULL,
    "start_time" VARCHAR(16),
    "end_time" VARCHAR(16),
    "created_by_user_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "attendance_sessions_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "attendance_records" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "session_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "status" "AttendanceStatus" NOT NULL,
    "marked_by_user_id" UUID NOT NULL,
    "updated_by_user_id" UUID,
    "notes" TEXT,
    "recorded_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "attendance_records_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "attendance_record_history" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "attendance_record_id" UUID NOT NULL,
    "previous_status" "AttendanceStatus",
    "new_status" "AttendanceStatus" NOT NULL,
    "changed_by_user_id" UUID,
    "notes" TEXT,
    "changed_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "attendance_record_history_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "fee_types" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "name" VARCHAR(120) NOT NULL,
    "code" VARCHAR(50) NOT NULL,
    "default_amount_inr" DECIMAL(12,2) NOT NULL,
    "billing_cycle" VARCHAR(32) NOT NULL,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "fee_types_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "fee_assessments" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "fee_type_id" UUID NOT NULL,
    "billing_period" VARCHAR(40) NOT NULL,
    "billing_period_start" DATE NOT NULL,
    "billing_period_end" DATE NOT NULL,
    "currency_code" CHAR(3) NOT NULL DEFAULT 'INR',
    "amount_due_inr" DECIMAL(12,2) NOT NULL,
    "amount_received_inr" DECIMAL(12,2) NOT NULL DEFAULT 0,
    "outstanding_balance_inr" DECIMAL(12,2) NOT NULL,
    "status" "FeeStatus" NOT NULL DEFAULT 'PENDING',
    "due_date" DATE NOT NULL,
    "recorded_by_user_id" UUID NOT NULL,
    "notes" TEXT,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "fee_assessments_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "fee_record_history" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "fee_assessment_id" UUID NOT NULL,
    "previous_status" "FeeStatus",
    "new_status" "FeeStatus" NOT NULL,
    "previous_amount_received_inr" DECIMAL(12,2),
    "new_amount_received_inr" DECIMAL(12,2) NOT NULL,
    "delta_received_inr" DECIMAL(12,2) NOT NULL,
    "recorded_by_user_id" UUID NOT NULL,
    "reason" TEXT,
    "recorded_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "fee_record_history_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "events" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "title" VARCHAR(200) NOT NULL,
    "description" TEXT,
    "event_type" VARCHAR(64) NOT NULL,
    "location" VARCHAR(255),
    "starts_at" TIMESTAMPTZ(6) NOT NULL,
    "ends_at" TIMESTAMPTZ(6) NOT NULL,
    "is_public" BOOLEAN NOT NULL DEFAULT false,
    "max_participants" INTEGER,
    "created_by_user_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "events_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "event_registrations" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "event_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "status" VARCHAR(32) NOT NULL DEFAULT 'REGISTERED',
    "registered_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "event_registrations_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "tournaments" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "host_dojo_id" UUID,
    "title" VARCHAR(200) NOT NULL,
    "description" TEXT,
    "venue" VARCHAR(255),
    "tournament_date" DATE NOT NULL,
    "is_public" BOOLEAN NOT NULL DEFAULT false,
    "status" VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    "created_by_user_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "tournaments_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "tournament_categories" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "tournament_id" UUID NOT NULL,
    "category_type" "TournamentCategoryType" NOT NULL,
    "kobudo_equipment" "KobudoEquipment",
    "division_name" VARCHAR(150) NOT NULL,
    "age_group" VARCHAR(64),
    "belt_group" VARCHAR(64),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "tournament_categories_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "tournament_participants" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "tournament_id" UUID NOT NULL,
    "category_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "seed_number" INTEGER,
    "status" VARCHAR(32) NOT NULL DEFAULT 'REGISTERED',
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "tournament_participants_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "judge_assignments" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "tournament_id" UUID NOT NULL,
    "category_id" UUID NOT NULL,
    "judge_user_id" UUID NOT NULL,
    "judge_slot" INTEGER NOT NULL,
    "assigned_by_user_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "judge_assignments_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "judge_scores" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "category_id" UUID NOT NULL,
    "participant_id" UUID NOT NULL,
    "judge_assignment_id" UUID NOT NULL,
    "raw_score" DECIMAL(4,2) NOT NULL,
    "submitted_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "judge_scores_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "tournament_results" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "category_id" UUID NOT NULL,
    "participant_id" UUID NOT NULL,
    "judge_count" INTEGER NOT NULL,
    "raw_scores_snapshot" JSONB NOT NULL,
    "dropped_lowest_score" DECIMAL(4,2) NOT NULL,
    "dropped_highest_score" DECIMAL(4,2) NOT NULL,
    "counted_scores" JSONB NOT NULL,
    "final_score" DECIMAL(6,2) NOT NULL,
    "placement_rank" INTEGER,
    "calculated_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "tournament_results_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "achievements" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "title" VARCHAR(180) NOT NULL,
    "description" TEXT,
    "category" VARCHAR(80),
    "badge_media_id" UUID,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "achievements_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "student_achievements" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "achievement_id" UUID NOT NULL,
    "awarded_by_user_id" UUID NOT NULL,
    "awarded_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "notes" TEXT,

    CONSTRAINT "student_achievements_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "certificates" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID NOT NULL,
    "membership_id" UUID NOT NULL,
    "certificate_number" VARCHAR(80) NOT NULL,
    "title" VARCHAR(200) NOT NULL,
    "issued_for" VARCHAR(150),
    "issued_date" DATE NOT NULL,
    "media_object_id" UUID,
    "issued_by_user_id" UUID NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "certificates_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "announcements" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "title" VARCHAR(200) NOT NULL,
    "body" TEXT NOT NULL,
    "is_public" BOOLEAN NOT NULL DEFAULT false,
    "published_by_user_id" UUID NOT NULL,
    "published_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "expires_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "announcements_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "announcement_targets" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "announcement_id" UUID NOT NULL,
    "target_dojo_id" UUID,
    "target_role" "RoleCode",
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "announcement_targets_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "notifications" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "recipient_user_id" UUID NOT NULL,
    "title" VARCHAR(200) NOT NULL,
    "body" TEXT NOT NULL,
    "notification_type" VARCHAR(64) NOT NULL,
    "reference_type" VARCHAR(64),
    "reference_id" UUID,
    "read_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "notifications_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "notification_deliveries" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "notification_id" UUID NOT NULL,
    "device_token_id" UUID,
    "channel" VARCHAR(32) NOT NULL DEFAULT 'FCM',
    "delivery_status" "DeliveryStatus" NOT NULL DEFAULT 'PENDING',
    "provider_message_id" VARCHAR(255),
    "error_message" TEXT,
    "attempted_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "delivered_at" TIMESTAMPTZ(6),

    CONSTRAINT "notification_deliveries_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "notification_outbox" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "notification_id" UUID NOT NULL,
    "payload" JSONB NOT NULL,
    "status" "OutboxStatus" NOT NULL DEFAULT 'PENDING',
    "retry_count" INTEGER NOT NULL DEFAULT 0,
    "next_attempt_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "processed_at" TIMESTAMPTZ(6),

    CONSTRAINT "notification_outbox_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "device_tokens" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "user_id" UUID NOT NULL,
    "platform" VARCHAR(32) NOT NULL,
    "fcm_token" TEXT NOT NULL,
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "last_seen_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "device_tokens_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "media_objects" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID NOT NULL,
    "dojo_id" UUID,
    "owner_user_id" UUID NOT NULL,
    "bucket_name" VARCHAR(120) NOT NULL,
    "object_path" TEXT NOT NULL,
    "mime_type" VARCHAR(120) NOT NULL,
    "byte_size" BIGINT NOT NULL,
    "checksum_sha256" CHAR(64),
    "visibility" VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "media_objects_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "audit_logs" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID,
    "dojo_id" UUID,
    "actor_user_id" UUID,
    "actor_role" VARCHAR(40),
    "action" VARCHAR(120) NOT NULL,
    "entity_type" VARCHAR(80) NOT NULL,
    "entity_id" UUID,
    "metadata" JSONB NOT NULL DEFAULT '{}',
    "created_at" TIMESTAMPTZ(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "audit_logs_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "app_settings" (
    "id" UUID NOT NULL DEFAULT gen_random_uuid(),
    "organisation_id" UUID,
    "key" VARCHAR(120) NOT NULL,
    "value" JSONB NOT NULL,
    "updated_by_user_id" UUID,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,

    CONSTRAINT "app_settings_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "organisations_slug_key" ON "organisations"("slug");

-- CreateIndex
CREATE INDEX "dojos_organisation_id_idx" ON "dojos"("organisation_id");

-- CreateIndex
CREATE UNIQUE INDEX "dojos_organisation_id_id_key" ON "dojos"("organisation_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "dojos_organisation_id_code_key" ON "dojos"("organisation_id", "code");

-- CreateIndex
CREATE UNIQUE INDEX "dojo_settings_dojo_id_key" ON "dojo_settings"("dojo_id");

-- CreateIndex
CREATE UNIQUE INDEX "dojo_settings_organisation_id_dojo_id_key" ON "dojo_settings"("organisation_id", "dojo_id");

-- CreateIndex
CREATE UNIQUE INDEX "profiles_email_key" ON "profiles"("email");

-- CreateIndex
CREATE UNIQUE INDEX "roles_code_key" ON "roles"("code");

-- CreateIndex
CREATE UNIQUE INDEX "permissions_code_key" ON "permissions"("code");

-- CreateIndex
CREATE INDEX "role_permissions_permission_id_idx" ON "role_permissions"("permission_id");

-- CreateIndex
CREATE UNIQUE INDEX "role_permissions_role_id_permission_id_key" ON "role_permissions"("role_id", "permission_id");

-- CreateIndex
CREATE INDEX "user_role_assignments_user_id_idx" ON "user_role_assignments"("user_id");

-- CreateIndex
CREATE INDEX "user_role_assignments_organisation_id_idx" ON "user_role_assignments"("organisation_id");

-- CreateIndex
CREATE INDEX "user_role_assignments_dojo_id_idx" ON "user_role_assignments"("dojo_id");

-- CreateIndex
CREATE INDEX "user_role_assignments_organisation_id_dojo_id_user_id_idx" ON "user_role_assignments"("organisation_id", "dojo_id", "user_id");

-- CreateIndex
CREATE INDEX "senior_permission_grants_organisation_id_idx" ON "senior_permission_grants"("organisation_id");

-- CreateIndex
CREATE INDEX "senior_permission_grants_dojo_id_idx" ON "senior_permission_grants"("dojo_id");

-- CreateIndex
CREATE INDEX "senior_permission_grants_senior_user_id_idx" ON "senior_permission_grants"("senior_user_id");

-- CreateIndex
CREATE UNIQUE INDEX "senior_permission_grants_dojo_id_senior_user_id_permission__key" ON "senior_permission_grants"("dojo_id", "senior_user_id", "permission_id");

-- CreateIndex
CREATE INDEX "student_applications_organisation_id_idx" ON "student_applications"("organisation_id");

-- CreateIndex
CREATE INDEX "student_applications_dojo_id_idx" ON "student_applications"("dojo_id");

-- CreateIndex
CREATE INDEX "student_applications_status_idx" ON "student_applications"("status");

-- CreateIndex
CREATE INDEX "student_applications_applicant_user_id_idx" ON "student_applications"("applicant_user_id");

-- CreateIndex
CREATE UNIQUE INDEX "memberships_application_id_key" ON "memberships"("application_id");

-- CreateIndex
CREATE UNIQUE INDEX "memberships_membership_number_key" ON "memberships"("membership_number");

-- CreateIndex
CREATE INDEX "memberships_organisation_id_idx" ON "memberships"("organisation_id");

-- CreateIndex
CREATE INDEX "memberships_dojo_id_idx" ON "memberships"("dojo_id");

-- CreateIndex
CREATE INDEX "memberships_user_id_idx" ON "memberships"("user_id");

-- CreateIndex
CREATE INDEX "memberships_status_idx" ON "memberships"("status");

-- CreateIndex
CREATE UNIQUE INDEX "memberships_organisation_id_dojo_id_id_key" ON "memberships"("organisation_id", "dojo_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "memberships_dojo_id_user_id_key" ON "memberships"("dojo_id", "user_id");

-- CreateIndex
CREATE INDEX "membership_history_organisation_id_idx" ON "membership_history"("organisation_id");

-- CreateIndex
CREATE INDEX "membership_history_dojo_id_idx" ON "membership_history"("dojo_id");

-- CreateIndex
CREATE INDEX "membership_history_membership_id_idx" ON "membership_history"("membership_id");

-- CreateIndex
CREATE INDEX "karate_styles_organisation_id_idx" ON "karate_styles"("organisation_id");

-- CreateIndex
CREATE UNIQUE INDEX "karate_styles_organisation_id_code_key" ON "karate_styles"("organisation_id", "code");

-- CreateIndex
CREATE INDEX "belt_ranks_organisation_id_idx" ON "belt_ranks"("organisation_id");

-- CreateIndex
CREATE INDEX "belt_ranks_karate_style_id_idx" ON "belt_ranks"("karate_style_id");

-- CreateIndex
CREATE UNIQUE INDEX "belt_ranks_karate_style_id_rank_order_key" ON "belt_ranks"("karate_style_id", "rank_order");

-- CreateIndex
CREATE INDEX "grading_policies_organisation_id_idx" ON "grading_policies"("organisation_id");

-- CreateIndex
CREATE INDEX "grading_policies_dojo_id_idx" ON "grading_policies"("dojo_id");

-- CreateIndex
CREATE INDEX "grading_records_organisation_id_idx" ON "grading_records"("organisation_id");

-- CreateIndex
CREATE INDEX "grading_records_dojo_id_idx" ON "grading_records"("dojo_id");

-- CreateIndex
CREATE INDEX "grading_records_membership_id_idx" ON "grading_records"("membership_id");

-- CreateIndex
CREATE INDEX "attendance_sessions_organisation_id_idx" ON "attendance_sessions"("organisation_id");

-- CreateIndex
CREATE INDEX "attendance_sessions_dojo_id_idx" ON "attendance_sessions"("dojo_id");

-- CreateIndex
CREATE INDEX "attendance_sessions_session_date_idx" ON "attendance_sessions"("session_date");

-- CreateIndex
CREATE UNIQUE INDEX "attendance_sessions_organisation_id_dojo_id_id_key" ON "attendance_sessions"("organisation_id", "dojo_id", "id");

-- CreateIndex
CREATE INDEX "attendance_records_organisation_id_idx" ON "attendance_records"("organisation_id");

-- CreateIndex
CREATE INDEX "attendance_records_dojo_id_idx" ON "attendance_records"("dojo_id");

-- CreateIndex
CREATE INDEX "attendance_records_membership_id_idx" ON "attendance_records"("membership_id");

-- CreateIndex
CREATE UNIQUE INDEX "attendance_records_session_id_membership_id_key" ON "attendance_records"("session_id", "membership_id");

-- CreateIndex
CREATE INDEX "attendance_record_history_attendance_record_id_idx" ON "attendance_record_history"("attendance_record_id");

-- CreateIndex
CREATE INDEX "attendance_record_history_organisation_id_dojo_id_idx" ON "attendance_record_history"("organisation_id", "dojo_id");

-- CreateIndex
CREATE INDEX "fee_types_organisation_id_idx" ON "fee_types"("organisation_id");

-- CreateIndex
CREATE INDEX "fee_types_dojo_id_idx" ON "fee_types"("dojo_id");

-- CreateIndex
CREATE UNIQUE INDEX "fee_types_organisation_id_dojo_id_id_key" ON "fee_types"("organisation_id", "dojo_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "fee_types_dojo_id_code_key" ON "fee_types"("dojo_id", "code");

-- CreateIndex
CREATE INDEX "fee_assessments_organisation_id_idx" ON "fee_assessments"("organisation_id");

-- CreateIndex
CREATE INDEX "fee_assessments_dojo_id_idx" ON "fee_assessments"("dojo_id");

-- CreateIndex
CREATE INDEX "fee_assessments_membership_id_idx" ON "fee_assessments"("membership_id");

-- CreateIndex
CREATE INDEX "fee_assessments_status_idx" ON "fee_assessments"("status");

-- CreateIndex
CREATE UNIQUE INDEX "fee_assessments_organisation_id_dojo_id_id_key" ON "fee_assessments"("organisation_id", "dojo_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "fee_assessments_membership_id_fee_type_id_billing_period_key" ON "fee_assessments"("membership_id", "fee_type_id", "billing_period");

-- CreateIndex
CREATE INDEX "fee_record_history_organisation_id_idx" ON "fee_record_history"("organisation_id");

-- CreateIndex
CREATE INDEX "fee_record_history_dojo_id_idx" ON "fee_record_history"("dojo_id");

-- CreateIndex
CREATE INDEX "fee_record_history_fee_assessment_id_idx" ON "fee_record_history"("fee_assessment_id");

-- CreateIndex
CREATE INDEX "events_organisation_id_idx" ON "events"("organisation_id");

-- CreateIndex
CREATE INDEX "events_dojo_id_idx" ON "events"("dojo_id");

-- CreateIndex
CREATE UNIQUE INDEX "events_organisation_id_id_key" ON "events"("organisation_id", "id");

-- CreateIndex
CREATE INDEX "event_registrations_organisation_id_idx" ON "event_registrations"("organisation_id");

-- CreateIndex
CREATE INDEX "event_registrations_dojo_id_idx" ON "event_registrations"("dojo_id");

-- CreateIndex
CREATE INDEX "event_registrations_membership_id_idx" ON "event_registrations"("membership_id");

-- CreateIndex
CREATE UNIQUE INDEX "event_registrations_event_id_membership_id_key" ON "event_registrations"("event_id", "membership_id");

-- CreateIndex
CREATE INDEX "tournaments_organisation_id_idx" ON "tournaments"("organisation_id");

-- CreateIndex
CREATE INDEX "tournaments_host_dojo_id_idx" ON "tournaments"("host_dojo_id");

-- CreateIndex
CREATE INDEX "tournaments_tournament_date_idx" ON "tournaments"("tournament_date");

-- CreateIndex
CREATE UNIQUE INDEX "tournaments_organisation_id_id_key" ON "tournaments"("organisation_id", "id");

-- CreateIndex
CREATE INDEX "tournament_categories_organisation_id_idx" ON "tournament_categories"("organisation_id");

-- CreateIndex
CREATE INDEX "tournament_categories_tournament_id_idx" ON "tournament_categories"("tournament_id");

-- CreateIndex
CREATE UNIQUE INDEX "tournament_categories_organisation_id_tournament_id_id_key" ON "tournament_categories"("organisation_id", "tournament_id", "id");

-- CreateIndex
CREATE INDEX "tournament_participants_organisation_id_idx" ON "tournament_participants"("organisation_id");

-- CreateIndex
CREATE INDEX "tournament_participants_dojo_id_idx" ON "tournament_participants"("dojo_id");

-- CreateIndex
CREATE INDEX "tournament_participants_membership_id_idx" ON "tournament_participants"("membership_id");

-- CreateIndex
CREATE INDEX "tournament_participants_category_id_idx" ON "tournament_participants"("category_id");

-- CreateIndex
CREATE UNIQUE INDEX "tournament_participants_organisation_id_category_id_id_key" ON "tournament_participants"("organisation_id", "category_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "tournament_participants_category_id_membership_id_key" ON "tournament_participants"("category_id", "membership_id");

-- CreateIndex
CREATE INDEX "judge_assignments_organisation_id_idx" ON "judge_assignments"("organisation_id");

-- CreateIndex
CREATE INDEX "judge_assignments_category_id_idx" ON "judge_assignments"("category_id");

-- CreateIndex
CREATE INDEX "judge_assignments_judge_user_id_idx" ON "judge_assignments"("judge_user_id");

-- CreateIndex
CREATE UNIQUE INDEX "judge_assignments_organisation_id_category_id_id_key" ON "judge_assignments"("organisation_id", "category_id", "id");

-- CreateIndex
CREATE UNIQUE INDEX "judge_assignments_category_id_judge_user_id_key" ON "judge_assignments"("category_id", "judge_user_id");

-- CreateIndex
CREATE UNIQUE INDEX "judge_assignments_category_id_judge_slot_key" ON "judge_assignments"("category_id", "judge_slot");

-- CreateIndex
CREATE INDEX "judge_scores_organisation_id_idx" ON "judge_scores"("organisation_id");

-- CreateIndex
CREATE INDEX "judge_scores_participant_id_idx" ON "judge_scores"("participant_id");

-- CreateIndex
CREATE INDEX "judge_scores_judge_assignment_id_idx" ON "judge_scores"("judge_assignment_id");

-- CreateIndex
CREATE UNIQUE INDEX "judge_scores_participant_id_judge_assignment_id_key" ON "judge_scores"("participant_id", "judge_assignment_id");

-- CreateIndex
CREATE UNIQUE INDEX "tournament_results_participant_id_key" ON "tournament_results"("participant_id");

-- CreateIndex
CREATE INDEX "tournament_results_organisation_id_idx" ON "tournament_results"("organisation_id");

-- CreateIndex
CREATE INDEX "tournament_results_category_id_idx" ON "tournament_results"("category_id");

-- CreateIndex
CREATE UNIQUE INDEX "tournament_results_organisation_id_category_id_participant__key" ON "tournament_results"("organisation_id", "category_id", "participant_id");

-- CreateIndex
CREATE INDEX "achievements_organisation_id_idx" ON "achievements"("organisation_id");

-- CreateIndex
CREATE INDEX "student_achievements_organisation_id_idx" ON "student_achievements"("organisation_id");

-- CreateIndex
CREATE INDEX "student_achievements_dojo_id_idx" ON "student_achievements"("dojo_id");

-- CreateIndex
CREATE INDEX "student_achievements_membership_id_idx" ON "student_achievements"("membership_id");

-- CreateIndex
CREATE UNIQUE INDEX "certificates_certificate_number_key" ON "certificates"("certificate_number");

-- CreateIndex
CREATE INDEX "certificates_organisation_id_idx" ON "certificates"("organisation_id");

-- CreateIndex
CREATE INDEX "certificates_dojo_id_idx" ON "certificates"("dojo_id");

-- CreateIndex
CREATE INDEX "certificates_membership_id_idx" ON "certificates"("membership_id");

-- CreateIndex
CREATE INDEX "announcements_organisation_id_idx" ON "announcements"("organisation_id");

-- CreateIndex
CREATE INDEX "announcements_dojo_id_idx" ON "announcements"("dojo_id");

-- CreateIndex
CREATE UNIQUE INDEX "announcements_organisation_id_id_key" ON "announcements"("organisation_id", "id");

-- CreateIndex
CREATE INDEX "announcement_targets_organisation_id_idx" ON "announcement_targets"("organisation_id");

-- CreateIndex
CREATE INDEX "announcement_targets_announcement_id_idx" ON "announcement_targets"("announcement_id");

-- CreateIndex
CREATE INDEX "announcement_targets_target_dojo_id_idx" ON "announcement_targets"("target_dojo_id");

-- CreateIndex
CREATE INDEX "notifications_organisation_id_idx" ON "notifications"("organisation_id");

-- CreateIndex
CREATE INDEX "notifications_dojo_id_idx" ON "notifications"("dojo_id");

-- CreateIndex
CREATE INDEX "notifications_recipient_user_id_idx" ON "notifications"("recipient_user_id");

-- CreateIndex
CREATE INDEX "notification_deliveries_notification_id_idx" ON "notification_deliveries"("notification_id");

-- CreateIndex
CREATE INDEX "notification_deliveries_device_token_id_idx" ON "notification_deliveries"("device_token_id");

-- CreateIndex
CREATE INDEX "notification_outbox_organisation_id_idx" ON "notification_outbox"("organisation_id");

-- CreateIndex
CREATE INDEX "notification_outbox_status_next_attempt_at_idx" ON "notification_outbox"("status", "next_attempt_at");

-- CreateIndex
CREATE UNIQUE INDEX "device_tokens_fcm_token_key" ON "device_tokens"("fcm_token");

-- CreateIndex
CREATE INDEX "device_tokens_user_id_idx" ON "device_tokens"("user_id");

-- CreateIndex
CREATE INDEX "media_objects_organisation_id_idx" ON "media_objects"("organisation_id");

-- CreateIndex
CREATE INDEX "media_objects_dojo_id_idx" ON "media_objects"("dojo_id");

-- CreateIndex
CREATE INDEX "media_objects_owner_user_id_idx" ON "media_objects"("owner_user_id");

-- CreateIndex
CREATE UNIQUE INDEX "media_objects_bucket_name_object_path_key" ON "media_objects"("bucket_name", "object_path");

-- CreateIndex
CREATE INDEX "audit_logs_organisation_id_idx" ON "audit_logs"("organisation_id");

-- CreateIndex
CREATE INDEX "audit_logs_dojo_id_idx" ON "audit_logs"("dojo_id");

-- CreateIndex
CREATE INDEX "audit_logs_actor_user_id_idx" ON "audit_logs"("actor_user_id");

-- CreateIndex
CREATE INDEX "audit_logs_created_at_idx" ON "audit_logs"("created_at");

-- CreateIndex
CREATE INDEX "app_settings_organisation_id_idx" ON "app_settings"("organisation_id");

-- CreateIndex
CREATE UNIQUE INDEX "app_settings_organisation_id_key_key" ON "app_settings"("organisation_id", "key");

-- AddForeignKey
ALTER TABLE "dojos" ADD CONSTRAINT "dojos_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "dojo_settings" ADD CONSTRAINT "dojo_settings_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "role_permissions" ADD CONSTRAINT "role_permissions_role_id_fkey" FOREIGN KEY ("role_id") REFERENCES "roles"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "role_permissions" ADD CONSTRAINT "role_permissions_permission_id_fkey" FOREIGN KEY ("permission_id") REFERENCES "permissions"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "user_role_assignments" ADD CONSTRAINT "user_role_assignments_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "user_role_assignments" ADD CONSTRAINT "user_role_assignments_role_id_fkey" FOREIGN KEY ("role_id") REFERENCES "roles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "user_role_assignments" ADD CONSTRAINT "user_role_assignments_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "user_role_assignments" ADD CONSTRAINT "user_role_assignments_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "user_role_assignments" ADD CONSTRAINT "user_role_assignments_assigned_by_user_id_fkey" FOREIGN KEY ("assigned_by_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "senior_permission_grants" ADD CONSTRAINT "senior_permission_grants_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "senior_permission_grants" ADD CONSTRAINT "senior_permission_grants_senior_user_id_fkey" FOREIGN KEY ("senior_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "senior_permission_grants" ADD CONSTRAINT "senior_permission_grants_permission_id_fkey" FOREIGN KEY ("permission_id") REFERENCES "permissions"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "senior_permission_grants" ADD CONSTRAINT "senior_permission_grants_granted_by_master_id_fkey" FOREIGN KEY ("granted_by_master_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_applications" ADD CONSTRAINT "student_applications_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_applications" ADD CONSTRAINT "student_applications_applicant_user_id_fkey" FOREIGN KEY ("applicant_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_applications" ADD CONSTRAINT "student_applications_reviewed_by_master_id_fkey" FOREIGN KEY ("reviewed_by_master_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "memberships" ADD CONSTRAINT "memberships_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "memberships" ADD CONSTRAINT "memberships_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "memberships" ADD CONSTRAINT "memberships_application_id_fkey" FOREIGN KEY ("application_id") REFERENCES "student_applications"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "memberships" ADD CONSTRAINT "memberships_current_belt_rank_id_fkey" FOREIGN KEY ("current_belt_rank_id") REFERENCES "belt_ranks"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "membership_history" ADD CONSTRAINT "membership_history_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "membership_history" ADD CONSTRAINT "membership_history_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "membership_history" ADD CONSTRAINT "membership_history_changed_by_user_id_fkey" FOREIGN KEY ("changed_by_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "karate_styles" ADD CONSTRAINT "karate_styles_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "belt_ranks" ADD CONSTRAINT "belt_ranks_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "belt_ranks" ADD CONSTRAINT "belt_ranks_karate_style_id_fkey" FOREIGN KEY ("karate_style_id") REFERENCES "karate_styles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_policies" ADD CONSTRAINT "grading_policies_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_policies" ADD CONSTRAINT "grading_policies_karate_style_id_fkey" FOREIGN KEY ("karate_style_id") REFERENCES "karate_styles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_policies" ADD CONSTRAINT "grading_policies_target_belt_rank_id_fkey" FOREIGN KEY ("target_belt_rank_id") REFERENCES "belt_ranks"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_records" ADD CONSTRAINT "grading_records_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_records" ADD CONSTRAINT "grading_records_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_records" ADD CONSTRAINT "grading_records_from_belt_rank_id_fkey" FOREIGN KEY ("from_belt_rank_id") REFERENCES "belt_ranks"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_records" ADD CONSTRAINT "grading_records_to_belt_rank_id_fkey" FOREIGN KEY ("to_belt_rank_id") REFERENCES "belt_ranks"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "grading_records" ADD CONSTRAINT "grading_records_assessed_by_user_id_fkey" FOREIGN KEY ("assessed_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_sessions" ADD CONSTRAINT "attendance_sessions_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_sessions" ADD CONSTRAINT "attendance_sessions_created_by_user_id_fkey" FOREIGN KEY ("created_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_records" ADD CONSTRAINT "attendance_records_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_records" ADD CONSTRAINT "attendance_records_organisation_id_dojo_id_session_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "session_id") REFERENCES "attendance_sessions"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_records" ADD CONSTRAINT "attendance_records_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_records" ADD CONSTRAINT "attendance_records_marked_by_user_id_fkey" FOREIGN KEY ("marked_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_records" ADD CONSTRAINT "attendance_records_updated_by_user_id_fkey" FOREIGN KEY ("updated_by_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "attendance_record_history" ADD CONSTRAINT "attendance_record_history_attendance_record_id_fkey" FOREIGN KEY ("attendance_record_id") REFERENCES "attendance_records"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_types" ADD CONSTRAINT "fee_types_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_assessments" ADD CONSTRAINT "fee_assessments_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_assessments" ADD CONSTRAINT "fee_assessments_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_assessments" ADD CONSTRAINT "fee_assessments_organisation_id_dojo_id_fee_type_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "fee_type_id") REFERENCES "fee_types"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_assessments" ADD CONSTRAINT "fee_assessments_recorded_by_user_id_fkey" FOREIGN KEY ("recorded_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_record_history" ADD CONSTRAINT "fee_record_history_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_record_history" ADD CONSTRAINT "fee_record_history_organisation_id_dojo_id_fee_assessment__fkey" FOREIGN KEY ("organisation_id", "dojo_id", "fee_assessment_id") REFERENCES "fee_assessments"("organisation_id", "dojo_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "fee_record_history" ADD CONSTRAINT "fee_record_history_recorded_by_user_id_fkey" FOREIGN KEY ("recorded_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "events" ADD CONSTRAINT "events_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "events" ADD CONSTRAINT "events_created_by_user_id_fkey" FOREIGN KEY ("created_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "event_registrations" ADD CONSTRAINT "event_registrations_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "event_registrations" ADD CONSTRAINT "event_registrations_organisation_id_event_id_fkey" FOREIGN KEY ("organisation_id", "event_id") REFERENCES "events"("organisation_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "event_registrations" ADD CONSTRAINT "event_registrations_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournaments" ADD CONSTRAINT "tournaments_organisation_id_host_dojo_id_fkey" FOREIGN KEY ("organisation_id", "host_dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournaments" ADD CONSTRAINT "tournaments_created_by_user_id_fkey" FOREIGN KEY ("created_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournament_categories" ADD CONSTRAINT "tournament_categories_organisation_id_tournament_id_fkey" FOREIGN KEY ("organisation_id", "tournament_id") REFERENCES "tournaments"("organisation_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournament_participants" ADD CONSTRAINT "tournament_participants_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournament_participants" ADD CONSTRAINT "tournament_participants_organisation_id_tournament_id_cate_fkey" FOREIGN KEY ("organisation_id", "tournament_id", "category_id") REFERENCES "tournament_categories"("organisation_id", "tournament_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournament_participants" ADD CONSTRAINT "tournament_participants_organisation_id_dojo_id_membership_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "judge_assignments" ADD CONSTRAINT "judge_assignments_organisation_id_tournament_id_category_i_fkey" FOREIGN KEY ("organisation_id", "tournament_id", "category_id") REFERENCES "tournament_categories"("organisation_id", "tournament_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "judge_assignments" ADD CONSTRAINT "judge_assignments_judge_user_id_fkey" FOREIGN KEY ("judge_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "judge_assignments" ADD CONSTRAINT "judge_assignments_assigned_by_user_id_fkey" FOREIGN KEY ("assigned_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "judge_scores" ADD CONSTRAINT "judge_scores_organisation_id_category_id_participant_id_fkey" FOREIGN KEY ("organisation_id", "category_id", "participant_id") REFERENCES "tournament_participants"("organisation_id", "category_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "judge_scores" ADD CONSTRAINT "judge_scores_organisation_id_category_id_judge_assignment__fkey" FOREIGN KEY ("organisation_id", "category_id", "judge_assignment_id") REFERENCES "judge_assignments"("organisation_id", "category_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "tournament_results" ADD CONSTRAINT "tournament_results_organisation_id_category_id_participant_fkey" FOREIGN KEY ("organisation_id", "category_id", "participant_id") REFERENCES "tournament_participants"("organisation_id", "category_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "achievements" ADD CONSTRAINT "achievements_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "achievements" ADD CONSTRAINT "achievements_badge_media_id_fkey" FOREIGN KEY ("badge_media_id") REFERENCES "media_objects"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_achievements" ADD CONSTRAINT "student_achievements_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_achievements" ADD CONSTRAINT "student_achievements_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_achievements" ADD CONSTRAINT "student_achievements_achievement_id_fkey" FOREIGN KEY ("achievement_id") REFERENCES "achievements"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "student_achievements" ADD CONSTRAINT "student_achievements_awarded_by_user_id_fkey" FOREIGN KEY ("awarded_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "certificates" ADD CONSTRAINT "certificates_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "certificates" ADD CONSTRAINT "certificates_organisation_id_dojo_id_membership_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id", "membership_id") REFERENCES "memberships"("organisation_id", "dojo_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "certificates" ADD CONSTRAINT "certificates_media_object_id_fkey" FOREIGN KEY ("media_object_id") REFERENCES "media_objects"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "certificates" ADD CONSTRAINT "certificates_issued_by_user_id_fkey" FOREIGN KEY ("issued_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "announcements" ADD CONSTRAINT "announcements_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "announcements" ADD CONSTRAINT "announcements_published_by_user_id_fkey" FOREIGN KEY ("published_by_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "announcement_targets" ADD CONSTRAINT "announcement_targets_organisation_id_announcement_id_fkey" FOREIGN KEY ("organisation_id", "announcement_id") REFERENCES "announcements"("organisation_id", "id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "announcement_targets" ADD CONSTRAINT "announcement_targets_organisation_id_target_dojo_id_fkey" FOREIGN KEY ("organisation_id", "target_dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notifications" ADD CONSTRAINT "notifications_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notifications" ADD CONSTRAINT "notifications_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notifications" ADD CONSTRAINT "notifications_recipient_user_id_fkey" FOREIGN KEY ("recipient_user_id") REFERENCES "profiles"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notification_deliveries" ADD CONSTRAINT "notification_deliveries_notification_id_fkey" FOREIGN KEY ("notification_id") REFERENCES "notifications"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notification_deliveries" ADD CONSTRAINT "notification_deliveries_device_token_id_fkey" FOREIGN KEY ("device_token_id") REFERENCES "device_tokens"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notification_outbox" ADD CONSTRAINT "notification_outbox_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "notification_outbox" ADD CONSTRAINT "notification_outbox_notification_id_fkey" FOREIGN KEY ("notification_id") REFERENCES "notifications"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "device_tokens" ADD CONSTRAINT "device_tokens_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "profiles"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "media_objects" ADD CONSTRAINT "media_objects_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "media_objects" ADD CONSTRAINT "media_objects_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "media_objects" ADD CONSTRAINT "media_objects_owner_user_id_fkey" FOREIGN KEY ("owner_user_id") REFERENCES "profiles"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "audit_logs" ADD CONSTRAINT "audit_logs_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "audit_logs" ADD CONSTRAINT "audit_logs_organisation_id_dojo_id_fkey" FOREIGN KEY ("organisation_id", "dojo_id") REFERENCES "dojos"("organisation_id", "id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "audit_logs" ADD CONSTRAINT "audit_logs_actor_user_id_fkey" FOREIGN KEY ("actor_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "app_settings" ADD CONSTRAINT "app_settings_organisation_id_fkey" FOREIGN KEY ("organisation_id") REFERENCES "organisations"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "app_settings" ADD CONSTRAINT "app_settings_updated_by_user_id_fkey" FOREIGN KEY ("updated_by_user_id") REFERENCES "profiles"("id") ON DELETE SET NULL ON UPDATE CASCADE;

