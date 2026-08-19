# Audit Recommendation Tracking System (ARTS)
## Final Year Project Documentation — Rwanda Revenue Authority (RRA)

---

## 1. Abstract

The **Audit Recommendation Tracking System (ARTS)** is a web-based application developed for the **Rwanda Revenue Authority (RRA)**, specifically the **Internal Audit and Integrity Department (IAID)**. It digitizes the end-to-end lifecycle of audit recommendations — from creation by auditors, through department implementation and evidence submission, to validation by internal audit and final approval by directors.

The system replaces manual, spreadsheet-based, or fragmented tracking with a centralized platform that provides role-based access, workflow management, deadline monitoring with red-flag alerts, email and in-app notifications, evidence management, reporting, and data backup.

---

## 2. Problem Statement

Before ARTS, RRA faced several challenges in managing audit recommendations:

| Problem | Impact |
|---------|--------|
| **Manual tracking** | Recommendations tracked in spreadsheets or email threads; easy to lose or duplicate records |
| **No centralized visibility** | Directors and auditors could not easily see status across all departments |
| **Delayed follow-up** | Missed deadlines were not automatically highlighted |
| **Weak accountability** | Hard to trace who submitted, validated, or changed a recommendation |
| **Evidence scattered** | Supporting documents stored in emails or local folders, not linked to findings |
| **No workflow enforcement** | No formal path from auditor → department → auditor → director |
| **Reporting burden** | Generating management reports required manual compilation |
| **Security gaps** | No role-based control over who can create, view, or approve recommendations |

**Core problem:** RRA lacked an integrated digital system to **track, monitor, and manage audit recommendations** across departments in a transparent, auditable, and timely manner.

---

## 3. Objectives

### 3.1 General Objective
To design and implement a web-based **Audit Recommendation Tracking System** that enables RRA to efficiently manage audit findings and recommendations from creation to closure.

### 3.2 Specific Objectives
1. Allow internal auditors to **create, edit, and submit** audit recommendations with multiple findings per audit report.
2. Enable departments to **respond with implementation details and evidence**.
3. Provide a **workflow engine** that moves recommendations through defined statuses (draft → submitted → validated → director approval).
4. Implement **role-based access control** for auditors, directors, department staff, and administrators.
5. Send **notifications and emails** at key workflow events.
6. Display **dashboards and reports** with deadline exceeded (red flag) indicators.
7. Support **Excel and PDF export** for management reporting.
8. Allow **draft saving** at any stage of data entry.
9. Maintain an **audit trail** (change logs) for accountability.
10. Provide **user management** and **database backup** for system administrators.

---

## 4. System Overview — What ARTS Does

ARTS is a full-stack web application consisting of:

- **Frontend (React)** — User interface at `http://localhost:3000`
- **Backend (Spring Boot REST API)** — Business logic at `http://localhost:8080/api`
- **Database (PostgreSQL)** — Persistent storage (`auditdb`)

### Main Capabilities

| Module | Description |
|--------|-------------|
| **Authentication** | Login, signup (department staff), forgot/reset password |
| **Audit Entry** | Create/edit recommendations with multiple findings, attachments, draft save |
| **Draft Management** | Save incomplete work and resume later |
| **Reports & Dashboard** | View, filter, search recommendations; red-flag overdue items |
| **Department Response** | Focal persons submit implementation activities and evidence |
| **Director Review** | Directors validate and comment on recommendations |
| **Evidence Management** | Upload/link audit reports and department evidence files |
| **Notifications** | In-app bell notifications for workflow events |
| **Reminders & Meetings** | Auditors/directors send reminders and meeting requests |
| **Export** | Excel and PDF report generation |
| **User Management** | Admins create users and assign roles |
| **Backup Management** | Scheduled and manual database backups |
| **Help & Support** | In-app user guidance |

---

## 5. Technology Stack

### 5.1 Frontend
| Technology | Version / Purpose |
|------------|-------------------|
| **React** | 19.x — UI framework |
| **React Router** | 7.x — Page navigation |
| **Create React App** | 5.x — Build tooling |
| **JavaScript (ES6+)** | Component logic |
| **CSS** | Custom styling per module |

### 5.2 Backend
| Technology | Version / Purpose |
|------------|-------------------|
| **Java** | 17 |
| **Spring Boot** | 3.2.0 |
| **Spring Web** | REST API |
| **Spring Data JPA** | Database ORM |
| **Spring Security** | Authentication framework |
| **Spring Mail** | Email notifications (SMTP/Gmail) |
| **Lombok** | Reduce boilerplate code |
| **Maven** | Dependency & build management |
| **Apache POI** | Excel export |
| **iText** | PDF export |

### 5.3 Database & Infrastructure
| Technology | Purpose |
|------------|---------|
| **PostgreSQL** | Relational database |
| **Hibernate/JPA** | Object-relational mapping (`ddl-auto=update`) |
| **HikariCP** | Connection pooling |

### 5.4 Development Tools
- **Cursor / VS Code** — IDE
- **Git** — Version control
- **Maven Wrapper (`mvnw`)** — Backend builds without global Maven install
- **npm** — Frontend package management

---

## 6. System Architecture

ARTS follows a **three-tier architecture**:

```
┌─────────────────────────────────────────────────────────┐
│                    PRESENTATION TIER                     │
│              React SPA (Browser / Port 3000)             │
│   Login | Home | Audit Entry | Reports | Admin Pages    │
└──────────────────────────┬──────────────────────────────┘
                           │ HTTP/REST (JSON)
                           │ Header: X-User-Email
┌──────────────────────────▼──────────────────────────────┐
│                    APPLICATION TIER                      │
│           Spring Boot REST API (Port 8080)                │
│  Controllers → Services → Repositories → Utilities       │
└──────────────────────────┬──────────────────────────────┘
                           │ JDBC/JPA
┌──────────────────────────▼──────────────────────────────┐
│                      DATA TIER                           │
│                  PostgreSQL (auditdb)                    │
└─────────────────────────────────────────────────────────┘
```

### Backend Layer Structure (Package: `rra.gov.rw.audit`)
| Layer | Package | Responsibility |
|-------|---------|----------------|
| **Controller** | `controller.*` | REST endpoints, HTTP handling |
| **Service** | `service.*` | Business logic, workflow, validation |
| **Repository** | `repository.*` | Database queries (JPA) |
| **Model/Entity** | `model.*` | Database table mappings |
| **DTO** | `dto.*` | Request/response data transfer objects |
| **Config** | `config.*` | Security, data initialization |
| **Util** | `util.*` | Permission checks |

### Frontend Structure
| Folder | Responsibility |
|--------|----------------|
| `src/components/` | UI pages (Home, AuditEntry, Reports, etc.) |
| `src/services/api.js` | All API calls to backend |
| `src/utils/roleUtils.js` | Role-based UI permissions |
| `public/` | Static assets (RRA logo, favicon) |

---

## 7. How the System Was Built (Development Approach)

### 7.1 Methodology
The system was developed using an **iterative / incremental** approach:

1. **Requirements gathering** — Understanding RRA IAID audit recommendation workflow
2. **Database design** — Entity-relationship modeling for users, recommendations, evidence, responses
3. **Backend-first API development** — Spring Boot REST endpoints with JPA entities
4. **Frontend integration** — React components consuming REST APIs
5. **Feature increments** — Multiple findings, department responses, reporting, notifications, drafts
6. **Testing & refinement** — Manual testing per role, bug fixes (e.g., enum migrations, draft saving)

### 7.2 Key Design Patterns Used
- **MVC (Model-View-Controller)** — Separates data, UI, and logic
- **REST API** — Stateless HTTP communication
- **DTO Pattern** — Separate API contracts from database entities
- **Repository Pattern** — Abstract database access via Spring Data JPA
- **Role-Based Access Control (RBAC)** — Permissions checked in `PermissionUtil`
- **Service Layer Pattern** — Business rules centralized in service classes

### 7.3 Authentication Approach
- Users authenticate via `/api/auth/login`
- Frontend stores `userEmail`, `userRole`, `userDepartment` in `localStorage`
- Each API request sends `X-User-Email` header
- Backend resolves user and checks permissions per operation
- Passwords hashed with **BCrypt**

---

## 8. User Roles (Actors)

| Role | Code | Primary Responsibility |
|------|------|------------------------|
| **Internal Auditor** | `INTERNAL_AUDITOR` | Creates and manages audit recommendations |
| **Director – Internal Audit** | `DIRECTOR_IA` | Reviews/validates IA & EA recommendations |
| **Team Leader QMS** | `TEAM_LEADER_QMS` | Manages QMS-type recommendations |
| **Commissioner – IAID** | `COMMISSIONER_IAID` | Senior oversight, broad access |
| **Departmental Focal Person** | `DEPARTMENTAL_FOCAL_PERSON` | Responds to recommendations for their department |
| **Departmental Staff** | `DEPARTMENTAL_STAFF` | Views department items, submits evidence |
| **System Administrator** | `SYSTEM_ADMINISTRATOR` | User management, backups, full access |

---

## 9. System Workflow

### 9.1 Recommendation Lifecycle (Auditor Side)

```mermaid
flowchart TD
    A[Auditor opens Audit Entry] --> B{Save or Submit?}
    B -->|Save Draft| C[Status: DRAFT]
    C --> D[Resume from Saved Drafts]
    D --> A
    B -->|Submit| E[Status: SUBMITTED_FOR_VALIDATION]
    E --> F[Notification to Department]
    F --> G[Department responds with evidence]
    G --> H[Auditor validates response]
    H -->|Approve| I[Status: PROPOSED_TO_DIRECTOR]
    H -->|Reject| J[Status: RETURNED_BY_AUDITOR]
    J --> G
    I --> K[Director Review]
    K -->|Approve| L[Status: VALIDATED_BY_DIRECTOR]
    K -->|Return| M[Back to Department/Auditor]
    L --> N[Recommendation tracked to completion]
```

### 9.2 Workflow Status Values (`AuditRecommendation.WorkflowStatus`)

| Status | Meaning |
|--------|---------|
| `DRAFT` | Saved but not yet submitted |
| `ASSIGNED_TO_FOCAL_PERSON` | Assigned to department focal person |
| `ASSIGNED_TO_STAFF` | Assigned to implementing staff |
| `RETURNED_TO_FOCAL_PERSON` | Sent back to focal person |
| `SUBMITTED_FOR_VALIDATION` | Department submitted; awaiting auditor |
| `RETURNED_BY_AUDITOR` | Auditor rejected; needs revision |
| `PROPOSED_TO_DIRECTOR` | Auditor approved; awaiting director |
| `VALIDATED_BY_DIRECTOR` | Director final approval |

### 9.3 Department Response Workflow

```mermaid
flowchart LR
    A[DRAFT] --> B[SUBMITTED_TO_AUDITOR]
    B --> C[VALIDATED_BY_AUDITOR]
    C --> D[PROPOSED_TO_DIRECTOR]
    D --> E[VALIDATED_BY_DIRECTOR]
    B --> F[RETURNED_TO_DEPARTMENT]
    F --> A
```

### 9.4 Implementation Status Tracking

Departments and auditors track physical implementation using:
- Pending → In Progress → Partially Implemented → Fully Implemented
- Also: Not Implemented, Not Applicable, Beyond RRA Management Control

### 9.5 Red Flag Logic (Deadline Monitoring)

A recommendation shows a **red flag** when:
1. Deadline has passed, **AND**
2. Actual implementation date is not set, **AND**
3. Status is not fully completed

This appears in Reports, Dashboard, PDF, and Excel exports.

---

## 10. Core Features in Detail

### 10.1 Audit Entry
- Capture audit team, audit type, engagement title, report title
- Add **multiple findings** in one session (bulk create API)
- Per finding: title, description, recommendation, corrective actions, deadline
- Assign responsible department and staff
- Upload final audit report attachment
- **Save Draft** at any point (partial data allowed)
- **Submit for Validation** when all required fields complete

### 10.2 Reports & Dashboard
- Role-filtered views (department staff see only their department)
- Search and filter by department, status, dates
- Dashboard statistics: total, pending, in progress, completed, overdue
- Export to **Excel** and **PDF**
- Director IA sees IA/EA only; QMS Team Leader sees QMS only

### 10.3 Department Response
- Focal person clicks **Manage** on a recommendation
- Fills implementation activities, person who carried out, description, comments
- Uploads evidence files (PDF, DOC, JPG, PNG)
- Saves draft or submits to internal auditor

### 10.4 Evidence Management
- Auditors upload audit report evidence
- Departments upload standalone evidence before linking to recommendations
- Evidence linked to specific recommendations

### 10.5 Notifications & Email
- In-app notification bell for workflow events
- Email via SMTP (Gmail) for director alerts, department notifications, password reset

### 10.6 Administration
- **User Management** — Create users, assign roles (Director IA, QMS Team Leader)
- **Backup Management** — Manual and scheduled PostgreSQL backups
- **Change Logs** — Track who changed what and when

---

## 11. Database Entities (Main Tables)

| Entity / Table | Purpose |
|----------------|---------|
| `users` | System users, roles, departments |
| `departments` | RRA departments/divisions |
| `audit_recommendations` | Core audit findings and recommendations |
| `recommendation_activities` | Implementation activities list |
| `department_responses` | Department implementation responses |
| `evidence` | Uploaded files and metadata |
| `notifications` | In-app notifications |
| `comments` | Comments on recommendations |
| `audit_recommendation_change_logs` | Audit trail for recommendation changes |
| `reminders` | Reminder messages |
| `meeting_requests` | Meeting scheduling requests |
| `backups` | Backup metadata |

---

## 12. API Endpoints Summary

| Base Path | Purpose |
|-----------|---------|
| `/api/auth` | Login, signup, password reset |
| `/api/audit-recommendations` | CRUD, bulk create, workflow updates |
| `/api/department-responses` | Department response draft/submit/validate |
| `/api/dashboard/stats` | Dashboard statistics |
| `/api/reports` | Excel/PDF export |
| `/api/evidence` | File upload and linking |
| `/api/notifications` | In-app notifications |
| `/api/users` | User management |
| `/api/backups` | Database backup |
| `/api/reminders` | Send reminders |
| `/api/meeting-requests` | Meeting requests |
| `/api/comments` | Comments |
| `/health` | System health check |

---

## 13. Use Case Diagram — Textual Description (For Your Drawing)

Below is a complete description you can use to draw your UML Use Case Diagram in Lucidchart, Draw.io, StarUML, or Visio.

### 13.1 System Boundary
Draw a large rectangle labeled:
**"Audit Recommendation Tracking System (ARTS)"**

### 13.2 Actors (Stick Figures Outside the Boundary)

Place these **7 actors** around the system boundary:

| Actor | Position Suggestion |
|-------|---------------------|
| **Internal Auditor** | Left side |
| **Director – Internal Audit** | Top |
| **Team Leader QMS** | Top-right |
| **Commissioner – IAID** | Right |
| **Departmental Focal Person** | Bottom-left |
| **Departmental Staff** | Bottom |
| **System Administrator** | Bottom-right |

**Optional external actor:**
- **Email System (SMTP)** — External system for send notifications

### 13.3 Use Cases (Ovals Inside the Boundary)

Group use cases into **7 packages** (optional UML rectangles inside the boundary):

#### Package A — Authentication
| Use Case | Description |
|----------|-------------|
| **UC-01: Login** | User enters email/password |
| **UC-02: Sign Up** | New department staff registers |
| **UC-03: Forgot Password** | Request temporary password via email |
| **UC-04: Reset Password** | Set new password after temp login |

**Actors:** All users (UC-01 to UC-04 for staff signup: Focal Person, Staff)

#### Package B — Recommendation Management
| Use Case | Description |
|----------|-------------|
| **UC-05: Create Audit Recommendation** | Enter audit details and findings |
| **UC-06: Save Draft Recommendation** | Save incomplete recommendation |
| **UC-07: Submit Recommendation for Validation** | Send to responsible department |
| **UC-08: Edit Recommendation** | Modify existing recommendation |
| **UC-09: Delete Recommendation** | Remove recommendation |
| **UC-10: Create Multiple Findings (Bulk)** | Add several findings in one entry |
| **UC-11: Upload Audit Report Evidence** | Attach final audit report file |
| **UC-12: View Saved Drafts** | List and resume draft recommendations |

**Actors:**
- Internal Auditor → UC-05 to UC-12
- Director IA, Commissioner, System Admin → UC-05 to UC-12
- Team Leader QMS → UC-05 to UC-12 (QMS types only)

#### Package C — Department Response
| Use Case | Description |
|----------|-------------|
| **UC-13: View Department Recommendations** | See recommendations assigned to own department |
| **UC-14: Submit Department Response** | Provide implementation details |
| **UC-15: Save Draft Response** | Save partial department response |
| **UC-16: Upload Department Evidence** | Attach proof of implementation |
| **UC-17: Submit Evidence to Auditor** | Send standalone evidence |

**Actors:**
- Departmental Focal Person → UC-13 to UC-16
- Departmental Staff → UC-13, UC-17 (view + evidence)
- Focal Person → UC-14, UC-15 (Manage button)

#### Package D — Validation & Review
| Use Case | Description |
|----------|-------------|
| **UC-18: Validate Department Response** | Auditor approves/rejects response |
| **UC-19: Director Review** | Director validates and comments |
| **UC-20: Update Workflow Status** | Move recommendation through workflow |
| **UC-21: Update Implementation Status** | Mark pending/in progress/completed |
| **UC-22: Provide Action Plan** | Director comments on recommendation |

**Actors:**
- Internal Auditor → UC-18, UC-20, UC-21
- Director IA, Team Leader QMS, Commissioner → UC-19, UC-20, UC-22

#### Package E — Reporting & Monitoring
| Use Case | Description |
|----------|-------------|
| **UC-23: View Dashboard** | See statistics and charts |
| **UC-24: View Reports** | Browse all recommendations |
| **UC-25: Search & Filter Recommendations** | Find specific records |
| **UC-26: Export Report to Excel** | Download Excel file |
| **UC-27: Export Report to PDF** | Download PDF file |
| **UC-28: View Red Flag / Overdue Items** | Identify missed deadlines |

**Actors:**
- All authenticated users (filtered by role/department)
- Auditors, Directors, Admin → full export access

#### Package F — Communication
| Use Case | Description |
|----------|-------------|
| **UC-29: Receive In-App Notification** | Bell icon alerts |
| **UC-30: Send Email Notification** | System sends email on events |
| **UC-31: Send Reminder** | Auditor reminds department |
| **UC-32: Request Meeting** | Schedule follow-up meeting |
| **UC-33: Add Comment** | Comment on a recommendation |

**Actors:**
- UC-29: All users
- UC-31, UC-32: Auditor, Director, Commissioner, Admin
- UC-33: All authorized viewers

#### Package G — Administration
| Use Case | Description |
|----------|-------------|
| **UC-34: Manage Users** | Create/edit users and roles |
| **UC-35: Create Database Backup** | Manual backup |
| **UC-36: Restore / View Backups** | Backup management |
| **UC-37: View Change Logs** | Audit trail history |
| **UC-38: Access Help & Support** | In-app help pages |

**Actors:**
- UC-34, UC-35, UC-36: Director IA, Team Leader QMS, System Admin
- UC-37: Auditors, Admin
- UC-38: All users

### 13.4 Actor ↔ Use Case Relationships (Associations)

Draw lines from actors to use cases they perform:

```
Internal Auditor ──────► UC-05, UC-06, UC-07, UC-08, UC-10, UC-11, UC-12,
                          UC-18, UC-20, UC-21, UC-23–UC-28, UC-31, UC-33, UC-37, UC-38

Director IA ────────────► UC-05–UC-12, UC-19–UC-22, UC-23–UC-28, UC-31–UC-34,
                          UC-37, UC-38

Team Leader QMS ────────► Same as Director IA but QMS recommendations only

Commissioner IAID ──────► UC-08, UC-19–UC-22, UC-23–UC-28, UC-31, UC-38

Departmental Focal Person ► UC-01, UC-02, UC-13–UC-16, UC-23–UC-25, UC-29, UC-38

Departmental Staff ─────► UC-01, UC-02, UC-13, UC-17, UC-23–UC-25, UC-29, UC-38

System Administrator ───► ALL use cases (full access)
```

### 13.5 Include & Extend Relationships

| Relationship | Type | Description |
|--------------|------|-------------|
| UC-07 **includes** UC-11 | «include» | Submitting requires audit report attachment |
| UC-14 **includes** UC-16 | «include» | Full department submit requires evidence |
| UC-07 **extends** UC-06 | «extend» | Submit is optional extension of save draft |
| UC-26, UC-27 **extend** UC-24 | «extend» | Export extends view reports |
| UC-30 **extends** UC-07, UC-14, UC-19 | «extend» | Email sent after key workflow events |

### 13.6 Mermaid Use Case Diagram (Starter Template)

You can paste this into [Mermaid Live Editor](https://mermaid.live) as a starting point:

```mermaid
flowchart TB
    subgraph ARTS["Audit Recommendation Tracking System (ARTS)"]
        UC01[Login]
        UC05[Create Recommendation]
        UC06[Save Draft]
        UC07[Submit for Validation]
        UC14[Submit Dept Response]
        UC18[Validate Response]
        UC19[Director Review]
        UC23[View Dashboard]
        UC26[Export Excel/PDF]
        UC34[Manage Users]
    end

    Auditor((Internal Auditor))
    Director((Director IA))
    FocalPerson((Dept Focal Person))
    Staff((Dept Staff))
    Admin((System Admin))

    Auditor --> UC05 & UC06 & UC07 & UC18 & UC23 & UC26
    Director --> UC19 & UC23 & UC26 & UC34
    FocalPerson --> UC01 & UC14 & UC23
    Staff --> UC01 & UC23
    Admin --> UC34
```

---

## 14. Sequence Flow Example — End to End

**Scenario:** Auditor creates a recommendation, department implements, director approves.

```
1. Internal Auditor logs in
2. Opens Audit Entry → fills form → Save Draft (DRAFT)
3. Completes form → Submit for Validation (SUBMITTED_FOR_VALIDATION)
4. System notifies Department Focal Person (in-app + email)
5. Focal Person opens Reports → Manage → fills response → Submit to Auditor
6. Internal Auditor validates → Approve (PROPOSED_TO_DIRECTOR)
7. Director opens Director Review → validates → VALIDATED_BY_DIRECTOR
8. System updates dashboard; red flag clears when implementation date set
9. Management exports PDF/Excel report for quarterly review
```

---

## 15. Non-Functional Requirements Addressed

| Requirement | How ARTS Addresses It |
|-------------|----------------------|
| **Security** | Role-based access, BCrypt passwords, header-based user identity |
| **Availability** | Health endpoint, backup system |
| **Usability** | Role-specific dashboards, help pages, draft saving |
| **Scalability** | REST API + separate frontend; PostgreSQL |
| **Auditability** | Change logs, timestamps, workflow history |
| **Maintainability** | Layered architecture, modular React components |

---

## 16. Scope

### In Scope
- Audit recommendation CRUD and workflow
- Department responses and evidence
- Dashboard, reports, export
- Notifications and email
- User management and backups
- IA, EA, QMS/IA, QMS/EA recommendation types

### Out of Scope (Future Work)
- Mobile native app
- Integration with RRA ERP/finance systems
- Digital signatures
- Advanced analytics / BI dashboards
- Single Sign-On (SSO) with RRA Active Directory

---

## 17. Project Structure (Repository Layout)

```
audit-tracking-system/
├── audit-backend/
│   └── audit/
│       ├── src/main/java/auca/ac/rw/audit/
│       │   ├── controller/     # REST API
│       │   ├── service/        # Business logic
│       │   ├── repository/     # Data access
│       │   ├── model/          # Entities
│       │   ├── dto/            # Data transfer
│       │   ├── config/         # Configuration
│       │   └── util/           # Permissions
│       ├── src/main/resources/
│       │   ├── application.properties
│       │   └── db/             # SQL migrations
│       └── pom.xml
├── audit-frontend/
│   ├── src/
│   │   ├── components/         # React pages
│   │   ├── services/api.js     # API client
│   │   └── utils/roleUtils.js  # Role helpers
│   └── package.json
└── backups/                    # Database backup files
```

---

## 18. Conclusion

The Audit Recommendation Tracking System (ARTS) successfully addresses RRA's need for a **centralized, transparent, and accountable** platform to manage audit recommendations. By combining a modern **React frontend**, a robust **Spring Boot backend**, and a reliable **PostgreSQL database**, the system supports the full audit recommendation lifecycle — from draft creation through department implementation to director validation — while providing real-time monitoring, deadline alerts, and exportable reports for management decision-making.

---

## 19. Suggested Chapters for Your Final Year Book

1. **Introduction** — Background of RRA, IAID, problem statement
2. **Literature Review** — Audit management systems, workflow systems, RBAC
3. **Requirements Analysis** — Functional & non-functional requirements, use cases
4. **System Design** — Architecture, ER diagram, workflow diagrams, UI design
5. **Implementation** — Technology stack, key modules, code structure
6. **Testing** — Test cases per role, sample scenarios
7. **Results & Discussion** — Screenshots, workflow demonstration
8. **Conclusion & Future Work**

---

*Document prepared for: Final Year Project — Audit Recommendation Tracking System (ARTS)*  
*Organization: Rwanda Revenue Authority (RRA)*  
*Department: Internal Audit and Integrity Department (IAID)*
