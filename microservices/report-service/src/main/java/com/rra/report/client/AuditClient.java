package com.rra.report.client;

import java.util.Arrays;
import java.util.List;

import com.rra.report.dto.AuditRecommendationProjection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class AuditClient {

    private static final Logger log = LoggerFactory.getLogger(AuditClient.class);

    private final RestTemplate restTemplate;

    @Value("${report.audit-service.base-url:lb://audit-service}")
    private String auditServiceBaseUrl;

    public AuditClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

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
        } catch (Exception e) {
            log.error("Failed to fetch recommendations from audit-service: {}", e.getMessage());
            return List.of();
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