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
import org.springframework.web.client.RestTemplate;

@Component
public class UserClient {

    private static final Logger log = LoggerFactory.getLogger(UserClient.class);

    private final RestTemplate restTemplate;
    private final String authServiceUrl;

    public UserClient(RestTemplate restTemplate,
                      @Value("${auth.service.url:lb://auth-service}") String authServiceUrl) {
        this.restTemplate = restTemplate;
        this.authServiceUrl = authServiceUrl;
    }

    /**
     * Resolve a single user by email. Returns null when the auth-service is
     * unreachable or returns a non-2xx response (caller caches the fallback).
     */
    public Map<String, Object> findByEmail(String email, String authToken) {
        try {
            HttpHeaders headers = buildHeaders(authToken);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> resp = restTemplate.exchange(
                    authServiceUrl + "/api/users/service/email/{email}",
                    org.springframework.http.HttpMethod.GET,
                    entity,
                    Map.class,
                    email);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            // Surface auth-service's diagnostic body (case/db hints) — a plain
            // "404 Not Found" hides why an existing user row was not resolved.
            log.warn("UserClient.findByEmail({}) -> HTTP {}: {}", email, e.getStatusCode(),
                    e.getResponseBodyAsString());
        } catch (Exception e) {
            log.warn("UserClient.findByEmail({}) failed: {}", email, e.getMessage());
        }
        return null;
    }

    /**
     * All non-deleted users in a given department.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> findByDepartment(String department, String authToken) {
        try {
            HttpHeaders headers = buildHeaders(authToken);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<List> resp = restTemplate.exchange(
                    authServiceUrl + "/api/users/service/department/{department}",
                    org.springframework.http.HttpMethod.GET,
                    entity,
                    List.class,
                    department);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("UserClient.findByDepartment({}) failed: {}", department, e.getMessage());
        }
        return Collections.emptyList();
    }

    /**
     * All non-deleted users with a given role.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> findByRole(String role, String authToken) {
        try {
            HttpHeaders headers = buildHeaders(authToken);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<List> resp = restTemplate.exchange(
                    authServiceUrl + "/api/users/service/role/{role}",
                    org.springframework.http.HttpMethod.GET,
                    entity,
                    List.class,
                    role);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("UserClient.findByRole({}) failed: {}", role, e.getMessage());
        }
        return Collections.emptyList();
    }

    /**
     * Resolve a single user by the auth-service numeric id.
     */
    public Map<String, Object> findById(Long id, String authToken) {
        try {
            HttpHeaders headers = buildHeaders(authToken);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> resp = restTemplate.exchange(
                    authServiceUrl + "/api/users/{id}",
                    org.springframework.http.HttpMethod.GET,
                    entity,
                    Map.class,
                    id);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("UserClient.findById({}) failed: {}", id, e.getMessage());
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public List<String> findResponsibleAuditors(String department, String authToken) {
        try {
            HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
            ResponseEntity<List> response = restTemplate.exchange(
                    authServiceUrl + "/api/departments/{department}/responsible-auditors",
                    org.springframework.http.HttpMethod.GET, entity, List.class, department);
            return response.getBody() == null ? Collections.emptyList() : response.getBody();
        } catch (Exception e) {
            log.warn("UserClient.findResponsibleAuditors({}) failed: {}", department, e.getMessage());
            return Collections.emptyList();
        }
    }

    public boolean hasDelegatedAuthority(String email, String authority, String authToken) {
        try {
            HttpEntity<Void> entity = new HttpEntity<>(buildHeaders(authToken));
            ResponseEntity<Boolean> response = restTemplate.exchange(
                    authServiceUrl + "/api/users/service/delegations/{email}/{authority}",
                    org.springframework.http.HttpMethod.GET, entity, Boolean.class, email, authority);
            return Boolean.TRUE.equals(response.getBody());
        } catch (Exception e) {
            log.warn("UserClient.hasDelegatedAuthority failed for {}: {}", email, e.getMessage());
            return false;
        }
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
