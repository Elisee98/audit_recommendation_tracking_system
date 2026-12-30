package com.rra.auth.controller;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.rra.auth.dto.AuditorOptionResponse;
import com.rra.auth.dto.CreateUserRequest;
import com.rra.auth.dto.PasswordResetRequest;
import com.rra.auth.dto.RejectSignupRequestRequest;
import com.rra.auth.dto.SignupRequestResponse;
import com.rra.auth.dto.UserResponse;
import com.rra.auth.dto.UserUpdateRequest;
import com.rra.auth.model.User;
import com.rra.auth.security.CurrentUser;
import com.rra.auth.service.UserManagementService;

@RestController
@RequestMapping("/api/users")
public class UserManagerController {

    private final UserManagementService userManagementService;

    public UserManagerController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers(@CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getAllUsers(actor));
    }

    @GetMapping("/auditors")
    public ResponseEntity<List<AuditorOptionResponse>> getAuditors(@CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getAuditorOptions(actor));
    }

    @GetMapping("/auditors")
    public ResponseEntity<List<AuditorOptionResponse>> getAuditors(@CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getAuditorOptions(actor));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.me(actor));
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<UserResponse> getUserByEmail(@PathVariable String email, @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getUserByEmail(email, actor));
    }

    @GetMapping("/service/email/{email}")
    public ResponseEntity<UserResponse> getUserByEmailForService(@PathVariable String email) {
        return ResponseEntity.ok(userManagementService.getUserByEmailForService(email));
    }

    @GetMapping("/service/role/{role}")
    public ResponseEntity<List<UserResponse>> getUsersByRole(@PathVariable String role,
                                                             @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getUsersByRole(role, actor));
    }

    @GetMapping("/service/department/{department}")
    public ResponseEntity<List<UserResponse>> getUsersByDepartment(@PathVariable String department,
                                                                   @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getUsersByDepartment(department, actor));
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id, @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getUserById(id, actor));
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request,
                                                   @CurrentUser User actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userManagementService.createUser(request, actor));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id,
                                                   @Valid @RequestBody UserUpdateRequest request,
                                                   @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.updateUser(id, request, actor));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id, @CurrentUser User actor) {
        userManagementService.deleteUser(id, actor);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/activate")
    public ResponseEntity<Map<String, String>> activateUser(@PathVariable Long id, @CurrentUser User actor) {
        userManagementService.activateUser(id, actor);
        return ResponseEntity.ok(Map.of("message", "User account re-enabled"));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@PathVariable Long id,
                                                             @Valid @RequestBody PasswordResetRequest request,
                                                             @CurrentUser User actor) {
        boolean emailSent = userManagementService.resetPassword(id, request.getReason(), actor);
        String message = emailSent
                ? "Password reset successfully. Temporary password emailed to the user."
                : "Password was reset, but the temporary password email could not be sent. "
                        + "Contact the user and provide the temporary password through a secure channel.";
        return ResponseEntity.ok(Map.of("message", message, "emailSent", String.valueOf(emailSent)));
    }

    @GetMapping("/signup-requests")
    public ResponseEntity<List<SignupRequestResponse>> getPendingSignupRequests(@CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.getPendingSignupRequests(actor));
    }

    @PostMapping("/signup-requests/{id}/approve")
    public ResponseEntity<UserResponse> approveSignupRequest(@PathVariable Long id, @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.approveSignupRequest(id, actor));
    }

    @PostMapping("/signup-requests/{id}/reject")
    public ResponseEntity<Map<String, String>> rejectSignupRequest(@PathVariable Long id,
                                                                   @Valid @RequestBody RejectSignupRequestRequest request,
                                                                   @CurrentUser User actor) {
        userManagementService.rejectSignupRequest(id, request.getReason(), actor);
        return ResponseEntity.ok(Map.of("message", "Signup request rejected"));
    }

    @PutMapping("/{id}/signup-approval-delegation")
    public ResponseEntity<UserResponse> delegateSignupApproval(@PathVariable Long id, @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.delegateSignupApproval(id, actor));
    }

    @DeleteMapping("/{id}/signup-approval-delegation")
    public ResponseEntity<UserResponse> removeSignupApprovalDelegation(@PathVariable Long id, @CurrentUser User actor) {
        return ResponseEntity.ok(userManagementService.removeSignupApprovalDelegation(id, actor));
    }
}
