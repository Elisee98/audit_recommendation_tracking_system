# Audit Recommendation Tracking System (ARTS)

A full-stack web application for Rwanda Revenue Authority's Internal Audit Unit to manage, track, and report on audit recommendations across departments.

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [Database Setup](#database-setup)
  - [Backend](#backend)
  - [Frontend](#frontend)
- [Demo Accounts](#demo-accounts)
- [User Roles](#user-roles)
- [Key Pages](#key-pages)
- [Export & Reports](#export--reports)
- [Screenshots](#screenshots)

---

## Overview

ARTS digitises the audit recommendation lifecycle at Rwanda Revenue Authority (RRA). Auditors raise findings, directors dispatch them to responsible departments, department focal persons submit evidence, and auditors validate closure — all tracked in one place with full change logs, notifications, and exportable reports.

---

## Features

- **Role-based access control** — five distinct roles with tailored views and permissions
- **Full audit workflow** — Draft → Dispatch → Evidence Upload → Validation → Closed
- **Analytics Dashboard** — KPI cards, SVG bar/donut charts, department progress matrix
- **Reports & Export** — PDF and Excel exports branded with RRA / ARTS headers
- **Real-time Notifications** — in-app bell and email alerts on status changes
- **OTP Password Reset** — email-based one-time-password flow
- **Settings Page** — profile info, password change, and light/dark theme toggle
- **Backup Management** — admin-triggered database backups
- **Comments & Change Log** — full audit trail on every recommendation

---

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 19, React Router v7, Create React App |
| Backend | Spring Boot 3.2.0, Java 21 |
| Database | PostgreSQL 14+ |
| Auth | Spring Security + JWT (stateless) |
| PDF Export | iText 5 |
| Excel Export | Apache POI 5.2.4 |
| Email | Spring Mail (SMTP) |
| ORM | Spring Data JPA / Hibernate 6 |

---

## Project Structure

```
audit-tracking-system/
├── audit-backend/
│   └── audit/
│       ├── src/main/java/auca/ac/rw/audit/
│       │   ├── config/        # Security, CORS, data seeders
│       │   ├── controller/    # REST endpoints
│       │   ├── dto/           # Request / Response objects
│       │   ├── model/         # JPA entities
│       │   ├── repository/    # Spring Data interfaces
│       │   ├── service/       # Business logic
│       │   └── util/
│       └── src/main/resources/
│           └── application.properties
└── audit-frontend/
    └── src/
        ├── components/        # All pages and UI components
        ├── services/api.js    # Centralised API layer
        ├── styles/            # CSS variables and status tokens
        └── utils/roleUtils.js # Role permission helpers
```

---

## Getting Started

### Prerequisites

| Tool | Version |
|---|---|
| Java (JDK) | 21 |
| Maven | 3.9+ (or use `./mvnw` wrapper) |
| Node.js | 18+ |
| npm | 9+ |
| PostgreSQL | 14+ |

---

### Database Setup

1. Start PostgreSQL and open `psql` (or pgAdmin).
2. Create the database:

```sql
CREATE DATABASE auditdb;
```

3. The application auto-creates all tables on first run (`spring.jpa.hibernate.ddl-auto=update`). No manual schema script is needed.

> **Tip:** Update `audit-backend/audit/src/main/resources/application.properties` with your PostgreSQL username and password before starting.

```properties
spring.datasource.username=postgres
spring.datasource.password=your_password
```

---

### Backend

```bash
cd audit-backend/audit

# Using the Maven wrapper (no Maven installation needed)
./mvnw spring-boot:run        # Linux / macOS
mvnw.cmd spring-boot:run      # Windows

# Or build a JAR first
./mvnw package -DskipTests
java -jar target/audit-0.0.1-SNAPSHOT.jar
```

The backend starts on **http://localhost:8080**.

---

### Frontend

```bash
cd audit-frontend
npm install
npm start
```

The frontend starts on **http://localhost:3000** and proxies API calls to port 8080.

---

## Demo Accounts

These accounts are created automatically on first startup if they do not exist:

| Role | Email | Password |
|---|---|---|
| Internal Auditor | `kezacardine09@gmail.com` | `auditor001` |
| Director IA | `kezacardine09+director@gmail.com` | `directorIa001` |
| QMS Auditor | `kezacardine09+qmsauditor@gmail.com` | `qmsAuditor001` |
| QMS Team Leader | `kezacardine09+qmsleader@gmail.com` | `qmsLeader001` |
| Departmental Staff | `kezacardine09+focal@gmail.com` | `focal001` |
| Commissioner General | `commissioner@rra.gov.rw` | `commissioner001` |

> Admin accounts can be created via the SQL scripts in `audit-backend/audit/create_admin.sql` or through the User Management page once logged in as an existing admin.

---

## User Roles

| Role | Key Permissions |
|---|---|
| `INTERNAL_AUDITOR` | Create/edit recommendations, manage drafts, validate evidence |
| `DIRECTOR_IA` | Dispatch recommendations to departments, review and approve |
| `QMS_AUDITOR` | Same as Internal Auditor for QMS track |
| `TEAM_LEADER_QMS` | Same as Director for QMS track |
| `DEPARTMENTAL_STAFF` | Submit evidence and responses for assigned recommendations |
| `ADMIN` | User management, role assignment, backup, all of the above |

---

## Key Pages

| Page | Route | Description |
|---|---|---|
| Login | `/` | JWT authentication with remember-me |
| Forgot Password | `/forgot-password` | OTP-based email reset flow |
| Homepage | `/home` | Stat cards, audit overview chart, info section |
| Dashboard | `/dashboard` | Analytics — KPI cards, charts, department matrix |
| Reports | `/reports` | Search, filter, paginate, export recommendations |
| New Entry | `/audit-entry` | Create or bulk-upload recommendations |
| Saved Drafts | `/audit/drafts` | Manage DRAFT-status recommendations |
| Validation Queue | `/audit/validation` | Validate department evidence submissions |
| Director Review | `/director-review` | Dispatch and review recommendations |
| Submit Evidence | `/department/evidence` | Department focal persons upload supporting docs |
| User Management | `/user-management` | Admin: create users, approve signups |
| Backup | `/backup-management` | Admin: trigger and download database backups |
| Settings | `/settings` | Profile info, password change, light/dark theme |

---

## Export & Reports

From the **Reports** page, authenticated users can export the current filtered view:

- **PDF** — branded with Rwanda Revenue Authority header, ARTS sub-title, generation date, and a full data table
- **Excel** — same data in `.xlsx` format with styled header rows

Both formats are generated server-side by `ReportExportService.java`.

---

## Screenshots

> Add screenshots of the login page, homepage, dashboard, and reports page here.

---

## License

This project was built as a final-year academic project at AUCA (Adventist University of Central Africa) for Rwanda Revenue Authority's Internal Audit Unit.
