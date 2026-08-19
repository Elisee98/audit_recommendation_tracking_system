# Audit Recommendation Tracking System (ARTS)

## Progress Report — Work Completed to 13 August 2026

### 1. Executive summary

The Audit Recommendation Tracking System is now a working full-stack application for managing the RRA audit-recommendation lifecycle. The project includes a Spring Boot/PostgreSQL backend and a React frontend, with authentication, role-based access, recommendation workflows, evidence handling, dashboards, reporting, notifications, meetings, user administration, and backup support.

The latest completed work strengthens access control and evidence resubmission, adds audit-monitoring and Action views, improves the reporting/navigation interface, and introduces safer administrator provisioning. Work currently in progress is replacing the old temporary-password recovery process with an OTP verification flow and moving some report exports from server-side progress-summary generation to frontend matrix exports.

Current Git position:

- Branch: `elisee`
- Latest committed revision: `b0d0487` (`Update Action.js layout`)
- Repository history: 125 commits, including merged/duplicated branch history
- Working tree: 10 modified files not yet committed

### 2. Main functionality delivered

#### Core audit workflow

- Create audit recommendations and save drafts.
- Dispatch recommendations to responsible departments.
- Allow departmental staff to submit responses and supporting evidence.
- Allow auditors to validate, return, or close submitted recommendations.
- Support evidence resubmission after an auditor returns an item.
- Preserve the history of recommendations and users through soft deletion.
- Maintain comments, change logs, return reasons, and workflow timestamps.

#### Roles and access control

- JWT-based, stateless authentication.
- Role-specific pages and actions for Internal Audit, Director IA, QMS Auditor, QMS Team Leader, departmental staff, Commissioner General, and administrators.
- Separation of Internal Audit/External Audit and QMS data scopes.
- Central permission and role/department policy utilities.
- Protected frontend routes and restricted navigation options.
- Improved controls for evidence access, backup access, monitoring, user management, and administrative functions.

#### Evidence and monitoring

- Evidence upload and tracking by department.
- Auditor validation queue and sent-evidence views.
- Return-to-department loop with a required return reason.
- Evidence history, sorting, and pagination.
- Department and auditor monitoring pages.
- Recommendation-detail and reassignment improvements.

#### Dashboard, reports, and exports

- KPI dashboard cards and audit-progress visualisations.
- Department progress matrix and role/track-scoped statistics.
- Search, filtering, sorting, and pagination on reports.
- Branded Excel and PDF recommendation exports.
- Progress Summary page and exports were added previously.
- A newer Action view and client-side matrix export utilities have now been added.

#### Notifications and meetings

- In-app notifications for workflow events.
- SMTP email templates and delivery support.
- Meeting requests, inbox, acceptance, and proposed-new-time workflows.
- Notification of meeting-status changes.
- User-controlled login OTP preference.

#### Administration and operations

- User creation, signup approval, role assignment, password reset, and deactivation.
- Idempotent first-admin bootstrap when no administrator exists.
- Database backup management and retention configuration.
- Docker, monitoring, performance, and CI configuration.
- H2 test profile so automated tests do not require a running PostgreSQL server.

### 3. Most recent completed work

#### 12 August 2026

- Added secure first-administrator provisioning and removed reliance on hard-coded seeded users.
- Improved audit and department monitoring.
- Fixed the evidence-resubmission workflow.
- Tightened user access controls and centralized permission checks.
- Added or updated automated tests for permissions, department responses, user management, workflow policy, and role/department policy.

#### 13 August 2026

- Added and integrated Action views in the frontend.
- Added shared department context and matrix-export utilities.
- Updated Dashboard, Reports, Navbar, Progress Summary, and application routes.
- Refined the layout of `Action.js`.
- Restricted the Action navigation item to management roles in the current working changes.

### 4. Work currently in progress (not committed)

There are 10 modified files containing 130 additions and 553 deletions.

#### OTP password recovery conversion

- The forgot-password endpoint now returns a generic response to prevent account enumeration.
- Requesting recovery no longer immediately changes the user's password.
- A six-digit OTP is sent to an existing user's email.
- The reset request DTO now accepts an `otp` value.
- The backend verifies the OTP for unauthenticated resets.
- An authenticated user resetting their own password can bypass OTP verification.
- The forgot-password UI now has email and verification-code steps.

This flow is not yet complete end-to-end:

- `Login.js` still passes `onTempPasswordReceived`, while `ForgotPassword.js` now expects `onOtpReceived`.
- `PasswordReset.js` and `Settings.js` still call the previous three-argument reset API, while the API service now expects four arguments: email, OTP, new password, and confirmation.
- The reset screen must retain and forward the verified OTP.
- Dedicated automated tests for OTP recovery still need to be added.

#### Reporting changes

- The old backend Progress Summary Excel/PDF endpoints and their service implementation are being removed.
- The matching API client methods are being removed.
- The Reports page now prepares department/person matrix data and client-side Excel/PDF export handlers.
- Several matrix UI values and handlers are currently unused, indicating that the controls are not fully connected to the visible report interface yet.

#### Navigation and page cleanup

- The Action navigation entry is restricted to management roles.
- Invalid/duplicated SVG and label fragments are being removed from monitoring navigation.
- The application HTML metadata has been adjusted.

### 5. Current backend configuration

The active configuration in `application.properties` is:

| Area | Current setting |
|---|---|
| Spring profile | `dev` |
| Backend port | `8081` |
| Database | PostgreSQL `auditdb` on `localhost:5432` |
| Schema handling | Hibernate `ddl-auto=update` |
| SQL logging | Enabled and formatted |
| Connection pool | Maximum 5 connections; 20-second connection timeout |
| Email provider | Brevo SMTP on port 587 with STARTTLS |
| Email delivery | Disabled by default (`app.mail.enabled=false`) |
| Upload limit | 50 MB per file; 55 MB per request |
| JWT lifetime | 86,400 seconds (24 hours) |
| Allowed origins | `http://localhost:3000`, `http://localhost:3001` |
| Backups | Daily at 02:00; retain for 30 days |
| PostgreSQL tools | `C:/Program Files/PostgreSQL/18/bin` |

Configuration observations:

- The frontend API URL correctly targets port `8081`, but the README still says the backend starts on port `8080`.
- Database password, SMTP credentials, mail sender, JWT secret, and admin bootstrap values support environment-variable overrides.
- Development fallback values exist for the database password, JWT secret, and initial admin credentials. Production deployment must provide strong environment-specific values rather than use these defaults.
- `spring.jpa.show-sql=true` is useful during development but should normally be disabled in production.
- Email recovery will only work when SMTP environment variables are present and `APP_MAIL_ENABLED=true`.
- The configuration comment before `app.mail.enabled` contains an encoding artifact and should be saved as clean UTF-8 text.

### 6. Verification performed on 13 August 2026

#### Backend

- Command: `mvn test`
- Result: **BUILD SUCCESS**
- Tests: 59 run, 0 failures, 0 errors, 2 skipped
- The skipped tests are the dedicated Excel and PDF report-export tests.

#### Frontend

- Command: `npm run build`
- Result: **Production build completed successfully with warnings**
- Main warnings concern unused variables/functions and two missing React Hook dependencies.
- The largest group of new warnings is in `Reports.js`, where the matrix-export state and handlers are prepared but not yet rendered or used.

Build success confirms compilation, but it does not resolve the runtime OTP callback/signature mismatch described above.

### 7. Recommended next steps

1. Finish wiring the OTP value through `Login`, `ForgotPassword`, and `PasswordReset`, and update the Settings password-change call.
2. Add backend and frontend tests for requesting, expiring, rejecting, and successfully using a password-reset OTP.
3. Complete the matrix export controls in Reports, or remove unused state and handlers if the Action page is the intended replacement.
4. Confirm that removing the server-side Progress Summary exports is intentional and that no route or page still depends on them.
5. Run a manual role-by-role smoke test for Login, Reports, Action, monitoring, evidence resubmission, and password recovery.
6. Resolve frontend lint warnings, especially missing Hook dependencies.
7. Align the README backend port with `8081` and document the required production environment variables.
8. Replace every development fallback secret for deployment, enable SMTP only after verification, and disable verbose SQL logging in production.

### 8. Overall status

The system's principal audit-management workflow is implemented and the current codebase builds successfully. Recent security, monitoring, resubmission, and Action/reporting work substantially expands the application. The immediate priority is to finish and test the uncommitted OTP recovery integration, then complete or simplify the new matrix-export interface before committing the current work.
