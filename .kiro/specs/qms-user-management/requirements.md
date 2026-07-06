# Requirements Document

## Introduction

This document defines the requirements for the **QMS User Management** feature of the Audit Recommendation Tracking System (ARTS). The feature introduces two new user lifecycle workflows and a User ID input constraint:

1. **Direct user creation**: A Director of Internal Audit (`DIRECTOR_IA`) or Team Leader QMS (`TEAM_LEADER_QMS`) can create new user accounts directly from the User Management screen without requiring the user to self-register.
2. **Signup approval workflow**: When a person self-registers via the public signup form requesting the `QMS_AUDITOR` or `INTERNAL_AUDITOR` role, the appropriate Director/Team Leader receives an in-app notification and email so they can approve or reject the account before it becomes active.
3. **User ID format enforcement**: The User ID field on the signup and user creation forms must only accept alphanumeric characters, underscores, and hyphens — enforced on both the frontend and backend.

---

## Glossary

- **ARTS**: Audit Recommendation Tracking System — the application being extended.
- **DIRECTOR_IA**: Role for the Director of Internal Audit; can manage users and approve/reject auditor signup requests for Internal Auditor roles.
- **TEAM_LEADER_QMS**: Role for the Team Leader of Quality Management Systems; can manage users and approve/reject auditor signup requests for QMS Auditor roles.
- **QMS_AUDITOR**: Role for a Quality Management Systems Auditor; requires director approval before account creation.
- **INTERNAL_AUDITOR**: Role for an Internal Auditor; requires director approval before account creation.
- **DEPARTMENTAL_STAFF**: Default role assigned to users who self-register without requesting an auditor role.
- **SignupRequest**: A pending account application submitted by an applicant who requested an auditor role; stored in the `signup_requests` table.
- **System**: The ARTS backend (Spring Boot) and frontend (React) taken together.
- **Backend**: The Spring Boot API server.
- **Frontend**: The React web application.
- **AuthService**: The backend service responsible for user authentication and signup routing.
- **UserManagementService**: The backend service responsible for user CRUD and signup request lifecycle management.
- **NotificationService**: The backend service responsible for creating in-app notifications and dispatching email notifications.
- **AdministrativeChangeLog**: The audit log entity that records administrative actions (create, approve, reject).
- **UserManagementController**: The REST controller exposing user management and signup-request endpoints.
- **UserID_Validator**: The combined frontend input validation and backend `@Pattern` constraint applied to all `userId` fields.

---

## Requirements

### Requirement 1: Direct User Creation by Director or Team Leader

**User Story:** As a Director of Internal Audit or Team Leader QMS, I want to create new user accounts directly from the User Management screen, so that I can on-board team members without requiring them to self-register.

#### Acceptance Criteria

1. WHEN a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role submits a valid Create User form, THE `UserManagementService` SHALL create a new user account with the specified role, email, phone, department, and hashed password and return a `201 Created` response.
2. THE `UserManagementController` SHALL restrict the `POST /api/users` endpoint so that only users with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role can access it.
3. IF a user without `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls `POST /api/users`, THEN THE `UserManagementController` SHALL return HTTP 403 with the message "Only Directors and Team Leaders can manage users".
4. WHEN a Director or Team Leader submits a Create User form with a `userId` or email that already exists in the `users` table, THE `UserManagementService` SHALL return HTTP 400 with a descriptive uniqueness error message.
5. WHEN a Director or Team Leader successfully creates a user, THE `UserManagementService` SHALL record the action in the `AdministrativeChangeLog` with the action type `USER_CREATED`.
6. THE `Frontend` SHALL display a "Create User" button on the User Management screen that is visible only to users with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role.
7. WHEN the Create User form is submitted successfully, THE `Frontend` SHALL display a toast notification "User created successfully".

---

### Requirement 2: User ID Format Validation

**User Story:** As a system administrator, I want User IDs to contain only safe characters, so that identifiers cannot introduce injection risks or formatting issues in logs and displays.

#### Acceptance Criteria

1. THE `UserID_Validator` SHALL accept a `userId` if and only if it matches the pattern `^[a-zA-Z0-9_-]+$` and has a length between 3 and 50 characters inclusive.
2. WHEN a `userId` containing any character outside `[a-zA-Z0-9_-]` is submitted to the Backend on any endpoint, THE `Backend` SHALL return HTTP 400 with the message "User ID must contain only letters, digits, underscores, or hyphens".
3. WHEN a `userId` containing any character outside `[a-zA-Z0-9_-]` is entered in the `userId` input field, THE `Frontend` SHALL display the inline validation message "User ID can only contain letters, digits, underscores (_), and hyphens (-)" and SHALL prevent form submission.
4. IF a `userId` is fewer than 3 characters or more than 50 characters, THEN THE `Backend` SHALL return HTTP 400 with a descriptive length error message.
5. WHEN a `userId` conforms to the pattern `^[a-zA-Z0-9_-]+$` and has a length between 3 and 50, THE `Backend` SHALL accept it as valid and proceed with the requested operation.

---

### Requirement 3: Signup Request Submission for Auditor Roles

**User Story:** As a person who wants to become a QMS Auditor or Internal Auditor, I want to submit a signup request from the public signup form, so that the appropriate Director or Team Leader can review and approve my account.

#### Acceptance Criteria

1. WHEN an applicant submits the signup form with `requestedRole` equal to `QMS_AUDITOR` or `INTERNAL_AUDITOR`, THE `AuthService` SHALL create a `SignupRequest` record in the `signup_requests` table with `status = PENDING` and SHALL NOT create a `User` record.
2. WHEN an applicant submits the signup form with no `requestedRole` or `requestedRole = DEPARTMENTAL_STAFF`, THE `AuthService` SHALL create a `User` record immediately with `role = DEPARTMENTAL_STAFF` following the existing registration flow.
3. THE `AuthService` SHALL store only the BCrypt-hashed password in the `SignupRequest` record; the raw password SHALL NOT be persisted in any table or written to any log.
4. WHEN a `SignupRequest` is created, THE `AuthService` SHALL return HTTP 200 with the message "Signup request submitted. Awaiting approval."
5. WHEN an applicant submits the signup form with `requestedRole` equal to `QMS_AUDITOR` or `INTERNAL_AUDITOR`, THE `Frontend` SHALL display the message "Your signup request has been submitted and is pending approval."
6. WHEN the signup form is submitted with an email or `userId` that already exists in the `users` table or in a `PENDING` row of the `signup_requests` table, THE `AuthService` SHALL return HTTP 400 with a descriptive uniqueness error message.

---

### Requirement 4: Notification Routing for Signup Requests

**User Story:** As a Director of Internal Audit or Team Leader QMS, I want to be notified when a new signup request arrives for a role I oversee, so that I can promptly review and act on it.

#### Acceptance Criteria

1. WHEN a `SignupRequest` with `requestedRole = INTERNAL_AUDITOR` is created, THE `NotificationService` SHALL create an in-app notification of type `SIGNUP_REQUEST_RECEIVED` for every user with the `DIRECTOR_IA` role.
2. WHEN a `SignupRequest` with `requestedRole = QMS_AUDITOR` is created, THE `NotificationService` SHALL create an in-app notification of type `SIGNUP_REQUEST_RECEIVED` for every user with the `TEAM_LEADER_QMS` role.
3. WHEN creating director notifications for a new `SignupRequest`, THE `NotificationService` SHALL also attempt to send an email notification to each target director.
4. IF email delivery fails for a director notification, THEN THE `NotificationService` SHALL log the failure, preserve the in-app notification, and SHALL NOT roll back the `SignupRequest` creation.
5. WHEN a director notification is sent, THE `NotificationService` SHALL include the applicant's name, requested role, and department in the notification message.

---

### Requirement 5: Approval of Signup Requests

**User Story:** As a Director of Internal Audit or Team Leader QMS, I want to approve pending signup requests, so that qualified applicants can receive active user accounts.

#### Acceptance Criteria

1. WHEN a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls `POST /api/users/signup-requests/{id}/approve` for a `PENDING` request, THE `UserManagementService` SHALL create a `User` record with the `requestedRole` from the `SignupRequest`.
2. WHEN a signup request is approved, THE `UserManagementService` SHALL update the `SignupRequest` status from `PENDING` to `APPROVED`.
3. WHEN a signup request is approved, THE `NotificationService` SHALL create an in-app notification of type `SIGNUP_REQUEST_DECIDED` for the applicant and SHALL attempt to send an email notification to the applicant's email address.
4. IF email delivery fails when notifying the applicant of approval, THEN THE `NotificationService` SHALL log the failure, preserve the in-app notification, and SHALL NOT roll back the approval action.
5. WHEN a signup request is approved, THE `UserManagementService` SHALL record the action in the `AdministrativeChangeLog` with action type `SIGNUP_REQUEST_APPROVED`.
6. IF a user without `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls the approve endpoint, THEN THE `UserManagementController` SHALL return HTTP 403 with the message "Only Directors and Team Leaders can approve signup requests".
7. WHEN the Director approves a request from the UI, THE `Frontend` SHALL display a toast notification "Request approved, user account created".

---

### Requirement 6: Rejection of Signup Requests

**User Story:** As a Director of Internal Audit or Team Leader QMS, I want to reject pending signup requests with a reason, so that applicants understand why their request was not approved.

#### Acceptance Criteria

1. WHEN a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls `POST /api/users/signup-requests/{id}/reject` with a rejection reason for a `PENDING` request, THE `UserManagementService` SHALL update the `SignupRequest` status to `REJECTED` and store the rejection reason.
2. WHEN a signup request is rejected, THE `UserManagementService` SHALL NOT create a `User` record.
3. WHEN a signup request is rejected, THE `NotificationService` SHALL create an in-app notification of type `SIGNUP_REQUEST_DECIDED` for the applicant that includes the rejection reason, and SHALL attempt to send an email notification to the applicant's email address.
4. IF email delivery fails when notifying the applicant of rejection, THEN THE `NotificationService` SHALL log the failure, preserve the in-app notification, and SHALL NOT roll back the rejection action.
5. WHEN a signup request is rejected, THE `UserManagementService` SHALL record the action in the `AdministrativeChangeLog` with action type `SIGNUP_REQUEST_REJECTED`.
6. IF a user without `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls the reject endpoint, THEN THE `UserManagementController` SHALL return HTTP 403 with the message "Only Directors and Team Leaders can approve signup requests".
7. WHEN the Director rejects a request from the UI, THE `Frontend` SHALL display a toast notification "Request rejected".

---

### Requirement 7: Idempotency Guard on Signup Request Decisions

**User Story:** As a system administrator, I want the system to prevent a signup request from being approved or rejected more than once, so that duplicate user accounts are never created.

#### Acceptance Criteria

1. IF a Director or Team Leader attempts to approve a `SignupRequest` whose status is already `APPROVED` or `REJECTED`, THEN THE `UserManagementService` SHALL return HTTP 400 with the message "Signup request has already been decided".
2. IF a Director or Team Leader attempts to reject a `SignupRequest` whose status is already `APPROVED` or `REJECTED`, THEN THE `UserManagementService` SHALL return HTTP 400 with the message "Signup request has already been decided".
3. THE `UserManagementService` SHALL ensure that at most one `User` record is ever created from any single `SignupRequest`, regardless of how many times the approve endpoint is called.

---

### Requirement 8: Pending Requests View in User Management

**User Story:** As a Director of Internal Audit or Team Leader QMS, I want to see a list of pending signup requests in the User Management screen, so that I can review and act on them without leaving the application.

#### Acceptance Criteria

1. WHEN a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls `GET /api/users/signup-requests`, THE `UserManagementController` SHALL return all `SignupRequest` records with `status = PENDING`.
2. THE response from `GET /api/users/signup-requests` SHALL include `id`, `userId`, `email`, `phone`, `department`, `requestedRole`, `status`, `rejectionReason`, and `createdAt` for each pending request.
3. IF a user without `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls `GET /api/users/signup-requests`, THEN THE `UserManagementController` SHALL return HTTP 403.
4. THE `Frontend` SHALL display a "Pending Requests" tab or section in the User Management screen that is visible only to users with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role.
5. THE `Frontend` SHALL show an approve button and a reject button for each pending request in the Pending Requests view.

---

### Requirement 9: Security — Privilege Escalation Prevention

**User Story:** As a security officer, I want the public signup endpoint to never directly create privileged user accounts, so that attackers cannot bypass the approval workflow by crafting API requests.

#### Acceptance Criteria

1. THE `AuthService` SHALL never create a `User` record with role `QMS_AUDITOR` or `INTERNAL_AUDITOR` directly from the `POST /api/auth/signup` endpoint, regardless of the `requestedRole` value in the request payload.
2. WHEN the `POST /api/auth/signup` endpoint receives any `requestedRole` value other than `QMS_AUDITOR` or `INTERNAL_AUDITOR`, THE `AuthService` SHALL assign `DEPARTMENTAL_STAFF` as the user role.
3. THE `UserManagementService` SHALL only assign a `SignupRequest`'s `requestedRole` to the created `User` during the explicit approve action performed by a `DIRECTOR_IA` or `TEAM_LEADER_QMS` user.

---

### Requirement 10: Administrative Change Logging

**User Story:** As a system administrator, I want all user creation, approval, and rejection actions to be recorded in the administrative change log, so that there is a full audit trail of account lifecycle changes.

#### Acceptance Criteria

1. WHEN a Director or Team Leader creates a user via `POST /api/users`, THE `UserManagementService` SHALL insert a record into `AdministrativeChangeLog` with action type `USER_CREATED`, the admin's email, and the new user's identifier.
2. WHEN a Director or Team Leader approves a signup request, THE `UserManagementService` SHALL insert a record into `AdministrativeChangeLog` with action type `SIGNUP_REQUEST_APPROVED`, the admin's email, and the applicant's identifier.
3. WHEN a Director or Team Leader rejects a signup request, THE `UserManagementService` SHALL insert a record into `AdministrativeChangeLog` with action type `SIGNUP_REQUEST_REJECTED`, the admin's email, the applicant's identifier, and the rejection reason.
