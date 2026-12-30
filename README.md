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
| Frontend | React 19, React Router v6, Create React App |
| Backend | Spring Boot 3.2 microservices, Java 21 |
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
├── microservices/               # Spring Boot 3.2 / Java 21, Spring Cloud 2023.0.0
│   ├── eureka-server/           # :8761 service registry
│   ├── api-gateway/             # :8085 routes + CORS + CorrelationIdGlobalFilter
│   ├── auth-service/            # :8082 login/signup/OTP, users, dept-auditors, ia-delegations
│   ├── audit-service/           # :8083 recommendations, workflow, comments, meetings, reminders
│   ├── evidence-service/        # :8084 evidence + supporting-files
│   ├── notification-service/    # :8086 in-app + email (Brevo SMTP)
│   ├── report-service/          # :8087 reports export (XLSX/PDF/CSV) + /dashboard rewrite
│   ├── ops-service/             # :8088 backups/restore, health, ops
│   └── scripts/                 # start-all/stop-all/run-service/test-all PowerShell helpers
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
| Java (JDK) | 21+ |
| Maven | 3.9+ (installed as `mvn` on PATH) |
| Node.js | 18+ |
| npm | 9+ |
| PostgreSQL | 17+ (local server; Docker is optional) |

---

### Credentials

Never commit credentials. Docker Compose reads secrets from the root `.env`.
Native local service runs read environment variables or each service's ignored
`src/main/resources/application-local.properties`; the root `.env` is not
automatically loaded by every service.

For Docker Compose, `.env.example` lists the expected environment variable names.
For native service runs, configure those values in the current PowerShell
environment or in each service's ignored local profile file.

---

### Native local backend (no Docker)

Install JDK 21 and Maven 3.9+, set `JAVA_HOME` to the JDK 21 directory, and
confirm `java -version` and `mvn -version` both show Java 21. Start a local
PostgreSQL server and create six databases owned by the `arts_app` user:
`auth_db`, `audit_recommendation_db`, `evidence_db`, `notification_db`,
`report_db`, and `ops_db`. Configure database credentials and the shared JWT
secret in environment variables or the ignored local profile properties. Never
commit those secrets.

Install the shared module once before starting services individually:

```powershell
mvn -f microservices\rra-common\pom.xml install
```

Start Eureka in its own PowerShell window:

```powershell
cd microservices\eureka-server
mvn spring-boot:run
```

For each application service, activate the local profile and point Spring to
the ignored local configuration file in that PowerShell window, then run the
Maven command. For example:

```powershell
$env:SPRING_PROFILES_ACTIVE = "local"
cd microservices\auth-service
$env:SPRING_CONFIG_ADDITIONAL_LOCATION = "file:$((Resolve-Path .\src\main\resources\application-local.properties).Path.Replace('\', '/'))"
mvn spring-boot:run
```

Repeat for `audit-service`, `evidence-service`, `notification-service`,
`report-service`, and `ops-service`. Start `api-gateway` after those services:

```powershell
cd microservices\api-gateway
mvn spring-boot:run
```

The gateway is at **http://localhost:8085**, Eureka is at
**http://localhost:8761**, and auth listens on **8082**.
<<<<<<< HEAD

To start all backend services from one PowerShell window, use the development
launcher. It installs `rra-common`, starts Eureka and waits for its health
endpoint, then launches the application services and gateway with Maven:

```powershell
.\microservices\scripts\run-all-dev.ps1
```

If port 8085 is already occupied on your machine, choose a free gateway port
with `-GatewayPort` (for example, `-GatewayPort 8089`) and set
`REACT_APP_API_BASE_URL` in the frontend development environment to
`http://localhost:8089`.

Each service writes `*.dev.out.log` and `*.dev.err.log` files in its directory.
Stop the backend Java processes with:

```powershell
.\microservices\scripts\stop-all.ps1
```

Docker Compose remains available as an optional full-stack runtime:

```powershell
docker compose up -d --build
```

---

### Frontend

```bash
cd audit-frontend
npm install
npm start
```

The frontend starts on **http://localhost:3000** and calls relative `/api`
URLs. Configure its development proxy to the API gateway at **http://localhost:8085**.
This starts the frontend only; start the local backend services separately.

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

There are no pre-seeded demo users. On a fresh auth database, the auth service
creates one ADMIN account only when both `APP_SEED_ADMIN_EMAIL` and
`APP_SEED_ADMIN_PASSWORD` are configured. Other accounts are created through
signup approval or User Management.

Authenticated browser sessions log out after four minutes without pointer,
keyboard, touch, or scroll activity. Activity is shared across open tabs. The
backend JWT still expires after 24 hours; this browser idle timeout does not
shorten token validity at the server.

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
=======

To start all backend services from one PowerShell window, use the development
launcher. It installs `rra-common`, starts Eureka and waits for its health
endpoint, then launches the application services and gateway with Maven:

```powershell
.\microservices\scripts\run-all-dev.ps1
```

If port 8085 is already occupied on your machine, choose a free gateway port
with `-GatewayPort` (for example, `-GatewayPort 8089`) and set
`REACT_APP_API_BASE_URL` in the frontend development environment to
`http://localhost:8089`.

Each service writes `*.dev.out.log` and `*.dev.err.log` files in its directory.
Stop the backend Java processes with:

```powershell
.\microservices\scripts\stop-all.ps1
```

Docker Compose remains available as an optional full-stack runtime:

```powershell
docker compose up -d --build
```

---

### Frontend

```bash
cd audit-frontend
npm install
npm start
```

The frontend starts on **http://localhost:3000** and calls relative `/api`
URLs. Configure its development proxy to the API gateway at **http://localhost:8085**.
This starts the frontend only; start the local backend services separately.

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

There are no pre-seeded demo users. On a fresh auth database, the auth service
creates one ADMIN account only when both `APP_SEED_ADMIN_EMAIL` and
`APP_SEED_ADMIN_PASSWORD` are configured. Other accounts are created through
signup approval or User Management.

Authenticated browser sessions log out after four minutes without pointer,
keyboard, touch, or scroll activity. Activity is shared across open tabs. The
backend JWT still expires after 24 hours; this browser idle timeout does not
shorten token validity at the server.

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




>>>>>>> github/main
