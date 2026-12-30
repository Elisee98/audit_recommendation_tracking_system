package com.rra.report.client;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Read-only identity lookup against auth-service for the Summary Matrix.
 * JWT carries only role + department, so subUnit (unit scope) is resolved
 * here from the verified user record — never from URL/query/body input.
 */
@Component
public class UserLookupClient {

    private static final Logger log = LoggerFactory.getLogger(UserLookupClient.class);

    private final RestTemplate restTemplate;

    @Value("${report.auth-service.base-url:lb://auth-service}")
    private String authServiceBaseUrl;

    public UserLookupClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /** Full auth-service user map, or null when unknown/unreachable (fail-closed). */
    public Map<String, Object> findByEmail(String email, String authToken) {
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authToken != null && !authToken.isBlank()) {
                headers.setBearerAuth(authToken.replace("Bearer ", ""));
            }
            ResponseEntity<Map> resp = restTemplate.exchange(
                    authServiceBaseUrl + "/api/users/service/email/{email}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class,
                    email);
            if (resp.getStatusCode().is2xxSuccessful()) return resp.getBody();
            return null;
        } catch (Exception e) {
            log.warn("User lookup failed for {}: {}", email, e.getMessage());
            return null;
        }
    }
}
