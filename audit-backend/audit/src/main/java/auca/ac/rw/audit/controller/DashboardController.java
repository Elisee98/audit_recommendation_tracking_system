package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.DashboardStatsResponse;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DashboardController {
    private final DashboardService dashboardService;
    private final UserRepository userRepository;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponse> getDashboardStats(
            @RequestParam(required = false) String department,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        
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

