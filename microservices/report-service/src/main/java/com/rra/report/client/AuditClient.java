package com.rra.report.client;

import java.util.Arrays;
import java.util.List;

import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.exception.AuditServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;

@Component
public class AuditClient {

    private static final Logger log = LoggerFactory.getLogger(AuditClient.class);

    private final RestTemplate restTemplate;

    @Value("${report.audit-service.base-url:lb://audit-service}")
    private String auditServiceBaseUrl;

    public AuditClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Fetch every recommendation from audit-service.
     *
     * <p>Transport/parse failures throw {@link AuditServiceUnavailableException}
     * (→ HTTP 502) instead of returning an empty list, so callers can tell
     * "source is down" apart from "genuinely zero rows". A 200 with an empty
     * body is the only case that legitimately yields {@code List.of()}.
     */
    @CircuitBreaker(name = "auditClient")
    public List<AuditRecommendationProjection> fetchAll(String authToken) {
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authToken != null && !authToken.isBlank()) {
                headers.setBearerAuth(authToken.replace("Bearer ", ""));
            }
            ResponseEntity<List<AuditRecommendationProjection>> response = restTemplate.exchange(
                    auditServiceBaseUrl + "/api/audit-recommendations",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {});
            return response.getBody() != null ? response.getBody() : List.of();
        } catch (RestClientException e) {
            log.error("audit-service unreachable: {}", e.getMessage());
            throw new AuditServiceUnavailableException(
                    "Audit service is currently unavailable. Dashboard and export data cannot be loaded — please try again shortly.",
                    e);
        } catch (Exception e) {
            log.error("Failed to parse recommendations from audit-service: {}", e.getMessage());
            throw new AuditServiceUnavailableException(
                    "Audit service returned an invalid response. Dashboard and export data cannot be loaded — please try again shortly.",
                    e);
        }
    }

    public List<AuditRecommendationProjection> fetchByDepartment(String department, String authToken) {
        List<AuditRecommendationProjection> all = fetchAll(authToken);
        if (department == null || department.isBlank() || "ALL".equalsIgnoreCase(department)) {
            return all;
        }
        return all.stream()
                .filter(r -> department.equalsIgnoreCase(r.getResponsibleDepartment()))
                .toList();
    }
}