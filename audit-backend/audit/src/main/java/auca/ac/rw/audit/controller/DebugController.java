package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/debug")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DebugController {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/users")
    public String getAllUsers() {
        List<User> users = userRepository.findAll();
        StringBuilder result = new StringBuilder("Users in database:\n");
        for (User user : users) {
            result.append("ID: ").append(user.getId())
                  .append(", Email: ").append(user.getEmail())
                  .append(", Role: ").append(user.getRole())
                  .append(", Phone: ").append(user.getPhone())
                  .append("\n");
        }
        return result.toString();
    }

    @GetMapping("/user/{email}")
    public User getUserByEmail(@PathVariable String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    @GetMapping("/reset-admin")
    public String resetAdminPassword() {
        try {
            User admin = userRepository.findByEmail("admin@rra.gov.rw")
                .orElseThrow(() -> new RuntimeException("Admin not found"));
            
            // Set password to "admin123" using proper encoding
            admin.setPassword(passwordEncoder.encode("admin123"));
            userRepository.save(admin);
            
            return "Admin password reset to: admin123";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }
}