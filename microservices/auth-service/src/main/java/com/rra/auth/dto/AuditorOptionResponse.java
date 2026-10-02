package com.rra.auth.dto;

/**
 * Minimal person record for pickers that reference people (e.g. the
 * "Team(s) that Carried Out the Audit" selector on the recommendation form).
 */
public class AuditorOptionResponse {

    private Long id;
    private String userId;
    private String email;
    private String fullName;
    private String role;
    private String department;
    private String subUnit;

    public AuditorOptionResponse() {}

    public AuditorOptionResponse(Long id, String userId, String email, String fullName,
                                 String role, String department, String subUnit) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.role = role;
        this.department = department;
        this.subUnit = subUnit;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getSubUnit() { return subUnit; }
    public void setSubUnit(String subUnit) { this.subUnit = subUnit; }
}
