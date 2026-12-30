package com.rra.audit.client;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;

/**
 * Read-only view of auth-service users, resolved over the Eureka load-balanced
 * REST boundary.
 *
 * <p>Resilience: every lookup is guarded by a Resilience4j circuit breaker and a
 * bounded retry (see {@code resilience4j.*} in application.properties). When
 * auth-service is slow or unavailable the call fails fast and the matching
 * {@code *Fallback} method returns exactly what the previous inline
 * {@code catch (Exception)} blocks returned — {@code null}, an empty list, or
 * {@code false} — so callers keep their existing behaviour. 4xx client errors
 * are ignored by the breaker configuration so an expected 404 (unknown user)
 * never trips it.
 */
@Component
public class UserClient {

    private static final Logger log = LoggerFactory.getLogger(UserClient.class);

    private static final String CB = "userClient";

    private final RestTemplate restTemplate;
    private final String authServiceUrl;

    public UserClient(RestTemplate restTemplate,
                      @Value("${auth.service.url:lb://auth-service}") String authServiceUrl) {
        this.restTemplate = restTemplate;
        this.authServiceUrl = authServiceUrl;
    }

    /** Resolve a single user by email; {@code null} when unknown or unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "findByEmailFallback")
    @Retry(name = CB)
    public Map<String, Object> findByEmail(String email, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<Map> resp = restTemplate.exchange(
                authServiceUrl + "/api/users/service/email/{email}",
                org.springframework.http.HttpMethod.GET,
                entity,
                Map.class,
                email);
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            return resp.getBody();
        }
        return null;
    }

    /** All non-deleted users in a department; empty when unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "findByDepartmentFallback")
    @Retry(name = CB)
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> findByDepartment(String department, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<List> resp = restTemplate.exchange(
                authServiceUrl + "/api/users/service/department/{department}",
                org.springframework.http.HttpMethod.GET,
                entity,
                List.class,
                department);
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            return resp.getBody();
        }
        return Collections.emptyList();
    }

    /** All non-deleted users with a role; empty when unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "findByRoleFallback")
    @Retry(name = CB)
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> findByRole(String role, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<List> resp = restTemplate.exchange(
                authServiceUrl + "/api/users/service/role/{role}",
                org.springframework.http.HttpMethod.GET,
                entity,
                List.class,
                role);
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            return resp.getBody();
        }
        return Collections.emptyList();
    }

    /** Resolve a single user by numeric id; {@code null} when unknown or unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "findByIdFallback")
    @Retry(name = CB)
    public Map<String, Object> findById(Long id, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<Map> resp = restTemplate.exchange(
                authServiceUrl + "/api/users/{id}",
                org.springframework.http.HttpMethod.GET,
                entity,
                Map.class,
                id);
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            return resp.getBody();
        }
        return null;
    }

    /** Responsible auditors for a department; empty when none or unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "findResponsibleAuditorsFallback")
    @Retry(name = CB)
    @SuppressWarnings("unchecked")
    public List<String> findResponsibleAuditors(String department, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<List> response = restTemplate.exchange(
                authServiceUrl + "/api/departments/{department}/responsible-auditors",
                org.springframework.http.HttpMethod.GET, entity, List.class, department);
        return response.getBody() == null ? Collections.emptyList() : response.getBody();
    }

    /** Whether a user holds a delegated authority; {@code false} when unavailable. */
    @CircuitBreaker(name = CB, fallbackMethod = "hasDelegatedAuthorityFallback")
    @Retry(name = CB)
    public boolean hasDelegatedAuthority(String email, String authority, String authToken) {
        HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
        ResponseEntity<Boolean> response = restTemplate.exchange(
                authServiceUrl + "/api/users/service/delegations/{email}/{authority}",
                org.springframework.http.HttpMethod.GET, entity, Boolean.class, email, authority);
        return Boolean.TRUE.equals(response.getBody());
    }

    // ------------------------------------------------------------------
    // Fallbacks — reproduce the previous inline catch behaviour exactly.
    // ------------------------------------------------------------------

    Map<String, Object> findByEmailFallback(String email, String authToken, Throwable ex) {
        if (ex instanceof HttpClientErrorException http) {
            // Surface auth-service's diagnostic body (case/db hints) — a plain
            // "404 Not Found" hides why an existing user row was not resolved.
            log.warn("UserClient.findByEmail({}) -> HTTP {}: {}", email, http.getStatusCode(),
                    http.getResponseBodyAsString());
        } else {
            log.warn("UserClient.findByEmail({}) failed: {}", email, ex.getMessage());
        }
        return null;
    }

    List<Map<String, Object>> findByDepartmentFallback(String department, String authToken, Throwable ex) {
        log.warn("UserClient.findByDepartment({}) failed: {}", department, ex.getMessage());
        return Collections.emptyList();
    }

    List<Map<String, Object>> findByRoleFallback(String role, String authToken, Throwable ex) {
        log.warn("UserClient.findByRole({}) failed: {}", role, ex.getMessage());
        return Collections.emptyList();
    }

    Map<String, Object> findByIdFallback(Long id, String authToken, Throwable ex) {
        log.warn("UserClient.findById({}) failed: {}", id, ex.getMessage());
        return null;
    }

    List<String> findResponsibleAuditorsFallback(String department, String authToken, Throwable ex) {
        log.warn("UserClient.findResponsibleAuditors({}) failed: {}", department, ex.getMessage());
        return Collections.emptyList();
    }

    boolean hasDelegatedAuthorityFallback(String email, String authority, String authToken, Throwable ex) {
        log.warn("UserClient.hasDelegatedAuthority failed for {}: {}", email, ex.getMessage());
        return false;
    }

    private HttpHeaders buildHeaders(String authToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (authToken != null) {
            String bearer = authToken.startsWith("Bearer ") ? authToken : "Bearer " + authToken;
            headers.set("Authorization", bearer);
        }
        return headers;
    }
}
