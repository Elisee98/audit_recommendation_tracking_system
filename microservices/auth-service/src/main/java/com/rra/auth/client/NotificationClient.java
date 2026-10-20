package com.rra.auth.client;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.rra.auth.model.SignupRequest;
import com.rra.auth.model.User;
import com.rra.auth.repository.UserRepository;

/**
 * Best-effort in-app notifications for signup events, delivered to the
 * notification-service over REST. Mirrors the monolith signup notification
 * behaviour; failures are logged and never abort the caller's flow.
 */
@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestTemplate restTemplate;
    private final UserRepository userRepository;
    private final String notificationServiceUrl;

    public NotificationClient(RestTemplate restTemplate,
                              UserRepository userRepository,
                              @Value("${notification.service.url:lb://notification-service}") String notificationServiceUrl) {
        this.restTemplate = restTemplate;
        this.userRepository = userRepository;
        this.notificationServiceUrl = notificationServiceUrl;
    }

    public void notifyDirectorsOfSignupRequest(SignupRequest request) {
        String roleLabel = request.getRequestedRole().name().replace('_', ' ');
        String title = "New Signup Request — " + roleLabel;
        String message = "A new signup request has been submitted and requires your approval:\n\n"
                + "User ID: " + request.getUserId() + "\n"
                + "Requested Role: " + roleLabel + "\n"
                + "Department: " + (request.getDepartment() == null ? "Not specified" : request.getDepartment())
                + "\n\nPlease review in the User Management screen.";

        Set<String> recipients = new LinkedHashSet<>();
        String requestTrack = com.rra.auth.util.PermissionUtil.signupRequestTrack(request.getRequestedRole());
        if ("AUDIT".equals(requestTrack)) {
            userRepository.findByRole(User.Role.DIRECTOR_IA)
                    .forEach(u -> addRecipient(recipients, u));
            userRepository.findByRoleAndSignupApprovalDelegatedTrue(User.Role.INTERNAL_AUDITOR)
                    .forEach(u -> addRecipient(recipients, u));
        }
        if ("QMS".equals(requestTrack)) {
            userRepository.findByRole(User.Role.TEAM_LEADER_QMS)
                    .forEach(u -> addRecipient(recipients, u));
            userRepository.findByRoleAndSignupApprovalDelegatedTrue(User.Role.QMS_AUDITOR)
                    .forEach(u -> addRecipient(recipients, u));
        }

        recipients.forEach(email -> send(email, title, message, "SIGNUP_REQUEST_RECEIVED"));
    }

    public void notifyApplicantOfApproval(SignupRequest request) {
        String roleLabel = request.getRequestedRole().name();
        String title = "Signup Request Approved";
        String message = "Your signup request has been approved!\n\n"
                + "User ID: " + request.getUserId() + "\n"
                + "Role: " + roleLabel + "\n\n"
                + "You can now log in to the Audit Recommendation Tracking System.";
        send(request.getEmail(), title, message, "SIGNUP_REQUEST_DECIDED");
    }

    public void notifyApplicantOfRejection(SignupRequest request, String reason) {
        String roleLabel = request.getRequestedRole().name();
        String title = "Signup Request Rejected";
        String message = "Your signup request has been rejected.\n\n"
                + "User ID: " + request.getUserId() + "\n"
                + "Requested Role: " + roleLabel + "\n"
                + "Reason: " + (reason == null ? "No reason provided" : reason)
                + "\n\nPlease contact your administrator for more information.";
        send(request.getEmail(), title, message, "SIGNUP_REQUEST_DECIDED");
    }

    private void addRecipient(Set<String> recipients, User user) {
        if (user.getEmail() != null && !user.getEmail().isBlank()
                && !Boolean.TRUE.equals(user.getIsDeleted())) {
            recipients.add(user.getEmail());
        }
    }

    private void send(String recipientEmail, String subject, String message, String type) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String authToken = currentBearerToken();
            if (authToken != null) {
                headers.set("Authorization", authToken);
            }
            Map<String, Object> body = Map.of(
                    "recipientEmail", recipientEmail,
                    "subject", subject,
                    "title", subject,
                    "message", message,
                    "type", type);

            restTemplate.postForEntity(notificationServiceUrl + "/api/notifications",
                    new HttpEntity<>(body, headers), String.class);
        } catch (Exception e) {
            log.warn("Could not notify {}: {}", recipientEmail, e.getMessage());
        }
    }

    private String currentBearerToken() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String header = attrs.getRequest().getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                return header;
            }
        }
        return null;
    }
}
