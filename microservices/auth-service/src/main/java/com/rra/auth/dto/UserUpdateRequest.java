package com.rra.auth.dto;

import com.rra.auth.model.User;
import jakarta.validation.constraints.Email;

public class UserUpdateRequest {

    private String userId;

    @Email(message = "Invalid email format")
    private String email;

    private String phone;

    private String department;

    private String subUnit;

    private User.Role role;

    private String password;

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getSubUnit() { return subUnit; }
    public void setSubUnit(String subUnit) { this.subUnit = subUnit; }

    public User.Role getRole() { return role; }
    public void setRole(User.Role role) { this.role = role; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}