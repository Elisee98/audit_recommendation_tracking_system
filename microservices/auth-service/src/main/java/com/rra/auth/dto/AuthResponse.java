package com.rra.auth.dto;

public class AuthResponse {

    private Long id;
    private String userId;
    private String email;
    private String phone;
    private String department;
    private String division;
    private String subUnit;
    private String role;
    private String message;
    private Boolean isTempPassword;
    private String token;
    private Boolean signupApprovalDelegated;

    public AuthResponse() {}

    public AuthResponse(Long id, String userId, String email, String phone, String department,
                        String subUnit, String role, String message, Boolean isTempPassword,
                        String token, Boolean signupApprovalDelegated) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.phone = phone;
        this.department = department;
        this.subUnit = subUnit;
        this.role = role;
        this.message = message;
        this.isTempPassword = isTempPassword;
        this.token = token;
        this.signupApprovalDelegated = signupApprovalDelegated;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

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

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Boolean getIsTempPassword() { return isTempPassword; }
    public void setIsTempPassword(Boolean isTempPassword) { this.isTempPassword = isTempPassword; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public Boolean getSignupApprovalDelegated() { return signupApprovalDelegated; }
    public void setSignupApprovalDelegated(Boolean signupApprovalDelegated) {
        this.signupApprovalDelegated = signupApprovalDelegated;
    }
}
