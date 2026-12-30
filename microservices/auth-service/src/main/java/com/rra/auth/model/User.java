package com.rra.auth.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String userId;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(name = "full_name")
    private String fullName;

    private String phone;

    @Column(nullable = false)
    private String password;

    @Column(name = "department")
    private String department;

    @Column(name = "division", length = 120)
    private String division;

    @Column(name = "sub_unit", length = 120)
    private String subUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role = Role.DEPARTMENTAL_STAFF;

    @Column(name = "is_temp_password")
    private Boolean isTempPassword = false;

    @Column(name = "otp_enabled")
    private Boolean otpEnabled = true;

    @Column(name = "is_deleted")
    private Boolean isDeleted = false;

    @Column(name = "signup_approval_delegated")
    private Boolean signupApprovalDelegated = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum Role {
        INTERNAL_AUDITOR, QMS_AUDITOR, DIRECTOR_IA, TEAM_LEADER_QMS,
        DEPARTMENTAL_STAFF, DIRECTOR, ASSISTANT_COMMISSIONER, COMMISSIONER,
        COMMISSIONER_GENERAL, ADMIN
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

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }

    public String getSubUnit() { return subUnit; }
    public void setSubUnit(String subUnit) { this.subUnit = subUnit; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public Boolean getIsTempPassword() { return isTempPassword; }
    public void setIsTempPassword(Boolean isTempPassword) { this.isTempPassword = isTempPassword; }

    public Boolean getOtpEnabled() { return otpEnabled; }
    public void setOtpEnabled(Boolean otpEnabled) { this.otpEnabled = otpEnabled; }

    public Boolean getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Boolean isDeleted) { this.isDeleted = isDeleted; }

    public Boolean getSignupApprovalDelegated() { return signupApprovalDelegated; }
    public void setSignupApprovalDelegated(Boolean signupApprovalDelegated) { this.signupApprovalDelegated = signupApprovalDelegated; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
