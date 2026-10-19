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

    /**
     * FYI for the department's responsible auditor when a recommendation is
     * dispatched to that department. Deliberately NOT an action-required
     * notification: nothing is expected of the auditor until the department
     * submits evidence, which raises RECOMMENDATION_SUBMITTED separately.
     */
    public void notifyResponsibleAuditorOfDispatch(String recipientEmail, String recommendationNumber,
                                                   Long recommendationId, String findingTitle,
                                                   String department, String authToken) {
        sendPlan("Recommendation Assigned to a Department You Audit",
                "A recommendation has been dispatched to a department you are responsible for. "
                        + "No action is required yet — you will be notified when the department submits its evidence:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "This is for your awareness.",
                "RECOMMENDATION_ASSIGNED_TO_AUDITED_DEPARTMENT", recipientEmail, recommendationId,
                recommendationNumber, authToken);
    }

    /**
     * Assignment-stage notification: the department's responsible auditor has
     * been assigned this recommendation and it is now in their validation
     * queue. The recId lets the bell route straight to the record.
     */
    public void notifyResponsibleAuditorOfAssignment(String recipientEmail, String recommendationNumber,
                                                     Long recommendationId, String findingTitle,
                                                     String responsibleDepartment, String authToken) {
        sendPlan("Audit Recommendation Assigned to You",
                "A new audit recommendation has been assigned to you as the responsible auditor for its department:\n\n"
                        + "Recommendation Number: " + recommendationNumber + "\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + responsibleDepartment + "\n\n"
                        + "Please review it in ARTS (Audit Validation).",
                "RECOMMENDATION_ASSIGNED_TO_RESPONSIBLE_AUDITOR", recipientEmail, recommendationId,
                recommendationNumber, authToken);
    }

    /**
     * Owner-stage notification: the uploader + the assigned responsible auditor
     * are told when the record moves through a validation stage. Management and
     * the department keep their existing, separate fan-outs.
     */
    public void notifyValidationStage(String recipientEmail, String recommendationNumber,
                                      Long recommendationId, String findingTitle,
                                      String department, String workflowStatus, String authToken) {
        sendPlan("Audit Recommendation Status Updated",
                "Audit recommendation " + recommendationNumber + " is now at " + workflowStatus + ":\n\n"
                        + "Finding Title: " + findingTitle + "\n"
                        + "Responsible Department: " + department + "\n\n"
                        + "Check the recommendation in ARTS.",
                "RECOMMENDATION_VALIDATION_STAGE", recipientEmail, recommendationId, recommendationNumber, authToken);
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

    public void notifyMeetingRequested(String recipientEmail, String meetingSubject, Long recommendationId,
                                       String proposedDateTime, String authToken) {
        sendMeeting("Meeting Request: " + meetingSubject,
                "You have a new meeting request:\n\n"
                        + "Subject: " + meetingSubject + "\n"
                        + (recommendationId != null ? "Recommendation ID: " + recommendationId + "\n" : "")
                        + (proposedDateTime != null ? "Proposed time: " + proposedDateTime + "\n" : "")
                        + "\nPlease respond in ARTS (Meeting Inbox).",
                "MEETING_REQUESTED", recipientEmail, authToken);
    }

    public void notifyMeetingResponded(String recipientEmail, String meetingSubject, String status,
                                       String authToken) {
        sendMeeting("Meeting " + status + ": " + meetingSubject,
                "Your meeting request has been " + status + ":\n\n"
                        + "Subject: " + meetingSubject + "\n\n"
                        + "See details in ARTS (Meeting Requests).",
                "MEETING_RESPONDED", recipientEmail, authToken);
    }

    private void sendMeeting(String subject, String message, String type, String recipientEmail,
                             String authToken) {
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
                    "type", type);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(notificationServiceUrl + "/api/notifications", entity, String.class);
        } catch (Exception e) {
            log.warn("Could not notify {}: {}", recipientEmail, e.getMessage());
        }
    }

    private void sendPlan(String subject, String message, String type, String recipientEmail,
                          Long recommendationId, String recommendationNumber, String authToken) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (authToken != null && authToken.startsWith("Bearer ")) {
                headers.set("Authorization", authToken);
            }
            // HashMap (not Map.of): recommendation fields are legitimately null
            // for drafts and meeting-adjacent flows — Map.of throws NPE on null
            // values, which surfaced as HTTP 500 on save/submit.
            java.util.Map<String, Object> body = new java.util.HashMap<>();
            body.put("recipientEmail", recipientEmail);
            body.put("subject", subject);
            body.put("title", subject);
            body.put("message", message);
            body.put("type", type);
            body.put("recommendationId", recommendationId);
            body.put("recommendationNumber", recommendationNumber);

            HttpEntity<java.util.Map<String, Object>> entity = new HttpEntity<>(body, headers);
            restTemplate.postForEntity(notificationServiceUrl + "/api/notifications", entity, String.class);
        } catch (Exception e) {
            log.warn("Could not notify {}: {}", recipientEmail, e.getMessage());
        }
    }
}
