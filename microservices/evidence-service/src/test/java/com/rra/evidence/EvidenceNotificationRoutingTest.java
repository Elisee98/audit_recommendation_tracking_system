package com.rra.evidence;

import com.rra.evidence.client.AuditRecommendationClient;
import com.rra.evidence.client.NotificationClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the evidence notification routing contract:
 * a linked upload notifies only the responsible auditors of the
 * recommendation's department (uploader is never notified), with a
 * fallback to the legacy track-role fan-out when no responsible
 * auditors are assigned. The uploader is excluded from both paths.
 */
class EvidenceNotificationRoutingTest {

    private RestTemplate restTemplate;
    private AuditRecommendationClient auditRecommendationClient;
    private NotificationClient notificationClient;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        auditRecommendationClient = mock(AuditRecommendationClient.class);
        notificationClient = new NotificationClient(
                restTemplate, "http://auth-service", "http://notification-service",
                auditRecommendationClient);
        // Default: recommendation already dispatched (the notify-worthly stage).
        when(auditRecommendationClient.isDispatched(anyLong(), anyString())).thenReturn(true);
    }

    @Test
    void preDispatchLinkedUploadSendsNoNotification() {
        // Creation-time attachments: record not dispatched yet → nobody notified.
        when(auditRecommendationClient.isDispatched(anyLong(), anyString())).thenReturn(false);

        notificationClient.notifyEvidenceUploaded(null, 42L, "attachment.pdf",
                "a1@rra.gov.rw", "Bearer audit-token", null, null);

        verify(restTemplate, times(0)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    void notifyLinkedUploadSendsNotificationOnlyToResponsibleAuditorsOfTheRecommendationDepartment() {
        when(auditRecommendationClient.findResponsibleDepartment(anyLong(), anyString()))
                .thenReturn("CustomsServicesDepartment");
        when(auditRecommendationClient.findRecommendationNumber(anyLong(), anyString()))
                .thenReturn("REC-1/2026/001");

        stubResponsibleExchange(List.of("responsible@rra.gov.rw"));

        notificationClient.notifyEvidenceUploaded(7L, 42L, "audit-evidence.pdf", "a1@rra.gov.rw", "Bearer audit-token",
                "UploaderDepartment", null);

        // Exactly one notification: to the responsible auditor only.
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    void noResponsibleAuditorsFallsBackToLegacyRoleFanOutExcludingTheUploader() {
        when(auditRecommendationClient.findResponsibleDepartment(anyLong(), anyString()))
                .thenReturn(null);

        stubRoleExchanges(List.of(
                new LinkedHashMap<String, Object>() {{ put("email", "a1@rra.gov.rw"); }},
                new LinkedHashMap<String, Object>() {{ put("email", "other@rra.gov.rw"); }}));

        notificationClient.notifyEvidenceUploaded(7L, 42L, "appendix.pdf", "a1@rra.gov.rw", "Bearer audit-token", null, null);

        // One notification to the remaining auditor in the legacy list only.
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    private void stubResponsibleExchange(List<String> body) {
        when(restTemplate.exchange(
                eq("http://auth-service/api/departments/{department}/responsible-auditors"),
                eq(HttpMethod.GET), any(HttpEntity.class),
                (ParameterizedTypeReference<List<String>>) any(), (Object[]) any()))
                .thenReturn(ResponseEntity.ok(body));
    }

    /**
     * Only INTERNAL_AUDITOR has members; the other three roles return empty so the
     * expected notification count is unambiguous. The body includes the real
     * uploader identity so the "never notify the uploader" guard is exercised.
     */
    private void stubRoleExchanges(List<Map<String, Object>> body) {
        when(restTemplate.exchange(
                eq("http://auth-service/api/users/service/role/INTERNAL_AUDITOR"),
                eq(HttpMethod.GET), any(HttpEntity.class),
                isA(ParameterizedTypeReference.class)))
                .thenReturn(ResponseEntity.ok(body));
        when(restTemplate.exchange(
                eq("http://auth-service/api/users/service/role/QMS_AUDITOR"),
                eq(HttpMethod.GET), any(HttpEntity.class),
                isA(ParameterizedTypeReference.class)))
                .thenReturn(ResponseEntity.ok(List.of()));
        when(restTemplate.exchange(
                eq("http://auth-service/api/users/service/role/DIRECTOR_IA"),
                eq(HttpMethod.GET), any(HttpEntity.class),
                isA(ParameterizedTypeReference.class)))
                .thenReturn(ResponseEntity.ok(List.of()));
        when(restTemplate.exchange(
                eq("http://auth-service/api/users/service/role/TEAM_LEADER_QMS"),
                eq(HttpMethod.GET), any(HttpEntity.class),
                isA(ParameterizedTypeReference.class)))
                .thenReturn(ResponseEntity.ok(List.of()));
    }
}
