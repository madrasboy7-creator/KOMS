# KOMS — Controlled QA Test Accounts & Seed Contract (Phase 5.1)

**Seed Script:** [seed-qa.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/prisma/seed-qa.ts)  
**Isolated Organisation Slug:** `koms-qa-india`  
**Strict Rules:** No passwords, OTPs, JWTs, or private API keys are stored in this document or in Git. QA accounts must only be seeded via controlled Supabase Auth Admin provisioning (`resolveOrCreateSupabaseAuthUser`) after explicit owner approval.

---

## 1. Planned Isolated QA Identities

| QA Identity Key | Env Var for Email | Portal / Scope | Initial Privileges | Execution Status |
| :--- | :--- | :--- | :--- | :--- |
| `GRAND_MASTER_QA` | `QA_GM_EMAIL` | `GRAND_MASTER` (`koms-qa-india`, org-wide) | Organisation admin (QA org only) | **AWAITING OWNER EMAILS & SEED RUN** |
| `MASTER_DOJO_A_QA` | `QA_MASTER_A_EMAIL` | `MASTER` (`QA-DOJO-A` only) | Full Dojo A operational control | **AWAITING OWNER EMAILS & SEED RUN** |
| `MASTER_DOJO_B_QA` | `QA_MASTER_B_EMAIL` | `MASTER` (`QA-DOJO-B` only) | Full Dojo B operational control | **AWAITING OWNER EMAILS & SEED RUN** |
| `SENIOR_DOJO_A_QA` | `QA_SENIOR_A_EMAIL` | `SENIOR` (`QA-DOJO-A` only) | **ZERO (`0`) permissions** (`senior_permission_grants` empty) | **AWAITING OWNER EMAILS & SEED RUN** |
| `STUDENT_DOJO_A_QA` | `QA_STUDENT_A_EMAIL` | `STUDENT` (`QA-DOJO-A`, `KOMS-QAA-0001`) | Active self-service Student (Yellow Belt) | **AWAITING OWNER EMAILS & SEED RUN** |
| `STUDENT_DOJO_B_QA` | `QA_STUDENT_B_EMAIL` | `STUDENT` (`QA-DOJO-B`, `KOMS-QAB-0001`) | Active self-service Student (White Belt) | **AWAITING OWNER EMAILS & SEED RUN** |

---

## 2. Isolated Seeded QA Records

- **Organisation**: `KOMS QA Karate Organisation` (`slug = 'koms-qa-india'`)
- **Dojos**: `QA-DOJO-A` (`KOMS QA Honbu Dojo A`), `QA-DOJO-B` (`KOMS QA Branch Dojo B`)
- **Catalog**: `QA-SHOTOKAN` (`White Belt`, `Yellow Belt`), `QA-MONTHLY` INR fee (`₹1500.00`)
- **Workflow Fixtures**:
  - Pending student application in `QA-DOJO-A`
  - Monthly manual INR fee assessment (`PENDING`, `₹1500.00`) in `QA-DOJO-A`
  - Attendance session (`QA Evening Kata Session`) in `QA-DOJO-A`
  - Tournament (`KOMS QA 5-Judge Championship`), Kobudo (`BO`) division, `STUDENT_DOJO_A_QA` entry, and `SENIOR_DOJO_A_QA` Judge Slot `1`
