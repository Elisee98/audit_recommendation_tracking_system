package com.rra.auth.service;

import com.rra.auth.exception.ResourceNotFoundException;
import com.rra.auth.model.User;
import com.rra.auth.repository.UserRepository;
import org.springframework.stereotype.Service;

/**
 * Unambiguous way to resolve the authenticated caller from the JWT subject.
 * Mirrors the monolith {@code CurrentUserContext}.
 */
@Service
public class CurrentUserContext {

    private final UserRepository userRepository;

    public CurrentUserContext(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    public User requireUserIgnoreCase(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    public User findUserOrNull(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email)).orElse(null);
    }
}