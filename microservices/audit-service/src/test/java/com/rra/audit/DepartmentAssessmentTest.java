package com.rra.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.rra.audit.client.UserClient;
import com.rra.audit.dto.DepartmentResponseRequest;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.DepartmentResponse;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.repository.DepartmentResponseRepository;
import com.rra.audit.service.AuditRecommendationChangeLogService;
import com.rra.audit.service.CurrentUserContext;
import com.rra.audit.service.DepartmentResponseService;
import com.rra.audit.service.RecommendationNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

/**
 * Covers the department's own implementation assessment: the submit-time rules
 * and the resubmission path that must reuse a returned response instead of
 * creating a second row.
 */
class DepartmentAssessmentTest {

    private static final String DEPT = "Human Resource (HR)";
    private static final String TOKEN = "Bearer test";

    private DepartmentResponseRepository responseRepository;
    private AuditRecommendationRepository recommendationRepository;
    private CurrentUserContext currentUserContext;
    private RecommendationNotificationService notificationService;
    private UserClient userClient;
    private AuditRecommendationChangeLogService changeLogService;
    private DepartmentResponseService service;

    private AuditRecommendation recommendation;

    @BeforeEach
    void setUp() {
        responseRepository = Mockito.mock(DepartmentResponseRepository.class);
        recommendationRepository = Mockito.mock(AuditRecommendationRepository.class);
        currentUserContext = Mockito.mock(CurrentUserContext.class);
        notificationService = Mockito.mock(RecommendationNotificationService.class);
        userClient = Mockito.mock(UserClient.class);
        changeLogService = Mockito.mock(AuditRecommendationChangeLogService.class);

        service = new DepartmentResponseService(responseRepository, recommendationRepository,
                currentUserContext, notificationService, userClient, changeLogService);

        recommendation = dispatchedRecommendation();

        when(currentUserContext.requireUser(anyString(), any())).thenReturn(departmentStaff());
        when(recommendationRepository.findById(anyLong())).thenReturn(Optional.of(recommendation));
        when(recommendationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(responseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userClient.findResponsibleAuditors(anyString(), any()))
                .thenReturn(List.of("auditor@gmail.com"));
    }

    // ---------------------------------------------------------------- submit rules

    @Test
    void submitRejectsWhenAssessmentMissing() {
        DepartmentResponse response = draftWith(null, null);
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> service.submitToAuditor(1L, "staff@example.com", TOKEN))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Department Implementation Assessment");
    }

    @Test
    void submitRejectsWhenJustificationMissingForNonFullImplementation() {
        DepartmentResponse response = draftWith(
                AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED, null);
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> service.submitToAuditor(1L, "staff@example.com", TOKEN))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("justification is required");
    }

    @Test
    void submitRejectsWhenJustificationIsOnlyWhitespace() {
        DepartmentResponse response = draftWith(
                AuditRecommendation.ImplementationStatus.IN_PROGRESS, "   ");
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> service.submitToAuditor(1L, "staff@example.com", TOKEN))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("justification is required");
    }

    @Test
    void submitAcceptsFullyImplementedWithoutJustification() {
        recommendation.setSubmittedAt(LocalDateTime.of(2020, 1, 1, 0, 0));
        DepartmentResponse response = draftWith(
                AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED, null);
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.of(response));

        assertThat(service.submitToAuditor(1L, "staff@example.com", TOKEN)).isNotNull();
        assertThat(response.getStatus())
                .isEqualTo(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR);
        assertThat(recommendation.getSubmittedAt()).isAfter(LocalDateTime.of(2020, 1, 1, 0, 0));
    }

    @Test
    void submitAcceptsEveryImplementationStatusWhenJustified() {
        for (AuditRecommendation.ImplementationStatus status
                : AuditRecommendation.ImplementationStatus.values()) {
            if (status == AuditRecommendation.ImplementationStatus.PENDING) {
                continue;
            }
            // submitToAuditor advances the workflow on the shared recommendation,
            // so give each iteration a freshly dispatched one.
            recommendation = dispatchedRecommendation();
            when(recommendationRepository.findById(anyLong())).thenReturn(Optional.of(recommendation));

            DepartmentResponse response = draftWith(status, "Work carried out as explained.");
            when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                    .thenReturn(Optional.of(response));

            assertThat(service.submitToAuditor(1L, "staff@example.com", TOKEN)).isNotNull();
        }
    }

    // ---------------------------------------------------------------- assessment persistence

    @Test
    void assessmentIsStoredWithAccountabilityDetails() {
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.empty());
        when(responseRepository.findByRecommendationIdAndStatus(
                1L, DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT))
                .thenReturn(Optional.empty());

        service.createOrUpdateResponse(1L, requestWith("PARTIALLY_IMPLEMENTED", "  Two of five actions done.  "),
                "staff@example.com", TOKEN);

        ArgumentCaptor<DepartmentResponse> captor = ArgumentCaptor.forClass(DepartmentResponse.class);
        verify(responseRepository).save(captor.capture());
        DepartmentResponse saved = captor.getValue();

        assertThat(saved.getDepartmentClaimedStatus())
                .isEqualTo(AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED);
        assertThat(saved.getDepartmentClaimedStatusJustification()).isEqualTo("Two of five actions done.");
        assertThat(saved.getDepartmentClaimedStatusBy()).isEqualTo("staff@example.com");
        assertThat(saved.getDepartmentClaimedStatusByName()).isEqualTo("HR Officer");
        assertThat(saved.getDepartmentClaimedStatusAt()).isNotNull();
    }

    @Test
    void assessmentChangeIsLoggedOnlyWhenTheValueActuallyChanges() {
        DepartmentResponse existing = draftWith(
                AuditRecommendation.ImplementationStatus.IN_PROGRESS, "Started.");
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.of(existing));

        // Same status re-saved: text edits are not an assessment change.
        service.createOrUpdateResponse(1L, requestWith("IN_PROGRESS", "Started, now further along."),
                "staff@example.com", TOKEN);
        verify(changeLogService, never()).logChange(any(), any(), any(), any(), any(), any(), any());

        // Different status: recorded in the existing change log.
        service.createOrUpdateResponse(1L, requestWith("FULLY_IMPLEMENTED", "Completed."),
                "staff@example.com", TOKEN);
        verify(changeLogService, times(1)).logChange(any(), any(), any(),
                org.mockito.ArgumentMatchers.eq("IN_PROGRESS"),
                org.mockito.ArgumentMatchers.eq("FULLY_IMPLEMENTED"),
                org.mockito.ArgumentMatchers.eq("departmentClaimedStatus"), any());
    }

    @Test
    void resubmissionReusesReturnedResponseInsteadOfCreatingADuplicate() {
        DepartmentResponse returned = new DepartmentResponse();
        returned.setId(77L);
        returned.setRecommendation(recommendation);
        returned.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
        returned.setAuditorVerdict(AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED);
        returned.setAuditorComment("Please evidence the remaining actions.");
        returned.setImplementationActivities("Original activities");

        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.empty());
        when(responseRepository.findByRecommendationIdAndStatus(
                1L, DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT))
                .thenReturn(Optional.of(returned));

        service.createOrUpdateResponse(1L, requestWith("PARTIALLY_IMPLEMENTED", "Two actions remain."),
                "staff@example.com", TOKEN);

        ArgumentCaptor<DepartmentResponse> captor = ArgumentCaptor.forClass(DepartmentResponse.class);
        verify(responseRepository, times(1)).save(captor.capture());
        DepartmentResponse saved = captor.getValue();

        assertThat(saved.getId()).isEqualTo(77L);            // same row reused
        assertThat(saved.getStatus()).isEqualTo(DepartmentResponse.ResponseStatus.DRAFT);
        // Exactly one row saved, so no orphaned duplicate is created.
        verify(responseRepository, times(1)).save(any());
    }

    @Test
    void unknownAssessmentValueIsRejected() {
        when(responseRepository.findByRecommendationIdAndStatus(1L, DepartmentResponse.ResponseStatus.DRAFT))
                .thenReturn(Optional.empty());
        when(responseRepository.findByRecommendationIdAndStatus(
                1L, DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createOrUpdateResponse(
                1L, requestWith("MADE_UP_STATUS", "text"), "staff@example.com", TOKEN))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Unsupported department implementation assessment");
    }

    // ---------------------------------------------------------------- helpers

    private DepartmentResponseRequest requestWith(String status, String justification) {
        DepartmentResponseRequest request = new DepartmentResponseRequest();
        request.setImplementationActivities("Actions");
        request.setPersonCarriedOut("HR Officer");
        request.setDescription("Description");
        request.setComment("Comment");
        request.setDepartmentClaimedStatus(status);
        request.setDepartmentClaimedStatusJustification(justification);
        return request;
    }

    private DepartmentResponse draftWith(AuditRecommendation.ImplementationStatus status, String justification) {
        DepartmentResponse response = new DepartmentResponse();
        response.setRecommendation(recommendation);
        response.setStatus(DepartmentResponse.ResponseStatus.DRAFT);
        response.setImplementationActivities("Actions");
        response.setPersonCarriedOut("HR Officer");
        response.setDepartmentClaimedStatus(status);
        response.setDepartmentClaimedStatusJustification(justification);
        return response;
    }

    private AuditRecommendation dispatchedRecommendation() {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setId(1L);
        rec.setResponsibleDepartment(DEPT);
        rec.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        rec.setDispatchedAt(LocalDateTime.now().minusDays(2));
        rec.setImplementationStatus(AuditRecommendation.ImplementationStatus.IN_PROGRESS);
        return rec;
    }

    private UserInfo departmentStaff() {
        UserInfo user = new UserInfo();
        user.setEmail("staff@example.com");
        user.setFullName("HR Officer");
        user.setRole(Role.DEPARTMENTAL_STAFF);
        user.setDepartment(DEPT);
        return user;
    }
}
