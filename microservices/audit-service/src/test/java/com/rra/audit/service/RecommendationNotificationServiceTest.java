package com.rra.audit.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rra.audit.client.NotificationClient;
import com.rra.audit.client.UserClient;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.AuditRecommendation.RecommendationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Ownership-driven notification fan-out: the assignment-stage notification
 * targets the assigned responsible auditor; the owner-stage notification
 * targets the uploader + assigned auditor. Notifications never grant queue
 * visibility — they only inform.
 */
class RecommendationNotificationServiceTest {

    private UserClient userClient;
    private NotificationClient notificationClient;
    private RecommendationNotificationService service;

    @BeforeEach
    void setUp() {
        userClient = mock(UserClient.class);
        notificationClient = mock(NotificationClient.class);
        service = new RecommendationNotificationService(userClient, notificationClient);
    }

    private AuditRecommendation rec(String assignedAuditorEmails, String uploader) {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setId(42L);
        rec.setRecommendationNumber("AR-20261012-0001");
        rec.setRecommendationType(RecommendationType.IA);
        rec.setFindingTitle("Weak controls");
        rec.setResponsibleDepartment("Finance Department (FIND)");
        rec.setUploadedByUserEmail(uploader);
        rec.setAssignedAuditorEmails(assignedAuditorEmails);
        return rec;
    }

    @Test
    void assignmentNotificationTargetsAssignedAuditorOnly() {
        AuditRecommendation rec = rec("auditor.dept@rra.gov.rw", "creator@rra.gov.rw");
        service.notifyResponsibleAuditorOfAssignment(rec, "token");
        verify(notificationClient, times(1)).notifyResponsibleAuditorOfAssignment(
                eq("auditor.dept@rra.gov.rw"), eq("AR-20261012-0001"), eq(42L),
                eq("Weak controls"), eq("Finance Department (FIND)"), eq("token"));
        verify(notificationClient, never()).notifyValidationStage(
                any(), any(), anyLong(), any(), any(), any(), any());
    }

    @Test
    void assignmentNotificationSilentWhenNoAssignedAuditor() {
        AuditRecommendation rec = rec(null, "creator@rra.gov.rw");
        service.notifyResponsibleAuditorOfAssignment(rec, "token");
        verify(notificationClient, never()).notifyResponsibleAuditorOfAssignment(
                any(), any(), anyLong(), any(), any(), any());
    }

    @Test
    void dispatchNotificationTargetsEachResponsibleDepartmentAuditorOnce() {
        AuditRecommendation rec = rec(null, "creator@rra.gov.rw");
        when(userClient.findResponsibleAuditors("Finance Department (FIND)", "token"))
                .thenReturn(java.util.List.of("auditor.dept@rra.gov.rw", "auditor.dept@rra.gov.rw"));

        service.notifyResponsibleAuditorOfDispatch(rec, "token");

        verify(notificationClient).notifyResponsibleAuditorOfDispatch(
                eq("auditor.dept@rra.gov.rw"), eq("AR-20261012-0001"), eq(42L),
                eq("Weak controls"), eq("Finance Department (FIND)"), eq("token"));
    }

    @Test
    void ownerValidationNotificationTargetsUploaderAndAssignedAuditor() {
        AuditRecommendation rec = rec("auditor.dept@rra.gov.rw", "creator@rra.gov.rw");
        service.notifyOwnerOfValidation(rec, "token");
        verify(notificationClient, times(2)).notifyValidationStage(
                any(), eq("AR-20261012-0001"), eq(42L), eq("Weak controls"),
                eq("Finance Department (FIND)"), any(), eq("token"));
    }

    @Test
    void ownerValidationNotificationDeduplicates() {
        AuditRecommendation rec = rec("creator@rra.gov.rw", "creator@rra.gov.rw");
        service.notifyOwnerOfValidation(rec, "token");
        verify(notificationClient, times(1)).notifyValidationStage(
                any(), eq("AR-20261012-0001"), eq(42L), eq("Weak controls"),
                eq("Finance Department (FIND)"), any(), eq("token"));
    }
}
