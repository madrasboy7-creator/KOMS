-- System Role & Permission Reference Catalog (Immutable System Metadata)
-- Contains ZERO fake students, dojos, organisations, or administrator accounts.

INSERT INTO public.roles (code, name, description, hierarchy_rank)
VALUES
  ('GRAND_MASTER'::public."RoleCode", 'Grand Master', 'Organisation-level governance, dojos, Master assignments, global policies, aggregate reports and audit oversight.', 1),
  ('MASTER'::public."RoleCode", 'Master', 'Dojo-level administrator managing assigned dojo, student approvals, student records, Seniors, permissions, attendance, fees, events and branch reports.', 2),
  ('SENIOR'::public."RoleCode", 'Senior', 'Delegated dojo operations performing only responsibilities individually granted by the assigned Master.', 3),
  ('STUDENT'::public."RoleCode", 'Student', 'Registered active dojo member with self-service access to permitted profile, attendance, fees, certificates, achievements, QR ID and announcements.', 4)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.permissions (code, name, description, scope_level)
VALUES
  ('APPLICATION_VIEW', 'View Student Applications', 'View pending and historical student registration applications for assigned dojo.', 'DOJO'),
  ('STUDENT_APPROVE', 'Approve Student Applications', 'Approve or request corrections on student registration applications for assigned dojo.', 'DOJO'),
  ('STUDENT_VIEW', 'View Student Records', 'View permitted student records within assigned dojo.', 'DOJO'),
  ('ATTENDANCE_VIEW', 'View Attendance', 'View attendance sessions, records and history within assigned dojo.', 'DOJO'),
  ('ATTENDANCE_MARK', 'Mark Attendance', 'Create attendance sessions and mark or update attendance records within assigned dojo.', 'DOJO'),
  ('FEE_VIEW', 'View Fees', 'View dojo fee types, assessments and manual fee history within assigned dojo.', 'DOJO'),
  ('FEE_RECORD', 'Record Fees', 'Create fee assessments and record manual INR fee updates within assigned dojo.', 'DOJO'),
  ('GRADING_VIEW', 'View Grading Records', 'View dojo grading records within assigned dojo.', 'DOJO'),
  ('GRADING_RECORD', 'Record Grading Results', 'Record grading outcomes within assigned dojo.', 'DOJO'),
  ('EVENT_MANAGE', 'Manage Dojo Events', 'Create and manage dojo events and event registrations.', 'DOJO'),
  ('TOURNAMENT_SCORE', 'Submit Tournament Scores', 'Submit judge scores for assigned tournament categories.', 'TOURNAMENT'),
  ('ANNOUNCEMENT_PUBLISH', 'Publish Dojo Announcements', 'Publish announcements scoped to assigned dojo.', 'DOJO'),
  ('DOJO_SETTINGS_VIEW', 'View Dojo Settings', 'View configuration settings for assigned dojo.', 'DOJO')
ON CONFLICT (code) DO NOTHING;
