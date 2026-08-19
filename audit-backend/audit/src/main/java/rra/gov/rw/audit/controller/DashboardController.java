package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.DashboardStatsResponse;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import rra.gov.rw.audit.security.CurrentUser;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;
    private final UserRepository userRepository;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponse> getDashboardStats(
            @RequestParam(required = false) String department,
            @CurrentUser String userEmail) {
        
        // If user email is provided, check their role and enforce department restriction
        if (userEmail != null && !userEmail.isEmpty()) {
            User user = userRepository.findByEmail(userEmail).orElse(null);
            
            if (user != null) {
                // Departmental users are scoped to their own department; auditors/directors see all.
                if (user.getRole() == Role.DEPARTMENTAL_STAFF) {
                    if (user.getDepartment() != null && !user.getDepartment().isEmpty()) {
                        department = user.getDepartment();
                    }
                }
            }
        }
        
        DashboardStatsResponse stats = dashboardService.getDashboardStats(department, userEmail);
        return ResponseEntity.ok(stats);
    }
}

