package com.rra.audit.service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import com.rra.audit.client.UserClient;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;

/**
 * Resolves the acting user's identity from auth-service via {@link UserClient},
 * with a TTL-bounded per-process cache for offline/resilience fallback.
 * The audit-service owns no users table; identity is read across the REST boundary.
 *
 * <p>Cache entries expire after {@value #CACHE_TTL_MS} milliseconds so that
 * role/department changes in auth-service are reflected within the TTL window
 * instead of granting stale permissions indefinitely.
 */
@Component
public class CurrentUserContext {

    private static final Logger log = LoggerFactory.getLogger(CurrentUserContext.class);

    /** Cache TTL: 5 minutes. Stale identities are re-fetched from auth-service. */
    private static final long CACHE_TTL_MS = 5 * 60 * 1000;

    private final UserClient userClient;
    private final ConcurrentHashMap<String, UserInfo> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> cacheTimestamps = new ConcurrentHashMap<>();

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

    /**
     * Invalidates the cached identity for {@code email}, forcing the next
     * {@link #requireUser} call to re-fetch from auth-service. Called after
     * user role/department/password changes.
     */
    public void invalidateCache(String email) {
        if (email == null || email.isBlank()) return;
        String key = email.toLowerCase().trim();
        cache.remove(key);
        cacheTimestamps.remove(key);
        log.debug("Invalidated cached identity for {}", key);
    }

    private Optional<UserInfo> fetchOrCache(String email, String authToken) {
        String key = email.toLowerCase().trim();
        Map<String, Object> raw = userClient.findByEmail(key, authToken);
        if (raw != null) {
            UserInfo info = mapRaw(raw);
            cache.put(key, info);
            cacheTimestamps.put(key, System.currentTimeMillis());
            return Optional.of(info);
        }
        // Fallback to cache when auth-service is unreachable — only if not expired
        UserInfo cached = cache.get(key);
        if (cached != null && !isExpired(key)) {
            log.debug("Using cached identity for {} (auth-service unavailable)", key);
            return Optional.of(cached);
        }
        if (cached != null) {
            // Entry expired — evict so it isn't served again
            cache.remove(key);
            cacheTimestamps.remove(key);
            log.debug("Cached identity for {} expired (TTL={} ms)", key, CACHE_TTL_MS);
        }
        return Optional.empty();
    }

    private boolean isExpired(String key) {
        Long ts = cacheTimestamps.get(key);
        if (ts == null) return true;
        return (System.currentTimeMillis() - ts) > CACHE_TTL_MS;
    }

    private UserInfo mapRaw(Map<String, Object> raw) {
        return fromMap(raw);
    }
}
