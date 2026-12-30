package com.rra.evidence.client;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;

/**
 * Minimal read-only view of an audit recommendation.
 *
 * <p>The evidence upload flow needs the recommendation's <em>responsible
 * department</em> (not the uploader's department) so evidence notifications reach
 * the auditors actually responsible for that department. Before this client the
 * fan-out keyed off the uploader's own department, which sent notifications to
 * the wrong team whenever an auditor uploaded appendix evidence.
 *
 * <p>Every lookup is best-effort: on failure {@link #findResponsibleDepartment}
 * returns {@code null} and the caller falls back to the uploader's department.
 */
@Component
public class AuditRecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(AuditRecommendationClient.class);

    private final RestTemplate restTemplate;
    private final String auditServiceUrl;

    public AuditRecommendationClient(RestTemplate restTemplate,
                                     @Value("${audit.service.url:lb://audit-service}") String auditServiceUrl) {
        this.restTemplate = restTemplate;
        this.auditServiceUrl = auditServiceUrl;
    }

    /**
     * The department responsible for the given recommendation, or {@code null}
     * when the recommendation is unknown or the lookup fails.
     */
    @CircuitBreaker(name = "recommendationClient", fallbackMethod = "findResponsibleDepartmentFallback")
    public String findResponsibleDepartment(Long recommendationId, String authToken) {
        if (recommendationId == null) return null;
        ResponseEntity<Map> response = restTemplate.exchange(
                auditServiceUrl + "/api/audit-recommendations/" + recommendationId,
                HttpMethod.GET, new HttpEntity<>(headers(authToken)), Map.class);
        Map<String, Object> body = response.getBody();
        if (body == null || !response.getStatusCode().is2xxSuccessful()) return null;
        Object department = body.get("responsibleDepartment");
        return department == null ? null : department.toString();
    }

    /**
     * Human-readable recommendation reference (e.g. {@code REC/2026/001}) used to
     * tie an evidence notification back to its recommendation, or {@code null}.
     */
    @CircuitBreaker(name = "recommendationClient", fallbackMethod = "findRecommendationNumberFallback")
    public String findRecommendationNumber(Long recommendationId, String authToken) {
        if (recommendationId == null) return null;
        ResponseEntity<Map> response = restTemplate.exchange(
                auditServiceUrl + "/api/audit-recommendations/" + recommendationId,
                HttpMethod.GET, new HttpEntity<>(headers(authToken)), Map.class);
        Map<String, Object> body = response.getBody();
        if (body == null || !response.getStatusCode().is2xxSuccessful()) return null;
        Object number = body.get("recommendationNumber");
        return number == null ? null : number.toString();
    }

    /**
     * Whether the recommendation has already been dispatched to its department.
     * Pre-dispatch (creation-time) attachments must stay silent — the department
     * does not know the record yet, so an "evidence uploaded" notice at create
     * time is the wrong workflow stage. Lookup failures fail open so a real
     * post-dispatch upload never loses its notification.
     */
    @CircuitBreaker(name = "recommendationClient", fallbackMethod = "isDispatchedFallback")
    public boolean isDispatched(Long recommendationId, String authToken) {
        if (recommendationId == null) return false;
        ResponseEntity<Map> response = restTemplate.exchange(
                auditServiceUrl + "/api/audit-recommendations/" + recommendationId,
                HttpMethod.GET, new HttpEntity<>(headers(authToken)), Map.class);
        Map<String, Object> body = response.getBody();
        if (body == null || !response.getStatusCode().is2xxSuccessful()) return false;
        return body.get("dispatchedAt") != null;
    }

    // ------------------------------------------------------------------
    // Fallbacks — reproduce the previous inline catch behaviour exactly.
    // ------------------------------------------------------------------

    boolean isDispatchedFallback(Long recommendationId, String authToken, Throwable exception) {
        log.warn("Could not resolve dispatch state for recommendation {}: {}",
                recommendationId, exception.getMessage());
        return true;
    }

    String findResponsibleDepartmentFallback(Long recommendationId, String authToken, Throwable exception) {
        log.warn("Could not resolve responsible department for recommendation {}: {}",
                recommendationId, exception.getMessage());
        return null;
    }

    String findRecommendationNumberFallback(Long recommendationId, String authToken, Throwable exception) {
        log.warn("Could not resolve recommendation number for {}: {}",
                recommendationId, exception.getMessage());
        return null;
    }

    private HttpHeaders headers(String authToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        if (authToken != null) {
            String bearer = authToken.startsWith("Bearer ") ? authToken : "Bearer " + authToken;
            headers.set("Authorization", bearer);
        }
        return headers;
    }
}