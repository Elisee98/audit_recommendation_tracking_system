package com.rra.auth.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.rra.auth.model.DepartmentResponsibleAuditor;
import com.rra.auth.model.User;
import com.rra.auth.repository.DepartmentResponsibleAuditorRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/departments/{department}/responsible-auditors")
public class DepartmentAuditorController {
    private final DepartmentResponsibleAuditorRepository assignments;
    private final UserRepository users;
    public DepartmentAuditorController(DepartmentResponsibleAuditorRepository assignments, UserRepository users) {
        this.assignments = assignments; this.users = users;
    }
    @GetMapping public List<String> list(@PathVariable String department, @CurrentUser User actor) {
        return assignments.findByDepartmentIgnoreCaseAndActiveTrue(department).stream()
                .map(DepartmentResponsibleAuditor::getAuditorEmail).collect(Collectors.toList());
    }

    private boolean canManageAssignments(User actor) {
        return actor != null
                && (actor.getRole() == User.Role.ADMIN || actor.getRole() == User.Role.DIRECTOR_IA);
    }

    @PutMapping public ResponseEntity<?> assign(@PathVariable String department, @RequestBody Map<String,String> body,
                                               @CurrentUser User actor) {
        if (!canManageAssignments(actor)) return ResponseEntity.status(403).build();
        String email = body.get("auditorEmail");
        User auditor = users.findByEmailIgnoreCase(email == null ? "" : email).orElse(null);
        if (auditor == null || Boolean.TRUE.equals(auditor.getIsDeleted()) ||
                (auditor.getRole() != User.Role.INTERNAL_AUDITOR && auditor.getRole() != User.Role.QMS_AUDITOR))
            return ResponseEntity.badRequest().body(Map.of("message", "Select an active auditor account"));
        DepartmentResponsibleAuditor assignment = assignments
                .findByDepartmentIgnoreCaseAndAuditorEmailIgnoreCase(department, email)
                .orElseGet(DepartmentResponsibleAuditor::new);
        assignment.setDepartment(department.trim()); assignment.setAuditorEmail(auditor.getEmail());
        assignment.setAssignedBy(actor.getEmail()); assignment.setActive(true); assignments.save(assignment);
        return ResponseEntity.ok(Map.of("department", department, "auditorEmail", auditor.getEmail()));
    }
    @DeleteMapping("/{email}") public ResponseEntity<?> remove(@PathVariable String department, @PathVariable String email,
                                                                  @CurrentUser User actor) {
        if (!canManageAssignments(actor)) return ResponseEntity.status(403).build();
        assignments.findByDepartmentIgnoreCaseAndAuditorEmailIgnoreCase(department, email).ifPresent(a -> {
            a.setActive(false); assignments.save(a);
        });
        return ResponseEntity.noContent().build();
    }
}
