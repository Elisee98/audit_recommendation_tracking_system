package com.rra.audit.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class EvidenceClient {

    private final RestTemplate restTemplate;

    @Value("${evidence.service.url:lb://evidence-service}")
    private String evidenceServiceUrl;

    public EvidenceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public void linkToRecommendation(Long recommendationId, List<Long> evidenceIds, String authToken) {
        HttpHeaders headers = new HttpHeaders();
        if (authToken != null && !authToken.isBlank()) {
            headers.setBearerAuth(authToken.replace("Bearer ", ""));
        }
        restTemplate.postForEntity(
                evidenceServiceUrl + "/api/evidence/recommendation/" + recommendationId + "/link",
                new HttpEntity<>(new EvidenceLinkPayload(evidenceIds), headers), Void.class);
    }

    private record EvidenceLinkPayload(List<Long> evidenceIds) {
    }
}