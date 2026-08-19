package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.ApiError;
import rra.gov.rw.audit.dto.CreateUserRequest;
import rra.gov.rw.audit.dto.PasswordResetRequest;
import rra.gov.rw.audit.dto.RejectSignupRequestRequest;
import rra.gov.rw.audit.dto.SignupRequestResponse;
import rra.gov.rw.audit.dto.UserResponse;
import rra.gov.rw.audit.dto.UserUpdateRequest;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.service.UserManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserManagementController {
    private final UserManagementService userManagementService;
    
    @GetMapping
    public ResponseEntity<?> getAllUsers(
            @CurrentUser String userEmail) {
        List<UserResponse> users = userManagementService.getAllUsers(userEmail);
        return ResponseEntity.ok(users);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<?> getUserById(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.getUserById(id, userEmail);
        return ResponseEntity.ok(user);
    }
    
    @GetMapping("/email/{email}")
    public ResponseEntity<?> getUserByEmail(
            @PathVariable String email,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.getUserByEmail(email, userEmail);
        return ResponseEntity.ok(user);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<?> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest request,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.updateUser(id, request, userEmail);
        return ResponseEntity.ok(user);
    }
    
    @PostMapping
    public ResponseEntity<?> createUser(
            @Valid @RequestBody CreateUserRequest request,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.createUser(request, userEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }
    
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<?> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody PasswordResetRequest request,
            @CurrentUser String userEmail) {
        userManagementService.resetPassword(id, request, userEmail);
        return ResponseEntity.ok(new ApiError("Password reset successfully"));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        userManagementService.deleteUser(id, userEmail);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/activate")
    public ResponseEntity<?> activateUser(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        userManagementService.activateUser(id, userEmail);
        return ResponseEntity.ok(new ApiError("User account re-enabled"));
    }
    
    @GetMapping("/signup-requests")
    public ResponseEntity<?> getSignupRequests(
            @CurrentUser String userEmail) {
        List<SignupRequestResponse> requests = userManagementService.getPendingSignupRequests(userEmail);
        return ResponseEntity.ok(requests);
    }

    @PostMapping("/signup-requests/{id}/approve")
    public ResponseEntity<?> approveSignupRequest(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.approveSignupRequest(id, userEmail);
        return ResponseEntity.ok(user);
    }

    @PostMapping("/signup-requests/{id}/reject")
    public ResponseEntity<?> rejectSignupRequest(
            @PathVariable Long id,
            @Valid @RequestBody RejectSignupRequestRequest request,
            @CurrentUser String userEmail) {
        userManagementService.rejectSignupRequest(id, request.getReason(), userEmail);
        return ResponseEntity.ok(new ApiError("Signup request rejected"));
    }

    /** ADMIN grants an auditor backup signup-approval capability for their track. */
    @PutMapping("/{id}/signup-approval-delegation")
    public ResponseEntity<?> assignSignupApprovalDelegation(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.assignSignupApprovalDelegation(id, userEmail);
        return ResponseEntity.ok(user);
    }

    /** ADMIN revokes an auditor's delegated backup signup-approval capability. */
    @DeleteMapping("/{id}/signup-approval-delegation")
    public ResponseEntity<?> removeSignupApprovalDelegation(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        UserResponse user = userManagementService.removeSignupApprovalDelegation(id, userEmail);
        return ResponseEntity.ok(user);
    }
}
