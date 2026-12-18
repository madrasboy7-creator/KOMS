# KOMS — Five Portals & Authority Relationships

## 1. Authority Hierarchy

KOMS defines **five official portals**. Four portals participate in an explicit authenticated administrative/member hierarchy, while the fifth operates outside it for unauthenticated public access:

```text
Authenticated Hierarchy:
  Grand Master  ──▶  Master  ──▶  Senior  ──▶  Student
  (Org Level)       (Dojo)     (Delegated)    (Member)

Unauthenticated External Boundary:
  Public Portal (Visitors & Prospective Students — zero administrative authority)
```

## 2. Detailed Portal Specifications

### 2.1 Grand Master Portal (Highest Authority — Organisation Level)
- **Scope**: Entire Karate Organisation across all dojos.
- **Core Responsibilities**:
  - Organisation-level administration and global policies.
  - Creating, activating, and managing Dojos (branches).
  - Assigning and revoking Dojo Masters.
  - Viewing organisation-wide aggregate reports and cross-dojo metrics.
  - Audit oversight across organisation governance actions.
- **Explicit Access Restriction**:
  - **No unrestricted individual student-record access**. Grand Master operates at organisation/aggregate/audit governance level; individual student PII and dojo-level operational records belong to the assigned Dojo Master's authority boundary unless explicitly surfaced via approved audit/summary contracts.

### 2.2 Master Portal (Dojo-Level Administrator)
- **Scope**: Strictly bound to the Master's **assigned dojo(s)** (`dojo_id`).
- **Core Responsibilities**:
  - Full operational administration of the assigned dojo.
  - Reviewing and approving or rejecting Public Portal student registration applications (mandatory gate before Student membership activates).
  - Managing dojo student records, promotions, and member statuses.
  - Managing Senior instructors/staff and assigning **individual, explicit permissions** to each Senior.
  - Recording and overseeing dojo attendance, fees, local events, and branch reports.
- **Isolation Constraint**:
  - Cannot view, modify, or approve records belonging to another Master's dojo.

### 2.3 Senior Portal (Delegated Dojo Operations)
- **Scope**: Strictly bound to the assigned dojo (`dojo_id`) **and** the explicit permission set granted to that Senior account.
- **Core Responsibilities**:
  - Executes delegated dojo operational tasks (for example: viewing/approving/rejecting applications when explicitly permitted, reading student rosters, marking/QR checking attendance, manual INR fee records, belt gradings, dojo event management, 5-judge assigned scoring, dojo announcements, and read-only dojo settings) **only** when individually granted by the assigned Master via `senior_permission_grants`.
- **Explicit Access Restriction**:
  - **No automatic inheritance of Master permissions**. A Senior starts with zero administrative privileges and receives only fine-grained capabilities explicitly assigned by their Master; revoking a permission takes effect immediately (`HTTP 403` + dashboard refresh on resume).

### 2.4 Student Portal (Registered Member)
- **Scope**: Self-service scope strictly bound to the authenticated student's own record (`student_id`, `dojo_id`).
- **Core Responsibilities**:
  - Viewing and managing permitted personal profile fields.
  - Viewing personal attendance history and fee history.
  - Viewing personal achievements, belt/grade history, and certificates.
  - Accessing personal QR ID for dojo check-in/verification.
  - Reading dojo and organisation announcements.
- **Activation Gate**:
  - A Student account becomes active **only after** a Master approves the corresponding registration application.

### 2.5 Public Portal (Unauthenticated Visitors & Prospective Students)
- **Scope**: Public, unauthenticated read-only discovery + registration intake.
- **Core Responsibilities**:
  - Exploring registered dojos and public dojo information.
  - Viewing public organisation/dojo events and tournaments.
  - Submitting student registration applications linked to a target dojo.
- **Explicit Access Restriction**:
  - **Zero administrative authority**. Cannot read internal member records, attendance, fees, or private announcements. Submitting an application does **not** activate Student membership until approved by the assigned Master.

## 3. Portal Authority & Boundary Matrix

| Capability | Grand Master | Master | Senior | Student | Public |
| :--------- | :----------- | :----- | :----- | :------ | :----- |
| Manage Organisation & Global Policies | Allowed | Denied | Denied | Denied | Denied |
| Create/Manage Dojos & Assign Masters | Allowed | Denied | Denied | Denied | Denied |
| View Org Reports & Audit Logs | Allowed | Denied (Branch only) | Denied | Denied | Denied |
| Unrestricted Individual Student Records | **Denied** | Allowed (Assigned Dojo) | Grant-only (Restricted) | Self-only | Denied |
| Approve Public Student Applications | Denied (Org policy only) | **Allowed (Assigned Dojo)** | Grant-only if explicitly permitted | Denied | Denied |
| Grant/Revoke Senior Permissions | Denied | **Allowed (Assigned Dojo)** | Denied | Denied | Denied |
| Dojo Attendance / Fees / Events Ops | Denied (Aggregate only) | Allowed (Assigned Dojo) | **Explicit Grant Only** | View own | Public events only |
| Personal QR ID, Certificates, Fee History | N/A | Dojo admin view | Self if student-linked | **Self-only** | Denied |
| Browse Public Dojos & Submit Application | Public read | Public read | Public read | Public read | **Allowed** |
