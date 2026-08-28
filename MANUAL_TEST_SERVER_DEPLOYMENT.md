# Manual Test Server Deployment Guide

## Prerequisites
- Java 17+ (JRE or JDK)
- Node.js 18+ and npm 9+
- PostgreSQL 14+ running and accessible
- Nginx (or another reverse proxy)
- SSH / file transfer access to the test server

---

## 1. Database Setup

```bash
# Create the database (if it doesn't exist)
psql -h DB_HOST -U postgres -c "CREATE DATABASE auditdb;"
```

For a **fresh empty database**, Flyway V001 creates the full schema on first startup.

For an **existing database** that already has all tables, you must baseline Flyway:

```bash
# Option A: Let Flyway baseline on first startup (application-test-server.properties
# sets spring.flyway.baseline-on-migrate=true with baseline-version=0).
# Flyway will detect existing tables and skip V001 if the flyway_schema_history
# table already has V001 recorded.

# Option B: Manually insert the baseline record
psql -h DB_HOST -U postgres -d auditdb -c "
  CREATE TABLE IF NOT EXISTS flyway_schema_history (
    installed_rank INTEGER NOT NULL,
    version VARCHAR(50),
    description VARCHAR(200) NOT NULL,
    type VARCHAR(20) NOT NULL,
    checksum INTEGER,
    installed_by VARCHAR(100) NOT NULL,
    installed_on TIMESTAMP NOT NULL DEFAULT NOW(),
    execution_time INTEGER NOT NULL,
    success BOOLEAN NOT NULL
  );
  ALTER TABLE flyway_schema_history ADD PRIMARY KEY (installed_rank);
  INSERT INTO flyway_schema_history
    (installed_rank, version, description, type, checksum, installed_by, execution_time, success)
  VALUES
    (1, '0', 'baseline', 'BASELINE', 0, 'postgres', 0, true);
"
```

---

## 2. Backend Deployment

### 2.1 Build the JAR

From the `audit-backend/audit/` directory:

```bash
./mvnw clean package -DskipTests
# Output: target/audit-0.0.1-SNAPSHOT.jar
```

### 2.2 Prepare Environment

```bash
# On the server
mkdir -p /opt/arts/backend
cp deployment/backend-test-server.env.example /opt/arts/backend/.env
# Edit .env with real values — NEVER commit this file
nano /opt/arts/backend/.env
```

Required environment variables in `.env`:
| Variable | Description |
|----------|-------------|
| `DB_URL` | PostgreSQL JDBC URL |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `JWT_SECRET` | 256-bit base64 key (`openssl rand -base64 32`) |
| `CORS_ALLOWED_ORIGINS` | Frontend URL (e.g. `http://SERVER_IP`) |
| `ADMIN_EMAIL` | First admin email |
| `ADMIN_PASSWORD` | First admin password (strong) |
| `MAIL_USERNAME` | Brevo SMTP username (or leave `MAIL_ENABLED=false`) |
| `MAIL_PASSWORD` | Brevo SMTP password |

### 2.3 Run the Backend

```bash
# First-time bootstrap (creates admin account):
export $(cat /opt/arts/backend/.env | xargs)
java -jar /opt/arts/backend/audit-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=test-server,admin-bootstrap

# Subsequent starts (admin already exists):
export $(cat /opt/arts/backend/.env | xargs)
java -jar /opt/arts/backend/audit-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=test-server
```

The backend listens on **port 8081**.

---

## 3. Frontend Deployment

### 3.1 Build

```bash
cd audit-frontend

# The bundle uses relative /api URLs. Nginx supplies the backend routing.
npm ci
npm run build
# Output: build/ directory
```

### 3.2 Deploy

```bash
# Copy build output to server
scp -r audit-frontend/build/ user@SERVER:/opt/arts/frontend/build/
```

---

## 4. Nginx Configuration

```bash
# Copy nginx config
sudo cp deployment/nginx-test-server.conf /etc/nginx/conf.d/arts.conf

# Edit server_name and root path as needed
sudo nano /etc/nginx/conf.d/arts.conf

# Test and reload
sudo nginx -t && sudo systemctl reload nginx
```

Open the frontend through Nginx (for example `http://SERVER_IP`), not by
opening files from the `build/` directory directly. Nginx must own both the SPA
route and `/api/` proxy for login and authenticated requests to work.

---

## 5. Admin Bootstrap

The admin account is created automatically on **first startup only** when:
1. The `admin-bootstrap` profile is active
2. `ADMIN_EMAIL` and `ADMIN_PASSWORD` are both set
3. No ADMIN user exists in the database

To bootstrap:
```bash
java -jar audit.jar --spring.profiles.active=test-server,admin-bootstrap
```

To re-run bootstrap after the first time, you must manually create the admin or update the database — the code is idempotent and will skip if an ADMIN already exists.

---

## 6. Flyway Migration Notes

- **First migration:** `V001__baseline_complete_schema.sql` — creates all 15 tables, indexes, and constraints
- **Schema ownership:** Flyway manages schema from this point forward
- **ddl-auto:** Set to `validate` in test-server profile — Hibernate validates but never modifies schema
- **Java DDL runners** (`EvidenceStandaloneSchemaRunner`, `DbIndexesRunner`) are retained for backward compatibility but are now redundant — V001 already includes their DDL. They use `IF NOT EXISTS` and `DROP NOT NULL` so they won't fail on an already-correct schema.

### If the database already exists before V001 runs:
```bash
# Baseline the existing schema so Flyway doesn't try to re-apply V001
psql -h DB_HOST -U postgres -d auditdb -c "
  CREATE TABLE IF NOT EXISTS flyway_schema_history (
    installed_rank INTEGER NOT NULL,
    version VARCHAR(50),
    description VARCHAR(200) NOT NULL,
    type VARCHAR(20) NOT NULL,
    checksum INTEGER,
    installed_by VARCHAR(100) NOT NULL,
    installed_on TIMESTAMP NOT NULL DEFAULT NOW(),
    execution_time INTEGER NOT NULL,
    success BOOLEAN NOT NULL
  );
  ALTER TABLE flyway_schema_history ADD PRIMARY KEY (installed_rank);
  INSERT INTO flyway_schema_history
    (installed_rank, version, description, type, checksum, installed_by, execution_time, success)
  VALUES
    (1, '0', 'baseline', 'BASELINE', 0, 'postgres', 0, true);
"
```

---

## 7. Credentials to Rotate

After deploying with the `.env` file, these credentials should be rotated (they may be in git history):
- JWT secret key
- Database password
- Admin account password
- Brevo SMTP credentials (if previously committed)

---

## 8. File Changes Summary

### Files Created
| File | Purpose |
|------|---------|
| `audit-backend/.../application-test-server.properties` | Test-server Spring profile config |
| `audit-backend/.../db/migration/V001__baseline_complete_schema.sql` | Complete schema baseline |
| `deployment/backend-test-server.env.example` | Backend environment variables template |
| `deployment/frontend-test-server.env.example` | Frontend build-time env template |
| `deployment/nginx-test-server.conf` | Nginx reverse proxy config |

### Files Modified
| File | Change |
|------|--------|
| `audit-backend/.../pom.xml` | Added Flyway dependency |
| `audit-backend/.../SecurityConfig.java` | CORS: wildcard `*` → configurable origin from `cors.allowed-origins` |
| `audit-backend/.../AdminBootstrapInitializer.java` | Requires `admin-bootstrap` profile; no fallback password |
| `audit-backend/.../application.properties.template` | Replaced hardcoded secrets with `${ENV_VAR}` placeholders; port → 8081 |
| `audit-frontend/src/services/api.js` | Uses `REACT_APP_API_BASE_URL` with localhost fallback |
| `.gitignore` | Added deployment env files |

### Files Deleted (18 SQL + 3 logs + 2 Docker)
| File | Reason |
|------|--------|
| `create_admin.sql` | Hardcoded BCrypt hash, deprecated role |
| `create_admin_final.sql` | Hardcoded BCrypt hash, deprecated role |
| `create_first_admin.sql` | Hardcoded BCrypt hash, deprecated role |
| `manual_admin_creation.sql` | Hardcoded BCrypt hash, deprecated role |
| `reset_password.sql` | Hardcoded BCrypt hashes |
| `change_user_password.sql` | Password change pattern with placeholder credentials |
| `create_qms_team_leader.sql` | Password creation with placeholder credentials |
| `check_existing_user.sql` | Data query, leak risk |
| `check_users.sql` | Binary file, not useful |
| `insert_test_evidence.sql` | Test data |
| `cleanup_users.sql` | Destructive mass-delete script |
| `create_department_responses_table.sql` | Superseded by V001 |
| `add_new_fields.sql` | Superseded by V001 |
| `add_signup_notification_types.sql` | Superseded by V001 |
| `fix_role_column.sql` | Legacy migration with old role names |
| `update_notifications_type_constraint.sql` | Superseded |
| `postgresql-evidence-standalone-nullable.sql` | Superseded by V001 |
| `migrate-workflow-status-sent-to-director.sql` | Already applied |
| `backend.log`, `backend3.log`, `frontend.log` | Runtime logs |
| `docker-compose.yml` | Docker-specific, stale, had hardcoded JWT fallback |
| `.env.example` (root) | Docker-specific, replaced by deployment/ examples |
