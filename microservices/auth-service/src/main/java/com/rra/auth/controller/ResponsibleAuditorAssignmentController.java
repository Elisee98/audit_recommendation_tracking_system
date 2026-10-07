package com.rra.auth.controller;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.rra.auth.dto.ResponsibleAuditorAssignmentResponse;
import com.rra.auth.model.DepartmentResponsibleAuditor;
import com.rra.auth.model.User;
import com.rra.auth.repository.DepartmentResponsibleAuditorRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin overview of department → responsible auditor assignments.
 *
 * <p>Separate from {@link DepartmentAuditorController} so the per-department
 * paths stay untouched; this reads them all in one request instead of the admin
 * page fetching every department in turn.
 */
@RestController
@RequestMapping("/api/departments/responsible-auditors")
public class ResponsibleAuditorAssignmentController {

    private final DepartmentResponsibleAuditorRepository assignments;
    private final UserRepository users;

    public ResponsibleAuditorAssignmentController(DepartmentResponsibleAuditorRepository assignments,
                                                  UserRepository users) {
        this.assignments = assignments;
        this.users = users;
    }

    @GetMapping
    public ResponseEntity<List<ResponsibleAuditorAssignmentResponse>> listAll(@CurrentUser User actor) {
        if (actor.getRole() != User.Role.ADMIN) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(assignments.findByActiveTrueOrderByDepartmentAsc().stream()
                .map(this::toResponse)
                .collect(Collectors.toList()));
    }

    private ResponsibleAuditorAssignmentResponse toResponse(DepartmentResponsibleAuditor assignment) {
        String name = null;
        if (assignment.getAuditorEmail() != null) {
            Optional<User> auditor = users.findByEmailIgnoreCase(assignment.getAuditorEmail());
            if (auditor.isPresent()) {
                User u = auditor.get();
                name = u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUserId();
            }
        }
        return new ResponsibleAuditorAssignmentResponse(
                assignment.getDepartment(),
                assignment.getAuditorEmail(),
                name,
                assignment.getAssignedBy(),
                assignment.getAssignedAt());
    }
}