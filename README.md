<<<<<<< HEAD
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
| Backend | Spring Boot 3.2.0, Java 17 |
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
│       ├── src/main/java/rra/gov/rw/audit/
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
| Java (JDK) | 17+ |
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

3. Schema is managed by **Flyway** (`src/main/resources/db/migration`). On a fresh
   empty database all migrations run; an existing pre-Flyway database is adopted
   via `spring.flyway.baseline-on-migrate=true` without touching your data.

### Credentials

Never put real credentials inside tracked files like `application.properties`.
They are resolved from environment variables, or from the gitignored
`audit-backend/audit/local-secrets.properties` for local runs:

```properties
DB_PASSWORD=...
JWT_SECRET=...          # generate: openssl rand -base64 48
ADMIN_EMAIL=admin@rra.gov.rw
ADMIN_PASSWORD=...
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

The backend starts on **http://localhost:8081**.

---

### Frontend

```bash
cd audit-frontend
npm install
npm start
```

The frontend starts on **http://localhost:3000** and always calls relative
`/api` URLs. During `npm start`, Create React App proxies those requests to the
backend at **http://localhost:8081**. Start the backend first, then restart the
frontend after changing `package.json` or proxy settings.

In a server deployment, keep the same relative `/api` URL. Nginx serves the
React build and proxies `/api/` to Spring Boot, so no server IP is baked into
the JavaScript bundle. See [MANUAL_TEST_SERVER_DEPLOYMENT.md](MANUAL_TEST_SERVER_DEPLOYMENT.md).

| Runtime | Browser URL | `/api` destination |
|---|---|---|
| Local development | `http://localhost:3000` | CRA proxy → `http://localhost:8081` |
| Manual test server | Server hostname/IP | Nginx → `http://127.0.0.1:8081` |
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

This project was built as a final-year academic project at AUCA (Adventist University of Central Africa) for Rwanda Revenue Authority's Internal Audit Unit.
=======
# ARTS_Audit_Recommendation_Tracking_System



## Getting started

To make it easy for you to get started with GitLab, here's a list of recommended next steps.

Already a pro? Just edit this README.md and make it your own. Want to make it easy? [Use the template at the bottom](#editing-this-readme)!

## Add your files

- [ ] [Create](https://docs.gitlab.com/ee/user/project/repository/web_editor.html#create-a-file) or [upload](https://docs.gitlab.com/ee/user/project/repository/web_editor.html#upload-a-file) files
- [ ] [Add files using the command line](https://docs.gitlab.com/ee/gitlab-basics/add-file.html#add-a-file-using-the-command-line) or push an existing Git repository with the following command:

```
cd existing_repo
git remote add origin https://rracodelab.revenue.local/was-internal-projects/arts_audit_recommendation_tracking_system.git
git branch -M main
git push -uf origin main
```

## Integrate with your tools

- [ ] [Set up project integrations](https://rracodelab.revenue.local/was-internal-projects/arts_audit_recommendation_tracking_system/-/settings/integrations)

## Collaborate with your team

- [ ] [Invite team members and collaborators](https://docs.gitlab.com/ee/user/project/members/)
- [ ] [Create a new merge request](https://docs.gitlab.com/ee/user/project/merge_requests/creating_merge_requests.html)
- [ ] [Automatically close issues from merge requests](https://docs.gitlab.com/ee/user/project/issues/managing_issues.html#closing-issues-automatically)
- [ ] [Enable merge request approvals](https://docs.gitlab.com/ee/user/project/merge_requests/approvals/)
- [ ] [Set auto-merge](https://docs.gitlab.com/ee/user/project/merge_requests/merge_when_pipeline_succeeds.html)

## Test and Deploy

Use the built-in continuous integration in GitLab.

- [ ] [Get started with GitLab CI/CD](https://docs.gitlab.com/ee/ci/quick_start/index.html)
- [ ] [Analyze your code for known vulnerabilities with Static Application Security Testing(SAST)](https://docs.gitlab.com/ee/user/application_security/sast/)
- [ ] [Deploy to Kubernetes, Amazon EC2, or Amazon ECS using Auto Deploy](https://docs.gitlab.com/ee/topics/autodevops/requirements.html)
- [ ] [Use pull-based deployments for improved Kubernetes management](https://docs.gitlab.com/ee/user/clusters/agent/)
- [ ] [Set up protected environments](https://docs.gitlab.com/ee/ci/environments/protected_environments.html)

***

# Editing this README

When you're ready to make this README your own, just edit this file and use the handy template below (or feel free to structure it however you want - this is just a starting point!). Thank you to [makeareadme.com](https://www.makeareadme.com/) for this template.

## Suggestions for a good README
Every project is different, so consider which of these sections apply to yours. The sections used in the template are suggestions for most open source projects. Also keep in mind that while a README can be too long and detailed, too long is better than too short. If you think your README is too long, consider utilizing another form of documentation rather than cutting out information.

## Name
Choose a self-explaining name for your project.

## Description
Let people know what your project can do specifically. Provide context and add a link to any reference visitors might be unfamiliar with. A list of Features or a Background subsection can also be added here. If there are alternatives to your project, this is a good place to list differentiating factors.

## Badges
On some READMEs, you may see small images that convey metadata, such as whether or not all the tests are passing for the project. You can use Shields to add some to your README. Many services also have instructions for adding a badge.

## Visuals
Depending on what you are making, it can be a good idea to include screenshots or even a video (you'll frequently see GIFs rather than actual videos). Tools like ttygif can help, but check out Asciinema for a more sophisticated method.

## Installation
Within a particular ecosystem, there may be a common way of installing things, such as using Yarn, NuGet, or Homebrew. However, consider the possibility that whoever is reading your README is a novice and would like more guidance. Listing specific steps helps remove ambiguity and gets people to using your project as quickly as possible. If it only runs in a specific context like a particular programming language version or operating system or has dependencies that have to be installed manually, also add a Requirements subsection.

## Usage
Use examples liberally, and show the expected output if you can. It's helpful to have inline the smallest example of usage that you can demonstrate, while providing links to more sophisticated examples if they are too long to reasonably include in the README.

## Support
Tell people where they can go to for help. It can be any combination of an issue tracker, a chat room, an email address, etc.

## Roadmap
If you have ideas for releases in the future, it is a good idea to list them in the README.

## Contributing
State if you are open to contributions and what your requirements are for accepting them.

For people who want to make changes to your project, it's helpful to have some documentation on how to get started. Perhaps there is a script that they should run or some environment variables that they need to set. Make these steps explicit. These instructions could also be useful to your future self.

You can also document commands to lint the code or run tests. These steps help to ensure high code quality and reduce the likelihood that the changes inadvertently break something. Having instructions for running tests is especially helpful if it requires external setup, such as starting a Selenium server for testing in a browser.

## Authors and acknowledgment
Show your appreciation to those who have contributed to the project.

## License
For open source projects, say how it is licensed.

## Project status
If you have run out of energy or time for your project, put a note at the top of the README saying that development has slowed down or stopped completely. Someone may choose to fork your project or volunteer to step in as a maintainer or owner, allowing your project to keep going. You can also make an explicit request for maintainers.
>>>>>>> c46407c24a059104f3bb03be024cdcab02f792bd
