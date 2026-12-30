package com.rra.report.client;

import java.util.List;

import com.rra.report.dto.EvidenceProjection;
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
public class EvidenceClient {

    private final RestTemplate restTemplate;

    @Value("${report.evidence-service.base-url:lb://evidence-service}")
    private String evidenceServiceBaseUrl;

    public EvidenceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public List<EvidenceProjection> findByRecommendationId(Long recommendationId, String authToken) {
        try {
            ResponseEntity<List<EvidenceProjection>> response = restTemplate.exchange(
                    evidenceServiceBaseUrl + "/api/evidence/{recommendationId}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers(authToken)),
                    new ParameterizedTypeReference<>() {},
                    recommendationId);
            return response.getBody() == null ? List.of() : response.getBody();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 403 || e.getStatusCode().value() == 401) {
                throw new AccessDeniedException(
                        "You are not authorized to include evidence reception dates in this export.", e);
            }
            throw new ReportExportDataUnavailableException(
                    "Evidence could not be loaded for the report export.", e);
        } catch (RestClientException e) {
            throw new ReportExportDataUnavailableException(
                    "The evidence service is unavailable for the report export.", e);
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
