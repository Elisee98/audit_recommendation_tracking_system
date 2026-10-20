package com.rra.audit.service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.rra.audit.client.UserClient;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;

/**
 * Resolves the acting user's identity from auth-service via {@link UserClient},
 * with a per-process cache for offline/resilience fallback.
 * The audit-service owns no users table; identity is read across the REST boundary.
 */
@Component
public class CurrentUserContext {

    private static final Logger log = LoggerFactory.getLogger(CurrentUserContext.class);

    private final UserClient userClient;
    private final ConcurrentHashMap<String, UserInfo> cache = new ConcurrentHashMap<>();

    public CurrentUserContext(UserClient userClient) {
        this.userClient = userClient;
    }

    /**
     * Resolve identity for {@code email}.  Returns a {@link UserInfo} snapshot.
     * If the auth-service is unreachable, returns the best cached value.
     *
     * @param email     the acting user's email (from JWT subject)
     * @param authToken the full bearer token to forward to auth-service
     * @throws ResourceNotFoundException when the email is unknown and no cache exists
     */
    public UserInfo requireUser(String email, String authToken) {
        if (email == null || email.isBlank()) {
            throw new ResourceNotFoundException("No authenticated user email provided");
        }
        Optional<UserInfo> resolved = fetchOrCache(email, authToken);
        return resolved.orElseThrow(() ->
                new ResourceNotFoundException("User not found in auth-service: " + email));
    }

    /**
     * Non-throwing variant; returns {@code empty} only when the user truly cannot
     * be resolved (auth-service down + nothing cached).
     */
    public Optional<UserInfo> findUserOrNull(String email, String authToken) {
        if (email == null || email.isBlank()) return Optional.empty();
        return fetchOrCache(email, authToken);
    }

    /**
     * Resolve a user by the auth-service numeric id (used when a department
     * director assigns auditees by id). Not cached; errors return {@code empty}.
     */
    public Optional<UserInfo> findUserByIdOrNull(Long id, String authToken) {
        if (id == null) return Optional.empty();
        Map<String, Object> raw = userClient.findById(id, authToken);
        if (raw != null) {
            return Optional.of(mapRaw(raw));
        }
        return Optional.empty();
    }

    /** Shared raw-map -> UserInfo converter (also used by notification recipient resolution). */
    public static UserInfo fromMap(Map<String, Object> raw) {
        UserInfo info = new UserInfo();
        info.setId(raw.get("id") != null ? ((Number) raw.get("id")).longValue() : null);
        info.setUserId((String) raw.get("userId"));
        info.setFullName((String) raw.get("fullName"));
        info.setEmail((String) raw.get("email"));
        info.setPhone((String) raw.get("phone"));
        info.setDepartment((String) raw.get("department"));
        info.setSubUnit((String) raw.get("subUnit"));
        String roleName = (String) raw.get("role");
        if (roleName != null) {
            try {
                info.setRole(Role.valueOf(roleName.toUpperCase()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        info.setSignupApprovalDelegated(Boolean.TRUE.equals(raw.get("signupApprovalDelegated")));
        return info;
    }

    // ------------------------------------------------------------------
    // Internal
    // ------------------------------------------------------------------

    private Optional<UserInfo> fetchOrCache(String email, String authToken) {
        String key = email.toLowerCase().trim();
        Map<String, Object> raw = userClient.findByEmail(key, authToken);
        if (raw != null) {
            UserInfo info = mapRaw(raw);
            cache.put(key, info);
            return Optional.of(info);
        }
        // Fallback to stale cache when auth-service is unreachable
        UserInfo cached = cache.get(key);
        if (cached != null) {
            log.debug("Using cached identity for {} (auth-service unavailable)", key);
            return Optional.of(cached);
        }
        return Optional.empty();
    }

    private UserInfo mapRaw(Map<String, Object> raw) {
        return fromMap(raw);
    }
}
