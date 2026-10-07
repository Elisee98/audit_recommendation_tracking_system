package com.rra.auth.dto;

import java.time.LocalDateTime;

public class UserResponse {

    private Long id;
    private String userId;
    private String email;
    private String fullName;
    private String phone;
    private String department;
    private String division;
    private String subUnit;
    private String role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean deleted;
    private Boolean signupApprovalDelegated;

    public UserResponse() {}

    public UserResponse(Long id, String userId, String email, String fullName, String phone, String department,
                        String division, String subUnit, String role, LocalDateTime createdAt, LocalDateTime updatedAt,
                        Boolean deleted, Boolean signupApprovalDelegated) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.phone = phone;
        this.department = department;
        this.division = division;
        this.subUnit = subUnit;
        this.role = role;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deleted = deleted;
        this.signupApprovalDelegated = signupApprovalDelegated;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }

    public String getSubUnit() { return subUnit; }
    public void setSubUnit(String subUnit) { this.subUnit = subUnit; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public Boolean getDeleted() { return deleted; }
    public void setDeleted(Boolean deleted) { this.deleted = deleted; }

    public Boolean getSignupApprovalDelegated() { return signupApprovalDelegated; }
    public void setSignupApprovalDelegated(Boolean signupApprovalDelegated) {
        this.signupApprovalDelegated = signupApprovalDelegated;
    }
}
