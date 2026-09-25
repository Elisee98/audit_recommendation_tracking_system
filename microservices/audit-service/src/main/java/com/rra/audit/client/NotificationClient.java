package com.rra.audit.client;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestTemplate restTemplate;
    private final String notificationServiceUrl;

    public NotificationClient(RestTemplate restTemplate,
                              @Value("${notification.service.url:lb://notification-service}") String notificationServiceUrl) {
        this.restTemplate = restTemplate;
        this.notificationServiceUrl = notificationServiceUrl;
    }

    public void notifyRecommendationCreated(String recipientEmail, String recommendationNumber,
                                            Long recommendationId, String findingTitle, String authToken) {
        sendPlan("New audit recommendation " + recommendationNumber,
                "A new audit recommendation " + recommendationNumber
                        + " has been created. Finding: " + findingTitle,
                "RECOMMENDATION_CREATED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyRecommendationUpdated(String recipientEmail, String recommendationNumber,
                                            Long recommendationId, String recommendationDetail, String authToken) {
        sendPlan("Audit recommendation " + recommendationNumber + " updated",
                "Audit recommendation " + recommendationNumber + " was updated. " + recommendationDetail,
                "RECOMMENDATION_UPDATED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyRecommendationDispatched(String recipientEmail, String recommendationNumber,
                                               Long recommendationId, String department, String authToken) {
        sendPlan("Audit recommendation " + recommendationNumber + " dispatched",
                "Audit recommendation " + recommendationNumber + " was dispatched to " + department,
                "RECOMMENDATION_DISPATCHED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyDirectorsOfNewRecommendation(String recipientEmail, String recommendationNumber,
                                                   Long recommendationId, String findingTitle,
                                                   String recommendationType, String department, String authToken) {
        sendPlan("New Recommendation Awaiting Dispatch",
                "A new audit recommendation has been submitted and is awaiting your dispatch to the responsible department:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Type: " + recommendationType + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Please review and dispatch it in ARTS.",
                "RECOMMENDATION_UPLOADED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyDepartmentOfDispatch(String recipientEmail, String recommendationNumber,
                                           Long recommendationId, String findingTitle, String department, String authToken) {
        sendPlan("New Audit Recommendation Assigned to Your Department",
                "A recommendation has been dispatched to your department for response and evidence:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Please log in to ARTS to respond and submit evidence.",
                "RECOMMENDATION_UPLOADED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyDepartmentDirectorOfDispatch(String recipientEmail, String recommendationNumber,
                                                    Long recommendationId, String findingTitle, String department, String authToken) {
        sendPlan("Recommendation Awaiting Your Assignment",
                "The Internal Audit Director has dispatched a recommendation to your department:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Please log in to ARTS to assign it to the responsible auditee(s).",
                "RECOMMENDATION_UPLOADED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyDepartmentStaffOfDispatch(String recipientEmail, String recommendationNumber,
                                                Long recommendationId, String findingTitle, String department, String authToken) {
        sendPlan("Audit Recommendation Dispatched to Your Department",
                "An audit recommendation has been dispatched to your department and is awaiting assignment:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "You will be notified once it is assigned to you. Please log in to ARTS to respond and submit evidence.",
                "RECOMMENDATION_UPLOADED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyAuditeesOfAssignment(String recipientEmail, String recommendationNumber,
                                           Long recommendationId, String findingTitle, String department, String authToken) {
        sendPlan("Audit Recommendation Assigned to You",
                "The department director has assigned an audit recommendation to you:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Please log in to ARTS to respond and submit evidence.",
                "RECOMMENDATION_UPLOADED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyRecommendationSubmitted(String recipientEmail, String recommendationNumber,
                                              Long recommendationId, String findingTitle, String department, String authToken) {
        sendPlan("Audit Recommendation Submitted for Validation",
                "An audit recommendation has been submitted for validation:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Please review and validate the response in ARTS.",
                "RECOMMENDATION_SUBMITTED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyRecommendationValidated(String recipientEmail, String recommendationNumber,
                                              Long recommendationId, String findingTitle, String department,
                                              String validationStatus, String authToken) {
        sendPlan("Audit Recommendation Validated by Director",
                "An audit recommendation has been validated by the Director/Team Leader QMS:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n"
                        + "Validation Status: " + validationStatus + "\n\n"
                        + "Please review the updated status in the Audit Recommendation Tracking System.",
                "RECOMMENDATION_VALIDATED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyRecommendationReturnedToAuditor(String recipientEmail, String recommendationNumber,
                                                      Long recommendationId, String findingTitle,
                                                      String department, String reason, String authToken) {
        sendPlan("Audit Recommendation Returned — Action Required",
                "A recommendation has been returned to the audit team for revision:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n"
                        + "Reason: " + reason + "\n\n"
                        + "Please review the feedback in ARTS and resubmit after making the necessary changes.",
                "RECOMMENDATION_UPDATED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    public void notifyDepartmentOfReturn(String recipientEmail, String recommendationNumber,
                                         Long recommendationId, String findingTitle, String returnComment, String authToken) {
        sendPlan("Response Returned - Revision Required",
                "Your response has been returned for revision:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Comment: " + returnComment + "\n\n"
                        + "Please revise and resubmit your response.",
                "RECOMMENDATION_UPDATED", recipientEmail, recommendationId, recommendationNumber, authToken);
    }

    private void sendPlan(String subject, String message, String type, String recipientEmail,
                          Long recommendationId, String recommendationNumber, String authToken) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (authToken != null && authToken.startsWith("Bearer ")) {
                headers.set("Authorization", authToken);
            }
            Map<String, Object> body = Map.of(
                    "recipientEmail", recipientEmail,
                    "subject", subject,
                    "title", subject,
                    "message", message,
                    "type", type,
                    "recommendationId", recommendationId,
                    "recommendationNumber", recommendationNumber);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(notificationServiceUrl + "/api/notifications", entity, String.class);
        } catch (Exception e) {
            log.warn("Could not notify {}: {}", recipientEmail, e.getMessage());
        }
    }
}