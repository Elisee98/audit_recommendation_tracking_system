# Implementation Plan: QMS User Management

## Overview

Implements three tightly coupled features on top of the existing Spring Boot + React stack:

1. **User ID format validation** — `@Pattern` constraint on every `userId` field (backend) + inline client-side validation (frontend).
2. **Direct user creation** — Directors / Team Leaders can create any-role accounts from the User Management screen without the user self-registering.
3. **Signup approval workflow** — Applicants who select `QMS_AUDITOR` or `INTERNAL_AUDITOR` on the public signup form submit a `SignupRequest`; the relevant Director/Team Leader is notified in-app and by email and can approve or reject from a new "Pending Requests" tab.

The implementation follows existing patterns: Spring Data JPA entities, `@Transactional` services, `PermissionUtil`, `NotificationService`, `AdministrativeChangeLog`, and React components calling `api.js`.

---

## Tasks

- [x] 1. Backend — Data model: `SignupRequest` entity and repository
  - [x] 1.1 Add `SIGNUP_REQUEST_RECEIVED` and `SIGNUP_REQUEST_DECIDED` to `NotificationType` enum
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/model/NotificationType.java`
    - Append the two new enum constants
    - _Requirements: 4.1, 4.2, 5.3, 6.3_

  - [x] 1.2 Create `SignupRequestStatus` enum
    - Create `audit-backend/audit/src/main/java/auca/ac/rw/audit/model/SignupRequestStatus.java`
    - Values: `PENDING`, `APPROVED`, `REJECTED`
    - _Requirements: 3.1, 5.2, 6.1, 7.1_

  - [x] 1.3 Create `SignupRequest` JPA entity
    - Create `audit-backend/audit/src/main/java/auca/ac/rw/audit/model/SignupRequest.java`
    - Fields: `id`, `userId`, `email`, `phone`, `passwordHash`, `department`, `requestedRole` (Role enum), `status` (SignupRequestStatus), `rejectionReason`, `createdAt`, `updatedAt`
    - Use `@PrePersist` / `@PreUpdate` lifecycle hooks consistent with `User.java`
    - Map to table `signup_requests`; add `UNIQUE` constraint on `email`
    - _Requirements: 3.1, 3.3, 8.2_

  - [x] 1.4 Create `SignupRequestRepository`
    - Create `audit-backend/audit/src/main/java/auca/ac/rw/audit/repository/SignupRequestRepository.java`
    - Extend `JpaRepository<SignupRequest, Long>`
    - Add query methods: `existsByEmailAndStatus`, `existsByUserIdAndStatus`, `findByStatus`, `findByEmail`
    - _Requirements: 3.6, 7.3, 8.1_

  - [ ]* 1.5 Write unit tests for `SignupRequest` entity lifecycle hooks
    - Verify `createdAt` and `updatedAt` are populated on persist/update
    - _Requirements: 3.1_

- [x] 2. Backend — User ID validation constraint
  - [x] 2.1 Add `@Pattern` and `@Size` to `CreateUserRequest.userId`
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/dto/CreateUserRequest.java`
    - Add `@Pattern(regexp = "^[a-zA-Z0-9_\\-]+$", message = "User ID must contain only letters, digits, underscores, or hyphens")`
    - Add `@Size(min = 3, max = 50, message = "User ID must be between 3 and 50 characters")`
    - _Requirements: 2.1, 2.2, 2.4_

  - [x] 2.2 Add `@Pattern` and `@Size` to `SignupRequest.userId` (dto)
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/dto/SignupRequest.java`
    - The `@Size` constraint already exists; add `@Pattern(regexp = "^[a-zA-Z0-9_\\-]+$", message = "User ID must contain only letters, digits, underscores, or hyphens")`
    - _Requirements: 2.1, 2.2, 2.4_

  - [ ]* 2.3 Write property test — Property 1: invalid userId always rejected (no DB row inserted)
    - **Property 1: User ID Validation Always Rejects Forbidden Characters**
    - Generate arbitrary strings containing at least one character outside `[a-zA-Z0-9_\-]`
    - Call `AuthService.signup()` and assert a `ConstraintViolationException` or `RuntimeException` is thrown and no row is inserted in `users` or `signup_requests`
    - **Validates: Requirements 2.2, 2.3, 2.4, 2.5**

  - [ ]* 2.4 Write property test — Property 2: valid userId never rejected on format grounds
    - **Property 2: User ID Validation Always Accepts Valid Identifiers**
    - Generate arbitrary strings matching `^[a-zA-Z0-9_\-]{3,50}$`
    - Assert that signup / create-user proceeds past the format check (may still fail on uniqueness — that is acceptable)
    - **Validates: Requirements 2.1, 2.5**

- [x] 3. Backend — New DTOs for signup request management
  - [x] 3.1 Create `SignupRequestResponse` DTO
    - Create `audit-backend/audit/src/main/java/auca/ac/rw/audit/dto/SignupRequestResponse.java`
    - Fields: `id`, `userId`, `email`, `phone`, `department`, `requestedRole` (String), `status` (String), `rejectionReason`, `createdAt`
    - Use Lombok `@Data @Builder @NoArgsConstructor @AllArgsConstructor` consistent with `UserResponse`
    - _Requirements: 8.2_

  - [x] 3.2 Extend `SignupRequest` DTO (frontend → backend) with `requestedRole` field
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/dto/SignupRequest.java`
    - Add `private String requestedRole;` (nullable; null / absent → `DEPARTMENTAL_STAFF` flow)
    - _Requirements: 3.1, 3.2, 9.1, 9.2_

  - [x] 3.3 Create `RejectSignupRequestRequest` DTO
    - Create `audit-backend/audit/src/main/java/auca/ac/rw/audit/dto/RejectSignupRequestRequest.java`
    - Single `@NotBlank String reason` field
    - _Requirements: 6.1_

- [x] 4. Backend — `AuthService`: extend signup routing
  - [x] 4.1 Inject `SignupRequestRepository` and `NotificationService` into `AuthService`
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/service/AuthService.java`
    - Add constructor-injected fields via Lombok `@RequiredArgsConstructor`
    - _Requirements: 3.1, 4.1, 4.2_

  - [x] 4.2 Implement auditor-role routing in `AuthService.signup()`
    - When `requestedRole` is `QMS_AUDITOR` or `INTERNAL_AUDITOR`:
      - Check uniqueness in both `users` table and `PENDING` `signup_requests` rows (email and userId)
      - Hash password with `passwordEncoder`; persist `SignupRequest` with `status = PENDING`
      - Call `notificationService.notifyDirectorsOfSignupRequest(signupRequest)`
      - Return `AuthResponse` with `message = "Signup request submitted. Awaiting approval."` and `pending = true`
    - When `requestedRole` is null, blank, or `DEPARTMENTAL_STAFF`: keep the existing flow unchanged
    - **SECURITY**: never set a `User.role` to an auditor role from this endpoint
    - _Requirements: 3.1, 3.2, 3.3, 3.4, 3.6, 9.1, 9.2_

  - [ ]* 4.3 Write unit tests for `AuthService.signup()` routing
    - Test: `requestedRole = null` → creates `User` with `DEPARTMENTAL_STAFF`, no `SignupRequest`
    - Test: `requestedRole = "QMS_AUDITOR"` → creates `SignupRequest` with `PENDING`, no `User`
    - Test: `requestedRole = "INTERNAL_AUDITOR"` → creates `SignupRequest` with `PENDING`, no `User`
    - Test: duplicate email in `users` → throws exception
    - Test: duplicate pending request → throws exception
    - _Requirements: 3.1, 3.2, 3.6, 9.1, 9.2_

  - [ ]* 4.4 Write property test — Property 3: auditor signup always creates SignupRequest, never User
    - **Property 3: Auditor Signup Creates SignupRequest and No User**
    - Generate arbitrary valid payloads with `requestedRole ∈ {QMS_AUDITOR, INTERNAL_AUDITOR}`
    - Assert exactly one `SignupRequest` with `status = PENDING` is inserted and zero `User` rows are created
    - **Validates: Requirements 3.1, 9.1**

  - [ ]* 4.5 Write property test — Property 4: non-auditor signup creates User directly
    - **Property 4: Non-Auditor Signup Creates User Directly**
    - Generate arbitrary valid payloads with `requestedRole = null` or `DEPARTMENTAL_STAFF`
    - Assert exactly one `User` with `role = DEPARTMENTAL_STAFF` is created and zero `SignupRequest` rows are inserted
    - **Validates: Requirements 3.2, 9.2**

  - [ ]* 4.6 Write property test — Property 11: password hash integrity
    - **Property 11: Password Hash Integrity**
    - After any signup, assert `signupRequest.passwordHash` starts with `$2a$` and the raw password string is not present in any persisted column
    - **Validates: Requirements 3.3**

- [x] 5. Backend — `NotificationService`: signup request notification methods
  - [x] 5.1 Implement `notifyDirectorsOfSignupRequest(SignupRequest sr)`
    - Add method to `NotificationService`
    - Route by `requestedRole`: `QMS_AUDITOR` → notify all `TEAM_LEADER_QMS` users; `INTERNAL_AUDITOR` → notify all `DIRECTOR_IA` users
    - Save in-app `Notification` with type `SIGNUP_REQUEST_RECEIVED` for each target user
    - Attempt email via `emailService.sendNotificationEmail()`; catch failures, log them, but do not rethrow (preserves in-app notification)
    - Include applicant's `userId`, `requestedRole`, and `department` in notification message
    - _Requirements: 4.1, 4.2, 4.3, 4.4, 4.5_

  - [x] 5.2 Implement `notifyApplicantOfApproval(SignupRequest sr)`
    - Save in-app `Notification` with type `SIGNUP_REQUEST_DECIDED` for the applicant's email
    - Attempt email; swallow failures with logging
    - _Requirements: 5.3, 5.4_

  - [x] 5.3 Implement `notifyApplicantOfRejection(SignupRequest sr, String reason)`
    - Save in-app `Notification` with type `SIGNUP_REQUEST_DECIDED` including the rejection reason
    - Attempt email; swallow failures with logging
    - _Requirements: 6.3, 6.4_

  - [ ]* 5.4 Write property test — Property 5: notification routing follows role
    - **Property 5: Notification Routing Follows Role**
    - For `requestedRole = QMS_AUDITOR`: assert all and only `TEAM_LEADER_QMS` users receive a `SIGNUP_REQUEST_RECEIVED` notification
    - For `requestedRole = INTERNAL_AUDITOR`: assert all and only `DIRECTOR_IA` users are notified
    - **Validates: Requirements 4.1, 4.2**

  - [ ]* 5.5 Write unit tests for `notifyApplicantOfApproval` and `notifyApplicantOfRejection`
    - Assert `SIGNUP_REQUEST_DECIDED` notification is saved for applicant email
    - Assert email failure does not propagate an exception
    - _Requirements: 5.3, 5.4, 6.3, 6.4_

- [ ] 6. Checkpoint — Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

- [x] 7. Backend — `UserManagementService`: signup request lifecycle methods
  - [x] 7.1 Inject `SignupRequestRepository` and `NotificationService` into `UserManagementService`
    - Open `audit-backend/audit/src/main/java/auca/ac/rw/audit/service/UserManagementService.java`
    - Add constructor-injected fields via Lombok `@RequiredArgsConstructor`
    - _Requirements: 5.1, 6.1, 8.1_

  - [x] 7.2 Implement `getPendingSignupRequests(String adminEmail)`
    - Verify caller has `canManageUsersAndBackups` role
    - Return `signupRequestRepository.findByStatus(SignupRequestStatus.PENDING)` mapped to `SignupRequestResponse`
    - _Requirements: 8.1, 8.2, 8.3_

  - [x] 7.3 Implement `approveSignupRequest(Long requestId, String adminEmail)`
    - Verify caller has `DIRECTOR_IA` or `TEAM_LEADER_QMS` role; otherwise throw with HTTP 403 message
    - Load `SignupRequest`; throw if not `PENDING` (idempotency guard)
    - Check email uniqueness in `users` table
    - Create `User` from `SignupRequest` fields; set `role = sr.requestedRole`; copy `passwordHash` directly (already BCrypt-encoded)
    - Update `sr.status = APPROVED`; save both
    - Call `logAdminChange(admin, "SIGNUP_REQUEST_APPROVED", "SIGNUP_REQUEST", sr.id, sr.email, ...)`
    - Call `notificationService.notifyApplicantOfApproval(sr)`
    - Return `UserResponse`
    - _Requirements: 5.1, 5.2, 5.5, 5.6, 7.1, 7.3, 9.3, 10.2_

  - [x] 7.4 Implement `rejectSignupRequest(Long requestId, String reason, String adminEmail)`
    - Verify caller has `DIRECTOR_IA` or `TEAM_LEADER_QMS` role
    - Load `SignupRequest`; throw if not `PENDING`
    - Update `sr.status = REJECTED`; set `sr.rejectionReason = reason`; save
    - Call `logAdminChange(admin, "SIGNUP_REQUEST_REJECTED", "SIGNUP_REQUEST", sr.id, sr.email, ...)`
    - Call `notificationService.notifyApplicantOfRejection(sr, reason)`
    - _Requirements: 6.1, 6.2, 6.5, 6.6, 7.2, 10.3_

  - [ ]* 7.5 Write unit tests for `approveSignupRequest`
    - Test: approved request → `User` created with `requestedRole`, `SignupRequest.status = APPROVED`, change log inserted, applicant notified
    - Test: non-director caller → throws authorization exception
    - Test: already-decided request → throws "already decided" exception
    - Test: duplicate email in users → throws uniqueness exception
    - _Requirements: 5.1–5.6, 7.1, 9.3_

  - [ ]* 7.6 Write unit tests for `rejectSignupRequest`
    - Test: rejected request → no `User` created, `status = REJECTED`, `rejectionReason` stored, change log inserted
    - Test: non-director caller → throws authorization exception
    - Test: already-decided request → throws "already decided" exception
    - _Requirements: 6.1–6.6, 7.2_

  - [ ]* 7.7 Write property test — Property 6: approval creates User with requested role
    - **Property 6: Approval Creates User With Requested Role**
    - For any `PENDING` `SignupRequest`, assert resulting `User.role == sr.requestedRole` and `sr.status == APPROVED`
    - **Validates: Requirements 5.1, 5.2**

  - [ ]* 7.8 Write property test — Property 7: rejection creates no User
    - **Property 7: Rejection Creates No User**
    - For any `PENDING` `SignupRequest`, after rejection assert `sr.status == REJECTED`, `sr.rejectionReason == reason`, and no `User` row is created
    - **Validates: Requirements 6.1, 6.2**

  - [ ]* 7.9 Write property test — Property 8: idempotency guard — at most one User per request
    - **Property 8: Idempotency Guard — At Most One User Per Request**
    - Call `approveSignupRequest(id)` twice; assert second call throws HTTP 400 "already decided" and only one `User` row exists
    - **Validates: Requirements 7.1, 7.2, 7.3**

  - [ ]* 7.10 Write property test — Property 9: pending requests list returns only PENDING status
    - **Property 9: Pending Requests List Returns Only PENDING Status**
    - Seed requests with mixed statuses; call `getPendingSignupRequests`; assert all returned records have `status = PENDING`
    - **Validates: Requirements 8.1**

  - [ ]* 7.11 Write property test — Property 10: administrative change log completeness
    - **Property 10: Administrative Change Log Completeness**
    - For each of `createUser`, `approveSignupRequest`, `rejectSignupRequest`, assert an `AdministrativeChangeLog` record is inserted with the correct `actionType` and admin email
    - **Validates: Requirements 10.1, 10.2, 10.3**

- [x] 8. Backend — `UserManagementController`: new endpoints
  - [x] 8.1 Add `GET /api/users/signup-requests` endpoint
    - Add `@GetMapping("/signup-requests")` to `UserManagementController`
    - Delegate to `userManagementService.getPendingSignupRequests(userEmail)`
    - Return HTTP 200 with `List<SignupRequestResponse>`; HTTP 403 on authorization failure
    - _Requirements: 8.1, 8.3_

  - [x] 8.2 Add `POST /api/users/signup-requests/{id}/approve` endpoint
    - Add `@PostMapping("/signup-requests/{id}/approve")`
    - Delegate to `userManagementService.approveSignupRequest(id, userEmail)`
    - Return HTTP 200 with `UserResponse`; HTTP 403 on role failure; HTTP 400 on already-decided
    - _Requirements: 5.1, 5.6_

  - [x] 8.3 Add `POST /api/users/signup-requests/{id}/reject` endpoint
    - Add `@PostMapping("/signup-requests/{id}/reject")`
    - Accept `@Valid @RequestBody RejectSignupRequestRequest`
    - Delegate to `userManagementService.rejectSignupRequest(id, request.getReason(), userEmail)`
    - Return HTTP 200; HTTP 403 on role failure; HTTP 400 on already-decided
    - _Requirements: 6.1, 6.6_

  - [x] 8.4 Harden `POST /api/users` error messages for authorization
    - Update the error message in `createUser` catch block to return "Only Directors and Team Leaders can manage users" (aligning with Requirement 1.3)
    - _Requirements: 1.2, 1.3_

  - [ ]* 8.5 Write unit / integration tests for new controller endpoints
    - Mock `UserManagementService`; assert correct HTTP status codes and response bodies for happy paths and error paths
    - Test 403 when non-director calls approve/reject; 400 when already decided
    - _Requirements: 5.6, 6.6, 8.3_

- [ ] 9. Checkpoint — Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

- [x] 10. Frontend — `api.js`: signup-request service methods
  - [x] 10.1 Add `getSignupRequests()` to `api.js`
    - Open `audit-frontend/src/services/api.js`
    - Add a function that calls `GET /api/users/signup-requests` with `X-User-Email` header
    - _Requirements: 8.1_

  - [x] 10.2 Add `approveSignupRequest(id)` to `api.js`
    - POST to `/api/users/signup-requests/{id}/approve` with `X-User-Email` header
    - _Requirements: 5.1_

  - [x] 10.3 Add `rejectSignupRequest(id, reason)` to `api.js`
    - POST to `/api/users/signup-requests/{id}/reject` with body `{ reason }` and `X-User-Email` header
    - _Requirements: 6.1_

  - [x] 10.4 Update `signup()` in `api.js` to include `requestedRole` in the POST body
    - Extend the existing `authService.signup` (or equivalent) call to pass the new `requestedRole` field
    - Return the `pending` flag from the response for the caller to act on
    - _Requirements: 3.1, 3.5_

- [x] 11. Frontend — `Login.js`: signup form enhancements
  - [x] 11.1 Add inline User ID format validation to the signup form
    - Open `audit-frontend/src/components/Login.js`
    - Add a `pattern` attribute (`^[a-zA-Z0-9_-]+$`) and/or an `onChange` handler that sets an error state
    - Render the inline message "User ID can only contain letters, digits, underscores (_), and hyphens (-)" when the pattern fails
    - Disable the submit button while the error is active
    - _Requirements: 2.3_

  - [x] 11.2 Add `requestedRole` selector to signup form
    - Add a `<select>` (or equivalent) for role: options "Departmental Staff (default)", "QMS Auditor", "Internal Auditor"
    - Default value maps to no `requestedRole` sent (existing flow)
    - _Requirements: 3.1, 3.5_

  - [x] 11.3 Handle `pending` response from signup
    - After a successful signup API call, check if `response.pending === true`
    - If pending: display "Your signup request has been submitted and is pending approval." and do NOT redirect to home
    - If not pending: follow the existing redirect-to-home flow
    - _Requirements: 3.5_

- [x] 12. Frontend — `UserManagement.js`: direct create user + pending requests
  - [x] 12.1 Gate "Create User" button visibility by role
    - Open `audit-frontend/src/components/UserManagement.js`
    - Render the "Create User" button only when `currentUser.role` is `DIRECTOR_IA` or `TEAM_LEADER_QMS`
    - _Requirements: 1.6_

  - [x] 12.2 Add User ID inline validation to the Create User modal
    - In the `userId` input inside the create-user modal/form, add the same `^[a-zA-Z0-9_-]+$` pattern validation as the signup form
    - Show inline error and block submit when pattern fails
    - _Requirements: 2.3_

  - [x] 12.3 Wire "Create User" form submit to `api.js` and show toast
    - On successful creation, call the existing or updated `createUser` function in `api.js`
    - Display toast "User created successfully"
    - Display appropriate error toast on failure
    - _Requirements: 1.1, 1.7_

  - [x] 12.4 Add "Pending Requests" tab/section (visible to directors / team leaders only)
    - Add a tab or collapsible section labelled "Pending Requests" that is only rendered when `currentUser.role` is `DIRECTOR_IA` or `TEAM_LEADER_QMS`
    - On mount (or tab switch), call `getSignupRequests()` from `api.js` and store results in state
    - _Requirements: 8.4_

  - [x] 12.5 Render pending request rows with Approve and Reject buttons
    - For each pending request, display: `userId`, `email`, `department`, `requestedRole`, `createdAt`
    - Render "Approve" and "Reject" action buttons for each row
    - _Requirements: 8.5_

  - [x] 12.6 Implement Approve action with toast feedback
    - On "Approve" click: call `approveSignupRequest(id)`, refresh the pending-requests list, display toast "Request approved, user account created"
    - _Requirements: 5.7_

  - [x] 12.7 Implement Reject action with reason prompt and toast feedback
    - On "Reject" click: prompt the director for a rejection reason (inline input or small modal)
    - Call `rejectSignupRequest(id, reason)`, refresh list, display toast "Request rejected"
    - _Requirements: 6.7_

- [ ] 13. Final checkpoint — Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

---

## Notes

- Tasks marked with `*` are optional and can be skipped for a faster MVP; core functionality is unaffected.
- Property tests use JUnit 5 with [jqwik](https://jqwik.net/) (`net.jqwik:jqwik`) — add this dependency to `pom.xml` before writing property tests if it is not already present.
- The `SignupRequest` entity reuses the `passwordHash` column directly; when creating the `User` on approval, set `user.setPassword(sr.getPasswordHash())` — the value is already BCrypt-encoded.
- All new backend controller methods follow the existing `X-User-Email` header convention for caller identity (no JWT changes required).
- The `canManageUsersAndBackups` guard covers `DIRECTOR_IA`, `TEAM_LEADER_QMS`, `INTERNAL_AUDITOR`, and `QMS_AUDITOR`; the approve/reject actions additionally require exactly `DIRECTOR_IA` or `TEAM_LEADER_QMS` (checked inside the service).
- Frontend role checks should read `currentUser.role` from `localStorage` (existing pattern used throughout the app).
