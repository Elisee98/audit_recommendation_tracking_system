package com.rra.evidence.client;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    /** Legacy default: no track supplied, so every audit team is notified. */
    private static final List<String> ALL_AUDIT_ROLES =
            List.of("INTERNAL_AUDITOR", "QMS_AUDITOR", "DIRECTOR_IA", "TEAM_LEADER_QMS");

    /** IA track — internal auditors plus the Internal Audit director. */
    private static final List<String> IA_TRACK_ROLES =
            List.of("INTERNAL_AUDITOR", "DIRECTOR_IA");

    /** QMS track — QMS auditors plus the QMS team leader. */
    private static final List<String> QMS_TRACK_ROLES =
            List.of("QMS_AUDITOR", "TEAM_LEADER_QMS");

    private final RestTemplate restTemplate;
    private final String authServiceUrl;
    private final String notificationServiceUrl;
    private final AuditRecommendationClient auditRecommendationClient;

    public NotificationClient(RestTemplate restTemplate,
                              @Value("${auth.service.url:lb://auth-service}") String authServiceUrl,
                              @Value("${notification.service.url:lb://notification-service}") String notificationServiceUrl,
                              AuditRecommendationClient auditRecommendationClient) {
        this.restTemplate = restTemplate;
        this.authServiceUrl = authServiceUrl;
        this.notificationServiceUrl = notificationServiceUrl;
        this.auditRecommendationClient = auditRecommendationClient;
    }

    public void notifyEvidenceUploaded(Long evidenceId, Long recommendationId, String fileName,
                                       String uploader, String authToken) {
        notifyEvidenceUploaded(evidenceId, recommendationId, fileName, uploader, authToken, null, null);
    }

    public void notifyEvidenceUploaded(Long evidenceId, Long recommendationId, String fileName,
                                       String uploader, String authToken, List<String> targetRoles) {
        notifyEvidenceUploaded(evidenceId, recommendationId, fileName, uploader, authToken, null, targetRoles);
    }

    /**
     * Responsible-first evidence fan-out.
     *
     * <p>Routing rules:
     * <ul>
     *   <li>Recipients are the auditors responsible for the <em>recommendation's</em>
     *       department, not the uploader's department, so appendix evidence uploaded
     *       by an auditor still reaches the department that owes the response.</li>
     *   <li>The uploader is never notified of their own upload, on either branch.</li>
     *   <li>When no auditor is assigned to that department the fan-out degrades to the
     *       track/role list, still minus the uploader, so uploads never go silent.</li>
     * </ul>
     * Failures are logged, never thrown: an upload must not fail over a notification.
     */
    public void notifyEvidenceUploaded(Long evidenceId, Long recommendationId, String fileName,
                                       String uploader, String authToken, String uploaderDepartment,
                                       List<String> targetRoles) {
        // Workflow-stage gate: linked uploads are only meaningful once the
        // recommendation has been dispatched. Creation-time attachments (record
        // still DRAFT) must not notify anyone — dispatch notifications cover that
        // stage. Standalone uploads (recommendationId == null) are unaffected.
        if (recommendationId != null
                && !auditRecommendationClient.isDispatched(recommendationId, authToken)) {
            log.info("Skipping evidence notification for recommendation {} (not dispatched yet)",
                    recommendationId);
            return;
        }
        String department = uploaderDepartment;
        String recommendationNumber = null;
        if (recommendationId != null) {
            String fromRecommendation = auditRecommendationClient.findResponsibleDepartment(recommendationId, authToken);
            if (fromRecommendation != null && !fromRecommendation.isBlank()) {
                department = fromRecommendation;
            }
            recommendationNumber = auditRecommendationClient.findRecommendationNumber(recommendationId, authToken);
        }

        List<String> responsible = findResponsibleAuditors(department, authToken);
        if (!responsible.isEmpty()) {
            for (String email : responsible) {
                if (isUploader(email, uploader)) continue;
                send(email, evidenceSubject(fileName), evidenceMessage(fileName, uploader),
                        "EVIDENCE_UPLOADED", recommendationId, recommendationNumber, evidenceId,
                        fileName, authToken);
            }
            return;
        }
        List<String> roles = targetRoles == null || targetRoles.isEmpty() ? ALL_AUDIT_ROLES : targetRoles;
        if (department != null && !department.isBlank()) {
            log.info("No responsible auditor assigned for department '{}'; falling back to track roles {}",
                    department, roles);
        }
        for (String role : roles) {
            for (Map<String, Object> user : usersByRole(role, authToken)) {
                String email = (String) user.get("email");
                if (isUploader(email, uploader)) continue;
                send(email, evidenceSubject(fileName), evidenceMessage(fileName, uploader),
                        "EVIDENCE_UPLOADED", recommendationId, recommendationNumber, evidenceId,
                        fileName, authToken);
            }
        }
    }

    /** Never let the uploader be notified about their own upload. */
    private boolean isUploader(String recipientEmail, String uploader) {
        return recipientEmail != null && uploader != null
                && recipientEmail.equalsIgnoreCase(uploader.trim());
    }

    private String evidenceSubject(String fileName) {
        return fileName == null || fileName.isBlank() ? "Evidence uploaded" : "Evidence uploaded: " + fileName;
    }

    private String evidenceMessage(String fileName, String uploader) {
        return "Evidence " + (fileName == null || fileName.isBlank() ? "submission" : fileName)
                + " was uploaded by " + uploader + ".";
    }

    /** Backward-compatible overload: no track means every audit team is notified. */
    public void notifyStandaloneEvidence(Long evidenceId, String department, String uploader,
                                         String fileName, String authToken) {
        notifyStandaloneEvidence(evidenceId, department, uploader, fileName, null, authToken);
    }

    /**
     * Notifies the audit team selected by the submission's track, mirroring the
     * monolith {@code NotificationService.notifyAuditorsOfStandaloneDepartmentEvidence}:
     * {@code QMS} → QMS auditors + QMS team leader, {@code IA} → internal auditors
     * + Internal Audit director, anything else (legacy clients) → all four roles.
     */
    public void notifyStandaloneEvidence(Long evidenceId, String department, String uploader,
                                         String fileName, String track, String authToken) {
        notifyEvidenceUploaded(evidenceId, null, fileName,
                department == null ? uploader : department + " / " + uploader,
                authToken, department, rolesForTrack(track));
    }

    /**
     * Active auditors assigned to a department via
     * {@code DepartmentAuditorController}. Empty when none are assigned or the
     * lookup fails (caller falls back to track roles, never fails the upload).
     */
    private List<String> findResponsibleAuditors(String department, String authToken) {
        if (department == null || department.isBlank()) return List.of();
        try {
            HttpEntity<Void> request = new HttpEntity<>(headers(authToken));
            List<String> emails = restTemplate.exchange(
                    authServiceUrl + "/api/departments/{department}/responsible-auditors",
                    org.springframework.http.HttpMethod.GET, request,
                    new ParameterizedTypeReference<List<String>>() {},
                    department).getBody();
            if (emails == null) return List.of();
            return emails.stream().filter(e -> e != null && !e.isBlank()).toList();
        } catch (Exception exception) {
            log.warn("Could not resolve responsible auditors for department '{}': {}",
                    department, exception.getMessage());
            return List.of();
        }
    }

    private List<String> rolesForTrack(String track) {
        String normalized = track == null ? "" : track.trim();
        if ("QMS".equalsIgnoreCase(normalized)) return QMS_TRACK_ROLES;
        if ("IA".equalsIgnoreCase(normalized)) return IA_TRACK_ROLES;
        return ALL_AUDIT_ROLES;
    }

    private List<Map<String, Object>> usersByRole(String role, String authToken) {
        try {
            HttpEntity<Void> request = new HttpEntity<>(headers(authToken));
                List<Map<String, Object>> users = restTemplate.exchange(authServiceUrl + "/api/users/service/role/" + role,
                    org.springframework.http.HttpMethod.GET, request,
                    new ParameterizedTypeReference<List<Map<String, Object>>>() {}).getBody();
                return users == null ? List.of() : users;
        } catch (Exception exception) {
            log.warn("Could not resolve notification recipients for role {}: {}", role, exception.getMessage());
            return List.of();
        }
    }

    private void send(String recipientEmail, String title, String message, String type,
                      Long recommendationId, String recommendationNumber, Long evidenceId,
                      String fileName, String authToken) {
        if (recipientEmail == null || recipientEmail.isBlank()) return;
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("recipientEmail", recipientEmail);
            body.put("subject", title);
            body.put("title", title);
            body.put("message", message);
            body.put("type", type);
            body.put("recommendationId", recommendationId);
            if (recommendationNumber != null && !recommendationNumber.isBlank()) {
                body.put("recommendationNumber", recommendationNumber);
            }
            body.put("evidenceId", evidenceId);
            if (fileName != null && !fileName.isBlank()) {
                body.put("fileName", fileName);
            }
            restTemplate.postForEntity(notificationServiceUrl + "/api/notifications",
                    new HttpEntity<>(body, headers(authToken)), String.class);
        } catch (Exception exception) {
            log.warn("Could not notify {}: {}", recipientEmail, exception.getMessage());
        }
    }

    private HttpHeaders headers(String authToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (authToken != null && authToken.startsWith("Bearer ")) headers.set("Authorization", authToken);
        return headers;
    }
}
