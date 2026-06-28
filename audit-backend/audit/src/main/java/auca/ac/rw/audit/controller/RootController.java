package auca.ac.rw.audit.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class RootController {

    @GetMapping({"/", "/api"})
    public ResponseEntity<Map<String, Object>> apiInfo() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "UP");
        response.put("message", "Audit Management System API is running");
        response.put("frontend", "http://localhost:3000");
        response.put("health", "http://localhost:8080/health");
        response.put("endpoints", Map.of(
                "auth", "/api/auth/login, /api/auth/signup",
                "recommendations", "/api/audit-recommendations",
                "reports", "/api/reports",
                "users", "/api/users"
        ));
        return ResponseEntity.ok(response);
    }
}
