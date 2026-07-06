# Design Document: QMS User Management

## Overview

This feature enhances the existing User Management module in the Audit Recommendation Tracking System (ARTS) to support two new workflows: (1) the Director of Internal Audit (`DIRECTOR_IA`) or Team Leader QMS (`TEAM_LEADER_QMS`) can directly create new user accounts from the User Management screen, and (2) when a person self-registers via the public signup form requesting a QMS Auditor or Internal Auditor role, the appropriate Director/Team Leader receives an in-app notification and email so they can approve or reject the request before the account becomes active. Additionally, the User ID field in the signup form will enforce an alphanumeric-only constraint, rejecting special characters on both the frontend and backend.

The design builds on the existing `UserManagementService`, `AuthService`, `NotificationService`, `User`/`Role` entities, and the React `UserManagement` / `Login` components, introducing minimal new abstractions to stay consistent with the project's patterns.

---

## Architecture

```mermaid
graph TD
    subgraph Frontend
        A[Login.js - Signup Form]
        B[UserManagement.js - Create User Modal]
        C[NotificationBell.js]
    end

    subgraph Backend Controllers
        D[AuthController POST /api/auth/signup]
        E[UserManagementController POST /api/users]
        F[UserManagementController POST /api/users/signup-requests/{id}/approve]
        G[UserManagementController POST /api/users/signup-requests/{id}/reject]
        H[UserManagementController GET /api/users/signup-requests]
        I[NotificationController]
    end

    subgraph Backend Services
        J[AuthService]
        K[UserManagementService]
        L[NotificationService]
        M[EmailService]
    end

    subgraph Persistence
        N[(users table)]
        O[(signup_requests table)]
        P[(notifications table)]
    end

    A -- signup with role=QMS_AUDITOR or INTERNAL_AUDITOR --> D
    D --> J
    J --> O
    J --> L
    L --> P
    L --> M

    B -- createUser with any role --> E
    E --> K
    K --> N

    B -- load pending requests --> H
    H --> K
    K --> O

    B -- approve --> F
    B -- reject --> G
    F --> K
    G --> K
    K --> N
    K --> O
    K --> L

    C -- polls notifications --> I
    I --> P
```

---

## Sequence Diagrams

### Flow 1: Director/Team Leader Creates a User Directly

```mermaid
sequenceDiagram
    actor Director
    participant UI as UserManagement.js
    participant API as POST /api/users
    participant UMS as UserManagementService
    participant DB as users table

    Director->>UI: Opens User Management, clicks "Create User"
    UI->>UI: Shows CreateUserModal (userId, email, phone, password, dept, role)
    Director->>UI: Fills form and submits
    UI->>UI: Validate userId matches ^[a-zA-Z0-9_-]+$ (no special chars)
    UI->>API: POST /api/users { userId, email, phone, password, department, role }
    API->>UMS: createUser(request, directorEmail)
    UMS->>UMS: canManageUsersAndBackups(requester) → true
    UMS->>UMS: Validate userId ^[a-zA-Z0-9_-]+$
    UMS->>DB: INSERT user with chosen role
    DB-->>UMS: Saved user
    UMS-->>API: UserResponse
    API-->>UI: 201 Created
    UI->>Director: Toast "User created successfully"
```

### Flow 2: Signup Request for Auditor Role

```mermaid
sequenceDiagram
    actor Applicant
    participant UI as Login.js (Signup)
    participant API as POST /api/auth/signup
    participant Auth as AuthService
    participant NS as NotificationService
    participant DB_SR as signup_requests table
    participant DB_N as notifications table

    Applicant->>UI: Fills signup form, selects role = QMS_AUDITOR or INTERNAL_AUDITOR
    UI->>UI: Validate userId ^[a-zA-Z0-9_-]+$ (client-side)
    Applicant->>API: POST /api/auth/signup { userId, email, phone, password, dept, requestedRole }
    API->>Auth: signup(request)
    Auth->>Auth: Validate userId (no special chars)
    Auth->>Auth: Check email/userId uniqueness
    Auth->>DB_SR: INSERT signup_request { userId, email, phone, passwordHash, dept, requestedRole, status=PENDING }
    Auth->>NS: notifyDirectorsOfSignupRequest(signupRequest)
    NS->>DB_N: INSERT notification for DIRECTOR_IA / TEAM_LEADER_QMS
    NS-->>Auth: done
    Auth-->>API: { message: "Signup request submitted. Awaiting approval." }
    API-->>UI: 200 OK with pending message
    UI->>Applicant: "Your signup request has been submitted and is pending approval."
```

### Flow 3: Director Approves or Rejects a Signup Request

```mermaid
sequenceDiagram
    actor Director
    participant UI as UserManagement.js (Pending Requests tab)
    participant API as POST /api/users/signup-requests/{id}/approve
    participant UMS as UserManagementService
    participant NS as NotificationService
    participant DB_U as users table
    participant DB_SR as signup_requests table

    Director->>UI: Clicks "Pending Requests" tab
    UI->>API: GET /api/users/signup-requests
    API-->>UI: List of PENDING signup requests
    Director->>UI: Clicks "Approve" on a request
    UI->>API: POST /api/users/signup-requests/{id}/approve
    API->>UMS: approveSignupRequest(id, directorEmail)
    UMS->>DB_U: INSERT user with requestedRole
    UMS->>DB_SR: UPDATE status = APPROVED
    UMS->>NS: notifyApplicantOfApproval(signupRequest)
    NS-->>UMS: done
    UMS-->>API: UserResponse
    API-->>UI: 200 OK
    UI->>Director: Toast "Request approved, user account created"

    Director->>UI: Clicks "Reject" on another request
    UI->>API: POST /api/users/signup-requests/{id}/reject { reason }
    API->>UMS: rejectSignupRequest(id, directorEmail, reason)
    UMS->>DB_SR: UPDATE status = REJECTED
    UMS->>NS: notifyApplicantOfRejection(signupRequest, reason)
    NS-->>UMS: done
    UMS-->>API: 200 OK
    UI->>Director: Toast "Request rejected"
```

---

## Components and Interfaces

### Component 1: SignupRequest (new JPA entity)

**Purpose**: Persists pending signup requests from applicants who want a QMS Auditor or Internal Auditor role, so the director can review them before an account is created.

**Interface** (Java entity):
```java
@Entity @Table(name = "signup_requests")
public class SignupRequest {
    Long id;                     // PK, auto-generated
    String userId;               // requested user identifier (alphanumeric only)
    String email;                // applicant email (unique)
    String phone;                // phone number
    String passwordHash;         // BCrypt-encoded password
    String department;           // chosen department
    Role requestedRole;          // QMS_AUDITOR or INTERNAL_AUDITOR
    SignupRequestStatus status;  // PENDING | APPROVED | REJECTED
    String rejectionReason;      // nullable, set on rejection
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}

enum SignupRequestStatus { PENDING, APPROVED, REJECTED }
```

**Responsibilities**:
- Stores signup attempts that need director approval
- Holds the hashed password so it can be transferred to the `User` entity on approval without re-prompting

### Component 2: AuthService (modified)

**Purpose**: Extended to support role-specific signup routing — non-auditor roles proceed as before; auditor roles create a `SignupRequest` and trigger notifications.

**Interface** (key method signature):
```java
AuthResponse signup(SignupRequest request);
// Returns either a full AuthResponse (existing non-auditor flow)
// or a "pending" AuthResponse with message "Signup request submitted. Awaiting approval."
```

**Responsibilities**:
- Validates userId against `^[a-zA-Z0-9_\\-]+$`
- For `DEPARTMENTAL_STAFF` (default / no requestedRole): create `User` immediately as before
- For `QMS_AUDITOR` or `INTERNAL_AUDITOR`: create `SignupRequest`, notify relevant directors
- Rejects duplicate email/userId in both `users` and `signup_requests`

### Component 3: UserManagementService (modified)

**Purpose**: Adds direct user-creation capability for directors/team leaders and signup-request approval/rejection workflow.

**New method interfaces**:
```java
UserResponse createUser(CreateUserRequest request, String adminEmail);
// Existing – now also validates userId format

List<SignupRequestResponse> getPendingSignupRequests(String adminEmail);
// Returns all PENDING signup_requests; restricted to canManageUsersAndBackups roles

UserResponse approveSignupRequest(Long requestId, String adminEmail);
// Creates User from SignupRequest data; marks request APPROVED; notifies applicant

void rejectSignupRequest(Long requestId, String reason, String adminEmail);
// Marks SignupRequest REJECTED; notifies applicant; does NOT create User
```

**Responsibilities**:
- All existing user CRUD operations (unchanged)
- Role-gated: only `DIRECTOR_IA` or `TEAM_LEADER_QMS` may call approve/reject
- Logs all create/approve/reject actions in `AdministrativeChangeLog`

### Component 4: NotificationService (modified)

**Purpose**: Two new notification methods to inform directors of pending requests and applicants of decisions.

**New method interfaces**:
```java
void notifyDirectorsOfSignupRequest(SignupRequest request);
// Creates in-app + email notification for DIRECTOR_IA (if requestedRole == INTERNAL_AUDITOR)
// or TEAM_LEADER_QMS (if requestedRole == QMS_AUDITOR)

void notifyApplicantOfApproval(SignupRequest request);
// Sends in-app + email to the applicant's email address

void notifyApplicantOfRejection(SignupRequest request, String reason);
// Sends in-app + email to the applicant's email address with reason
```

### Component 5: UserManagementController (modified)

**Purpose**: Exposes new REST endpoints for signup request management.

**New endpoints**:
```
GET  /api/users/signup-requests          → list pending requests (director only)
POST /api/users/signup-requests/{id}/approve  → approve request
POST /api/users/signup-requests/{id}/reject   → reject request (body: { reason })
```

### Component 6: Login.js (modified — frontend)

**Purpose**: Signup form extended with an optional `requestedRole` selector for QMS Auditor / Internal Auditor roles, and User ID field enforces alphanumeric pattern client-side.

**Key change**: `userId` input uses `pattern="^[a-zA-Z0-9_-]+$"` with an inline validation message. When `requestedRole` is set to an auditor role, the success message changes to "Your signup request is pending approval."

### Component 7: UserManagement.js (modified — frontend)

**Purpose**: Adds a "Create User" button (direct creation by director) and a "Pending Requests" tab/badge for reviewing, approving, or rejecting signup requests.

---

## Data Models

### Model 1: SignupRequest (new table)

```sql
CREATE TABLE signup_requests (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         VARCHAR(50)  NOT NULL,
    email           VARCHAR(255) NOT NULL UNIQUE,
    phone           VARCHAR(20)  NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    department      VARCHAR(255),
    requested_role  VARCHAR(50)  NOT NULL,   -- QMS_AUDITOR | INTERNAL_AUDITOR
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',  -- PENDING | APPROVED | REJECTED
    rejection_reason TEXT,
    created_at      DATETIME     NOT NULL,
    updated_at      DATETIME     NOT NULL
);
```

**Validation Rules**:
- `user_id` must match `^[a-zA-Z0-9_-]+$` (enforced at application layer)
- `email` must be a valid email format
- `requested_role` must be `QMS_AUDITOR` or `INTERNAL_AUDITOR`
- `status` must be one of `PENDING`, `APPROVED`, `REJECTED`

### Model 2: NotificationType (extended enum)

Two new values added:
```java
SIGNUP_REQUEST_RECEIVED,   // Director/TL receives this when a new request arrives
SIGNUP_REQUEST_DECIDED     // Applicant receives this on approval or rejection
```

### Model 3: SignupRequest DTO (frontend / backend)

```javascript
// SignupRequestResponse (backend → frontend)
{
  id: Long,
  userId: String,
  email: String,
  phone: String,
  department: String,
  requestedRole: "QMS_AUDITOR" | "INTERNAL_AUDITOR",
  status: "PENDING" | "APPROVED" | "REJECTED",
  rejectionReason: String | null,
  createdAt: String   // ISO-8601
}
```

### Model 4: CreateUserRequest (existing DTO — validation added)

`userId` field gains a `@Pattern` constraint:
```java
@Pattern(regexp = "^[a-zA-Z0-9_\\-]+$",
         message = "User ID must contain only letters, digits, underscores, or hyphens")
private String userId;
```

### Model 5: SignupRequest DTO (frontend signup)

```javascript
// Extended signup payload (Login.js → POST /api/auth/signup)
{
  userId:        String,   // alphanumeric, _, - only
  email:         String,
  phone:         String,
  password:      String,
  department:    String,
  requestedRole: String | null  // null → DEPARTMENTAL_STAFF (existing flow)
                                // "QMS_AUDITOR" | "INTERNAL_AUDITOR" → pending request flow
}
```

---

## Error Handling

### Error Scenario 1: Invalid User ID (special characters)

**Condition**: `userId` contains characters outside `[a-zA-Z0-9_-]`  
**Frontend response**: Inline validation error below the User ID field: "User ID can only contain letters, digits, underscores (_), and hyphens (-)."  
**Backend response**: HTTP 400 with `{ "message": "User ID must contain only letters, digits, underscores, or hyphens" }`  
**Recovery**: User corrects the field and resubmits.

### Error Scenario 2: Duplicate Email or User ID in Signup Request

**Condition**: Email or userId already exists in the `users` table or in a `PENDING` `signup_requests` row  
**Response**: HTTP 400 `{ "message": "Email already exists" }` or `"User ID already exists"`  
**Recovery**: Applicant uses a different identifier.

### Error Scenario 3: Unauthorized Approve/Reject

**Condition**: A user without `DIRECTOR_IA` or `TEAM_LEADER_QMS` role calls approve/reject  
**Response**: HTTP 403 `{ "message": "Only Directors and Team Leaders can approve signup requests" }`  
**Recovery**: Request is ignored; no state change occurs.

### Error Scenario 4: Approving an Already-Decided Request

**Condition**: Request status is already `APPROVED` or `REJECTED`  
**Response**: HTTP 400 `{ "message": "Signup request has already been decided" }`  
**Recovery**: Director refreshes the pending requests list.

### Error Scenario 5: Notification Email Delivery Failure

**Condition**: SMTP delivery fails when notifying an applicant or director  
**Response**: In-app notification is still saved; email failure is logged but does not roll back the signup request creation or the approval/rejection  
**Recovery**: Director sees the in-app bell notification even if email was not delivered.

---

## Testing Strategy

### Unit Testing Approach

- `AuthService.signup()`: verify that `DEPARTMENTAL_STAFF` (or null role) → creates `User` directly; `QMS_AUDITOR`/`INTERNAL_AUDITOR` → creates `SignupRequest` + triggers notification.
- `UserManagementService.approveSignupRequest()`: verifies user is created with the `requestedRole`, request status transitions to `APPROVED`, and applicant is notified.
- `UserManagementService.rejectSignupRequest()`: verifies no user is created, status transitions to `REJECTED`, reason is stored, applicant is notified.
- `userId` validation regex: test strings with spaces, `@`, `#`, `$`, `/`, `.` → rejected; letters, digits, `_`, `-` → accepted.

### Property-Based Testing Approach

**Property Test Library**: JUnit 5 with a simple generator or `net.jqwik:jqwik`.

Key properties:
- **P1 (User ID safety)**: For any string `s` that contains at least one character outside `[a-zA-Z0-9_\-]`, `AuthService.signup()` always throws a validation error and no row is inserted into `users` or `signup_requests`.
- **P2 (Idempotent approval guard)**: Calling `approveSignupRequest(id)` twice always results in the second call throwing a "already decided" error; the `users` table never has two rows from the same request.
- **P3 (Notification routing)**: For any signup request with `requestedRole = QMS_AUDITOR`, all and only users with `TEAM_LEADER_QMS` role receive a `SIGNUP_REQUEST_RECEIVED` notification; for `INTERNAL_AUDITOR`, all and only `DIRECTOR_IA` users are notified.

### Integration Testing Approach

- End-to-end: POST `/api/auth/signup` with `requestedRole=QMS_AUDITOR` → assert HTTP 200, `signup_requests` row created, notification row exists for each `TEAM_LEADER_QMS` user.
- POST `/api/users/signup-requests/{id}/approve` as director → assert `users` row exists with correct role, `signup_requests.status = APPROVED`, notification row for applicant exists.
- POST `/api/users` as director with a `userId` containing `@` → assert HTTP 400.

---

## Performance Considerations

- `signup_requests` is a low-volume table (O(number of new hires), not transactional). No special indexing beyond the `email` unique constraint is needed.
- The pending requests list is polled on page load inside the User Management screen; no real-time push is needed. The existing `NotificationBell` polling already covers director notifications.
- Notification fanout for signup events is bounded: there are typically 1–2 users of each director role, so no batch optimization is required.

---

## Security Considerations

- **Privilege escalation prevention**: The public signup endpoint (`POST /api/auth/signup`) never creates a `User` with an elevated role directly. Elevated roles always go through the `SignupRequest` → director approval path. The existing `AuthService` comment ("SECURITY: Always set role to DEPARTMENTAL_STAFF during signup") is preserved; the new path stores the requested role only in the `signup_requests` table.
- **User ID injection**: The `^[a-zA-Z0-9_\-]+$` pattern prevents injection of special characters into identifiers that may be used in log messages or display strings.
- **Authorization on admin endpoints**: The new endpoints `GET/POST /api/users/signup-requests/**` are gated by `canManageUsersAndBackups()` (same guard used by existing user management endpoints), which allows `DIRECTOR_IA`, `TEAM_LEADER_QMS`, `INTERNAL_AUDITOR`, and `QMS_AUDITOR`. Approve/reject additionally checks specifically for `DIRECTOR_IA` or `TEAM_LEADER_QMS`.
- **Password storage**: The `SignupRequest` entity stores the BCrypt hash immediately on receipt; the raw password is never persisted or logged.
- **CORS**: No changes required; existing `@CrossOrigin(origins = "*")` configuration applies.

---

## Dependencies

- **Existing**: Spring Boot, Spring Data JPA, Spring Security, Lombok, Jakarta Validation, BCryptPasswordEncoder, `UserRepository`, `NotificationRepository`, `AdministrativeChangeLogRepository`, `EmailService`.
- **New**: `SignupRequestRepository` (Spring Data JPA interface, no extra library).
- **Frontend**: React, existing `userManagementService` and `authService` in `api.js`; no new npm packages required.

---

## Algorithmic Pseudocode

### Algorithm 1: signup() — Extended Routing Logic

```pascal
PROCEDURE signup(request: SignupRequest)
  INPUT: request { userId, email, phone, password, department, requestedRole }
  OUTPUT: AuthResponse

  SEQUENCE
    // 1. Validate User ID format
    IF NOT matches(request.userId, "^[a-zA-Z0-9_\-]+$") THEN
      THROW ValidationException("User ID must contain only letters, digits, underscores, or hyphens")
    END IF

    // 2. Check uniqueness in users table
    IF userRepository.existsByEmail(request.email) THEN
      THROW RuntimeException("Email already exists")
    END IF
    IF userRepository.existsByUserId(request.userId) THEN
      THROW RuntimeException("User ID already exists")
    END IF

    // 3. Route by requested role
    IF request.requestedRole IN {QMS_AUDITOR, INTERNAL_AUDITOR} THEN
      // 3a. Check uniqueness in signup_requests (prevent duplicate pending requests)
      IF signupRequestRepository.existsByEmailAndStatus(request.email, PENDING) THEN
        THROW RuntimeException("A pending signup request already exists for this email")
      END IF

      hash ← passwordEncoder.encode(request.password)
      sr ← new SignupRequest(request.userId, request.email, request.phone,
                              hash, request.department, request.requestedRole, PENDING)
      signupRequestRepository.save(sr)

      notificationService.notifyDirectorsOfSignupRequest(sr)

      RETURN AuthResponse{ message: "Signup request submitted. Awaiting approval.", pending: true }

    ELSE
      // 3b. Existing flow: create user immediately as DEPARTMENTAL_STAFF
      user ← new User(...)
      user.role ← DEPARTMENTAL_STAFF
      userRepository.save(user)
      RETURN AuthResponse{ ..., role: DEPARTMENTAL_STAFF }
    END IF
  END SEQUENCE
END PROCEDURE
```

**Preconditions:**
- `request` is non-null and all @NotBlank fields are present
- `passwordEncoder` bean is available

**Postconditions:**
- If `requestedRole` is an auditor role: exactly one `SignupRequest` with status=PENDING is inserted; no `User` row is created; at least one director notification exists
- If `requestedRole` is null or DEPARTMENTAL_STAFF: exactly one `User` row is created with `role = DEPARTMENTAL_STAFF`
- Raw password is never stored

**Loop Invariants**: N/A (no loops)

---

### Algorithm 2: approveSignupRequest()

```pascal
PROCEDURE approveSignupRequest(requestId: Long, adminEmail: String)
  INPUT: requestId, adminEmail
  OUTPUT: UserResponse

  SEQUENCE
    admin ← userRepository.findByEmail(adminEmail)
      OR THROW RuntimeException("Admin user not found")

    IF admin.role NOT IN {DIRECTOR_IA, TEAM_LEADER_QMS} THEN
      THROW RuntimeException("Only Directors and Team Leaders can approve signup requests")
    END IF

    sr ← signupRequestRepository.findById(requestId)
      OR THROW RuntimeException("Signup request not found")

    IF sr.status != PENDING THEN
      THROW RuntimeException("Signup request has already been decided")
    END IF

    // Create actual user account
    IF userRepository.existsByEmail(sr.email) THEN
      THROW RuntimeException("Email already exists in user accounts")
    END IF

    user ← new User()
    user.userId       ← sr.userId
    user.email        ← sr.email
    user.phone        ← sr.phone
    user.password     ← sr.passwordHash    // already BCrypt-encoded
    user.department   ← sr.department
    user.role         ← sr.requestedRole

    userRepository.save(user)

    sr.status ← APPROVED
    signupRequestRepository.save(sr)

    logAdminChange(admin, "SIGNUP_REQUEST_APPROVED", "SIGNUP_REQUEST", sr.id, sr.email, ...)

    notificationService.notifyApplicantOfApproval(sr)

    RETURN mapToUserResponse(user)
  END SEQUENCE
END PROCEDURE
```

**Preconditions:**
- `adminEmail` identifies a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role
- `requestId` references an existing `SignupRequest`
- `sr.status == PENDING`

**Postconditions:**
- Exactly one `User` row is inserted with `role = sr.requestedRole`
- `sr.status` is `APPROVED`
- Applicant receives a `SIGNUP_REQUEST_DECIDED` notification
- An `AdministrativeChangeLog` record is created

**Loop Invariants**: N/A

---

### Algorithm 3: notifyDirectorsOfSignupRequest()

```pascal
PROCEDURE notifyDirectorsOfSignupRequest(sr: SignupRequest)
  INPUT: sr (saved SignupRequest with requestedRole)
  OUTPUT: void

  SEQUENCE
    IF sr.requestedRole == QMS_AUDITOR THEN
      targetRole ← TEAM_LEADER_QMS
    ELSE
      targetRole ← DIRECTOR_IA
    END IF

    directors ← userRepository.findByRole(targetRole)

    FOR each director IN directors DO
      // LOOP INVARIANT: all previously processed directors have a notification saved
      IF director.email IS NOT NULL THEN
        notification ← new Notification(
          recipientEmail:    director.email,
          title:             "New Signup Request – " + sr.requestedRole,
          message:           buildSignupRequestMessage(sr),
          notificationType:  SIGNUP_REQUEST_RECEIVED
        )
        notificationRepository.save(notification)

        IF isEmailDeliverable(director.email) THEN
          emailService.sendNotificationEmail(director.email, ...)
        END IF
      END IF
    END FOR
  END SEQUENCE
END PROCEDURE
```

**Preconditions:**
- `sr` is persisted and has a non-null `requestedRole`
- `userRepository.findByRole()` is available

**Postconditions:**
- Every user with the target role has exactly one new `SIGNUP_REQUEST_RECEIVED` notification
- Email is attempted only for deliverable addresses; failures are logged but do not throw

**Loop Invariants:**
- All directors processed so far have a notification row in the database

---

## Key Functions with Formal Specifications

### Function: validateUserId()

```pascal
FUNCTION validateUserId(userId: String): boolean
```

**Preconditions:**
- `userId` is defined (not null)

**Postconditions:**
- Returns `true` if and only if `userId` matches `^[a-zA-Z0-9_\-]+$` AND length is between 3 and 50
- Returns `false` for any input containing spaces, `@`, `#`, `$`, `.`, `/`, or other special characters
- No mutations to input parameter

---

### Function: rejectSignupRequest()

```pascal
PROCEDURE rejectSignupRequest(requestId: Long, reason: String, adminEmail: String)
```

**Preconditions:**
- `adminEmail` identifies a user with `DIRECTOR_IA` or `TEAM_LEADER_QMS` role
- `requestId` references an existing `SignupRequest`
- `sr.status == PENDING`

**Postconditions:**
- No `User` row is created
- `sr.status` is `REJECTED`
- `sr.rejectionReason` equals `reason`
- Applicant receives a `SIGNUP_REQUEST_DECIDED` notification containing the reason
- An `AdministrativeChangeLog` record is created

---

## Example Usage

### Backend: Approve a Signup Request

```pascal
// Director calls approve endpoint
SEQUENCE
  adminEmail ← "director@rra.gov.rw"
  requestId  ← 42

  result ← userManagementService.approveSignupRequest(requestId, adminEmail)

  // result is a UserResponse with role = QMS_AUDITOR
  ASSERT result.role == QMS_AUDITOR
  ASSERT userRepository.existsByEmail(result.email) == true
END SEQUENCE
```

### Frontend: Create User Directly (UserManagement.js)

```pascal
// Director fills the Create User form
SEQUENCE
  form ← {
    userId:     "jdoe2025",
    email:      "jdoe@rra.gov.rw",
    phone:      "0781234567",
    password:   "Pass1234",
    department: "Internal audit and Integrity Department (IAID)",
    role:       "INTERNAL_AUDITOR"
  }

  IF NOT matches(form.userId, "^[a-zA-Z0-9_-]+$") THEN
    DISPLAY inline error "User ID can only contain letters, digits, _ or -"
    RETURN
  END IF

  response ← await userManagementService.createUser(form)
  showToast("User created: " + response.userId)
END SEQUENCE
```

### Frontend: Signup as QMS Auditor Applicant (Login.js)

```pascal
SEQUENCE
  formData ← {
    userId:        "qmsauditor01",
    email:         "applicant@example.com",
    phone:         "0789000000",
    password:      "Secret99",
    department:    "Internal audit and Integrity Department (IAID)",
    requestedRole: "QMS_AUDITOR"
  }

  IF userId contains special characters THEN
    DISPLAY "User ID can only contain letters, digits, _ or -"
    RETURN
  END IF

  response ← await authService.signup(formData)

  IF response.pending == true THEN
    DISPLAY "Your signup request is pending approval by the QMS Team Leader."
  ELSE
    navigate("/home")
  END IF
END SEQUENCE
```


---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: User ID Validation Always Rejects Forbidden Characters

For any string that contains at least one character outside `[a-zA-Z0-9_\-]`, submitting it as a `userId` to any backend endpoint (signup or direct user creation) shall always result in an HTTP 400 error and no row being inserted into the `users` or `signup_requests` table.

**Validates: Requirements 2.2, 2.3, 2.4, 2.5**

---

### Property 2: User ID Validation Always Accepts Valid Identifiers

For any string that matches `^[a-zA-Z0-9_\-]+$` and has a length between 3 and 50 characters, submitting it as a `userId` shall never be rejected solely on format grounds; the backend shall proceed to evaluate other business rules (uniqueness, authorization, etc.).

**Validates: Requirements 2.1, 2.5**

---

### Property 3: Auditor Signup Creates SignupRequest and No User

For any valid signup payload where `requestedRole` is `QMS_AUDITOR` or `INTERNAL_AUDITOR`, calling `POST /api/auth/signup` shall always result in exactly one `SignupRequest` row with `status = PENDING` being inserted and zero `User` rows being created.

**Validates: Requirements 3.1, 9.1**

---

### Property 4: Non-Auditor Signup Creates User Directly

For any valid signup payload where `requestedRole` is absent, null, or `DEPARTMENTAL_STAFF`, calling `POST /api/auth/signup` shall always result in exactly one `User` row with `role = DEPARTMENTAL_STAFF` being created and zero `SignupRequest` rows being inserted.

**Validates: Requirements 3.2, 9.2**

---

### Property 5: Notification Routing Follows Role

For any `SignupRequest` with `requestedRole = QMS_AUDITOR`, all and only users with the `TEAM_LEADER_QMS` role shall receive a `SIGNUP_REQUEST_RECEIVED` notification. For any `SignupRequest` with `requestedRole = INTERNAL_AUDITOR`, all and only users with the `DIRECTOR_IA` role shall receive a `SIGNUP_REQUEST_RECEIVED` notification.

**Validates: Requirements 4.1, 4.2**

---

### Property 6: Approval Creates User With Requested Role

For any `PENDING` `SignupRequest`, when a `DIRECTOR_IA` or `TEAM_LEADER_QMS` user approves it, the resulting `User` record shall have `role` equal to the `requestedRole` stored in the `SignupRequest`, and the `SignupRequest` status shall transition to `APPROVED`.

**Validates: Requirements 5.1, 5.2**

---

### Property 7: Rejection Creates No User

For any `PENDING` `SignupRequest`, when a `DIRECTOR_IA` or `TEAM_LEADER_QMS` user rejects it with a reason, the `SignupRequest` status shall transition to `REJECTED`, the `rejectionReason` shall equal the supplied reason, and no `User` record shall be created.

**Validates: Requirements 6.1, 6.2**

---

### Property 8: Idempotency Guard — At Most One User Per Request

For any `SignupRequest`, regardless of how many times the approve endpoint is called, at most one `User` record shall ever be created from that request, and any call after the first decision shall return HTTP 400 "Signup request has already been decided".

**Validates: Requirements 7.1, 7.2, 7.3**

---

### Property 9: Pending Requests List Returns Only PENDING Status

For any set of `SignupRequest` records in the database with varying statuses (`PENDING`, `APPROVED`, `REJECTED`), the `GET /api/users/signup-requests` endpoint shall return only those records whose `status` is `PENDING`.

**Validates: Requirements 8.1**

---

### Property 10: Administrative Change Log Completeness

For any user creation, signup request approval, or signup request rejection action performed by a `DIRECTOR_IA` or `TEAM_LEADER_QMS` user, an `AdministrativeChangeLog` record shall be inserted that includes the action type, the admin's email, and the affected user or request identifier.

**Validates: Requirements 10.1, 10.2, 10.3**

---

### Property 11: Password Hash Integrity

For any signup request, the `passwordHash` field stored in the `SignupRequest` record shall begin with the BCrypt prefix `$2a$` (indicating a valid BCrypt hash), and the raw password string shall not appear in any database column or application log entry.

**Validates: Requirements 3.3**
