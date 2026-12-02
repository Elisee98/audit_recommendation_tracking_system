package com.rra.report.client;

import com.rra.report.dto.DepartmentResponseProjection;
import com.rra.report.exception.ReportExportDataUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class DepartmentResponseClient {

    private final RestTemplate restTemplate;

    @Value("${report.audit-service.base-url:lb://audit-service}")
    private String auditServiceBaseUrl;

    public DepartmentResponseClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public DepartmentResponseProjection findLatestByRecommendationId(Long recommendationId, String authToken) {
        try {
            ResponseEntity<DepartmentResponseProjection> response = restTemplate.exchange(
                    auditServiceBaseUrl + "/api/department-responses/recommendation/{recommendationId}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authToken)),
                    new ParameterizedTypeReference<>() {},
                    recommendationId);
            return response.getBody();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 403 || e.getStatusCode().value() == 401) {
                throw new AccessDeniedException(
                        "You are not authorized to include department responses in this export.", e);
            }
            throw new ReportExportDataUnavailableException(
                    "The department response could not be loaded for the report export.", e);
        } catch (RestClientException e) {
            throw new ReportExportDataUnavailableException(
                    "The department response service is unavailable for the report export.", e);
        }
    }

    private HttpHeaders headers(String authToken) {
        HttpHeaders headers = new HttpHeaders();
        if (authToken != null && !authToken.isBlank()) {
            headers.setBearerAuth(authToken.replace("Bearer ", ""));
        }
        return headers;
    }
}
