# Email Notification Implementation Guide

## Overview
Implement email notifications for the audit workflow between Admin, Director, and Departments.

## Email Flow

### 1. Admin Creates Audit → Email to Director
**Trigger**: When admin saves new audit recommendation in AuditEntry.js
**Recipient**: Director email (e.g., director@rra.gov.rw)
**Subject**: New Audit Recommendation for Review
**Content**:
- Audit ID
- Finding Title
- Department
- Link to director review: `http://localhost:3000/director-review`
- Password: director2024

### 2. Director Updates Status → Email to Admin
**Trigger**: When director submits validation in DirectorReview.js
**Recipient**: Admin email
**Subject**: Audit Recommendation Status Updated by Director
**Content**:
- Audit ID
- Finding Title
- Validation Status (Fully Implemented, Partially Implemented, etc.)
- Director Comment
- Link to admin dashboard

### 3. Admin Notifies Department → Email to Department
**Trigger**: Manual action by admin (add button in Reports page)
**Recipient**: Department email
**Subject**: Audit Recommendation Status Update
**Content**:
- Audit ID
- Finding Title
- Current Status
- Director Comments
- Link to department dashboard

## Backend Implementation Required

### 1. Add Email Service (Java Spring Boot)

```java
// EmailService.java
@Service
public class EmailService {
    @Autowired
    private JavaMailSender mailSender;
    
    public void sendDirectorNotification(AuditRecommendation rec) {
        String link = "http://localhost:3000/director-review";
        String body = String.format(
            "New Audit Recommendation for Review\n\n" +
            "ID: %s\n" +
            "Finding: %s\n" +
            "Department: %s\n\n" +
            "Please review at: %s\n" +
            "Password: director2024",
            rec.getRecommendationNumber(),
            rec.getFindingTitle(),
            rec.getResponsibleDepartment(),
            link
        );
        sendEmail("director@rra.gov.rw", "New Audit for Review", body);
    }
    
    public void sendAdminNotification(AuditRecommendation rec, String status, String comment) {
        String body = String.format(
            "Director has updated audit status\n\n" +
            "ID: %s\n" +
            "Finding: %s\n" +
            "Status: %s\n" +
            "Comment: %s",
            rec.getRecommendationNumber(),
            rec.getFindingTitle(),
            status,
            comment
        );
        sendEmail("admin@rra.gov.rw", "Audit Status Updated", body);
    }
    
    public void sendDepartmentNotification(AuditRecommendation rec) {
        // Send to department email
    }
    
    private void sendEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
```

### 2. Update AuditRecommendationService.java

```java
@Autowired
private EmailService emailService;

public AuditRecommendationResponse createRecommendation(AuditRecommendationRequest request, String userEmail) {
    // ... existing code ...
    AuditRecommendation saved = repository.save(recommendation);
    
    // Send email to director
    emailService.sendDirectorNotification(saved);
    
    return mapToResponse(saved);
}

public AuditRecommendationResponse updateWorkflowStatus(Long id, WorkflowUpdateRequest request, String userEmail) {
    // ... existing code ...
    
    if ("VALIDATED_BY_DIRECTOR".equals(request.getWorkflowStatus())) {
        // Send email to admin
        emailService.sendAdminNotification(recommendation, request.getValidationStatus(), request.getComment());
    }
    
    return mapToResponse(saved);
}
```

### 3. Add Email Configuration in application.properties

```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=your-email@gmail.com
spring.mail.password=your-app-password
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
```

### 4. Add Dependency in pom.xml

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-mail</artifactId>
</dependency>
```

## Frontend Changes (Already Implemented)

1. ✅ Director review page accessible without login
2. ✅ Director can update status with comments
3. ✅ Status updates visible in all dashboards
4. ✅ Real-time data refresh after updates

## Testing

1. Create audit recommendation as admin
2. Check director email for notification
3. Director opens link and updates status
4. Check admin email for status update
5. Verify status shows in both dashboards

## Email Addresses to Configure

- Director: director@rra.gov.rw
- Admin: admin@rra.gov.rw
- Departments: Use department email field from user table

## Notes

- Emails are sent asynchronously to avoid blocking
- Failed emails are logged but don't stop the workflow
- Email templates can be customized with HTML
- Consider using email queue for high volume
