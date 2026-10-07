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
  - [Microservices](#microservices)
  - [Frontend](#frontend)
  - [User Accounts](#user-accounts)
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
| Backend | Spring Boot microservices, Java 21 |
| Database | PostgreSQL 17+ (service databases) |
| Auth | Spring Security + JWT (stateless) |
| Service discovery | Eureka |
| API routing | Spring Cloud Gateway |

---

## Project Structure

```
audit_tracking_system/
├── audit-frontend/              # React 19 + Router v6 (port 3000, proxy → :8085)
│   ├── src/components/          # Home, Dashboard, Reports, DirectorReview, Evidence, UserMgmt, Backup
│   ├── src/services/api.js      # /api client (auth, audit, evidence, reports, notifications, backups)
│   └── src/utils/               # roleUtils, departments, implementationStatus, workflow, stats
├── microservices/               # Spring Boot / Java 17, Spring Boot 3.2, Cloud 2023.0.0
│   ├── eureka-server/           # :8761 service registry
│   ├── api-gateway/             # :8085 routes + CORS + CorrelationIdGlobalFilter
│   ├── auth-service/            # :8081 login/signup/OTP, users, dept-auditors, ia-delegations
│   ├── audit-service/           # :8083 recommendations, workflow, comments, meetings, reminders
│   ├── evidence-service/        # :8084 evidence + supporting-files
│   ├── notification-service/    # :8086 in-app + email (Brevo SMTP)
│   ├── report-service/          # :8087 reports export (XLSX/PDF/CSV) + /dashboard rewrite
│   ├── ops-service/             # :8088 backups/restore, health, ops
│   └── scripts/                 # start-all/stop-all/run-service/test-all PowerShell helpers
├── audit-backend/               # LEGACY monolith — KEEP until microservices parity proven, then DELETE
├── deployment/                  # nginx-test-server.conf, *.env.example, runbooks
├── monitoring/ + docker-compose.monitoring.yml  # Prometheus + Grafana overlay
├── performance/k6/load-test.js  # smoke|load|stress|soak profiles (via gateway :8085/api)
├── docker-compose.yml           # 6x Postgres 17 + 8 services (DB_PASSWORD, JWT_SECRET required)
└── .env.example                 # root secrets template (copy to .env, gitignored)
```

> Monolith removal is deferred to the END of the finish plan (after E2E parity proven).

---

## Getting Started

### Prerequisites

| Tool | Version |
|---|---|
| Java (JDK) | 17+ |
| Maven | 3.9+ (or use `./mvnw` wrapper) |
| Node.js | 18+ |
| npm | 9+ |
| PostgreSQL | 14+ |

---

### Credentials

Never put real credentials inside tracked files like `application.properties`.
They are resolved from environment variables in the root `.env` file for local
Docker Compose runs:

```properties
DB_PASSWORD=...
JWT_SECRET=...          # generate: openssl rand -base64 48
ADMIN_EMAIL=admin@rra.gov.rw
ADMIN_PASSWORD=...
```

---

### Microservices

```bash
docker compose up -d --build
```

The API gateway is available on **http://localhost:8085**.

---

### Frontend

```bash
cd audit-frontend
npm install
npm start
```

The frontend starts on **http://localhost:3000** and calls relative `/api`
URLs. Configure its development proxy to the API gateway at **http://localhost:8085**.

In a server deployment, keep the same relative `/api` URL. Nginx serves the
React build and proxies `/api/` to Spring Boot, so no server IP is baked into
the JavaScript bundle. See [MANUAL_TEST_SERVER_DEPLOYMENT.md](MANUAL_TEST_SERVER_DEPLOYMENT.md).

| Runtime | Browser URL | `/api` destination |
|---|---|---|
| Local development | `http://localhost:3000` | CRA proxy → `http://localhost:8085` |
| Manual test server | Server hostname/IP | Nginx → `http://127.0.0.1:8085` |
| Frontend Docker image | Published container port | Nginx → `BACKEND_UPSTREAM` |

---

## User Accounts

There are **no pre-seeded demo users**. Accounts are created in one of two ways:

1. **First ADMIN** — on startup the app bootstraps a single ADMIN account from
   environment variables (`ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_USER_ID`) if
   no ADMIN exists yet. The password is never logged and never written to
   source control.
2. **Everyone else** — sign up via `/api/auth/signup` (departmental staff) or
   have a DIRECTOR_IA / TEAM_LEADER_QMS create accounts through the User
   Management page.

> Never commit real email addresses, passwords, or API keys to documentation,
> configuration, or tests.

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




