package com.rra.audit.model;

/**
 * Lightweight identity snapshot resolved from auth-service for the acting user.
 * The audit-service owns no users table; identity is read across the REST boundary.
 */
public class UserInfo {

    private Long id;
    private String userId;
    private String fullName;
    private String email;
    private String phone;
    private String department;
    private String subUnit;
    private Role role;
    private Boolean signupApprovalDelegated;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getSubUnit() {
        return subUnit;
    }

    public void setSubUnit(String subUnit) {
        this.subUnit = subUnit;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Boolean getSignupApprovalDelegated() {
        return signupApprovalDelegated;
    }

    public void setSignupApprovalDelegated(Boolean signupApprovalDelegated) {
        this.signupApprovalDelegated = signupApprovalDelegated;
    }
}
