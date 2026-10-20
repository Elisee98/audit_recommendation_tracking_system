package com.rra.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.rra.audit.client.UserClient;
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
import org.mockito.Mockito;

/**
 * Parallel validation semantics: the responsible director may give the final
 * validation directly, without waiting for the auditor's verdict.
 */
class DepartmentResponseValidationTest {

    private static final String DEPT = "Human Resource (HR)";
    private static final String TOKEN = "Bearer test";

    private DepartmentResponseRepository responseRepository;
    private AuditRecommendationRepository recommendationRepository;
    private CurrentUserContext currentUserContext;
    private RecommendationNotificationService notificationService;
    private UserClient userClient;
    private AuditRecommendationChangeLogService changeLogService;
    private DepartmentResponseService service;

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

        when(recommendationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(responseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private AuditRecommendation recommendation() {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setId(1L);
        rec.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        rec.setResponsibleDepartment(DEPT);
        rec.setWorkflowStatus(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        rec.setDispatchedAt(LocalDateTime.now().minusDays(3));
        return rec;
    }

    private DepartmentResponse draft(AuditRecommendation rec) {
        DepartmentResponse response = new DepartmentResponse();
        response.setId(88L);
        response.setRecommendation(rec);
        response.setStatus(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR);
        response.setImplementationActivities("Actions");
        response.setPersonCarriedOut("HR Officer");
        response.setDepartmentClaimedStatus(AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED);
        response.setDepartmentClaimedStatusJustification("Two of five actions remain.");
        return response;
    }

    private void stubDirector() {
        UserInfo director = new UserInfo();
        director.setEmail("director@example.com");
        director.setFullName("Director IA");
        director.setRole(Role.DIRECTOR_IA);
        when(currentUserContext.requireUser(anyString(), any())).thenReturn(director);
    }

    private void stubResponse(DepartmentResponse response) {
        when(responseRepository.findById(88L)).thenReturn(Optional.of(response));
        when(recommendationRepository.findById(anyLong()))
                .thenReturn(Optional.of(response.getRecommendation()));
    }
    @Test
    void directorValidatesWithTerminalVerdictWithoutAuditorValidation() {
        AuditRecommendation rec = recommendation();
        DepartmentResponse response = draft(rec);
        stubResponse(response);
        stubDirector();

        service.validateByDirector(88L, "FULLY_IMPLEMENTED", "Reviewed and accepted.", "director@example.com", TOKEN);

        assertThat(rec.getWorkflowStatus())
                .isEqualTo(AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR);
        assertThat(rec.getValidationStatus())
                .isEqualTo(AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED);
        assertThat(rec.getDirectorComment()).isEqualTo("Reviewed and accepted.");
        assertThat(response.getStatus())
                .isEqualTo(DepartmentResponse.ResponseStatus.VALIDATED_BY_DIRECTOR);
        assertThat(response.getDirectorVerdict())
                .isEqualTo(AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED);
        assertThat(response.getDirectorValidatedBy()).isEqualTo("director@example.com");
        assertThat(response.getDirectorValidatedAt()).isNotNull();
        assertThat(response.getAuditorValidatedBy()).isNull();
        assertThat(response.getAuditorValidatedAt()).isNull();
        verify(notificationService, times(1)).notifyRecommendationValidated(rec, TOKEN);
    }

    @Test
    void directorReturnsWithNonTerminalVerdictWithoutAuditorValidation() {
        AuditRecommendation rec = recommendation();
        DepartmentResponse response = draft(rec);
        stubResponse(response);
        stubDirector();

        service.validateByDirector(88L, "PARTIALLY_IMPLEMENTED", "Please evidence the rest.", "director@example.com", TOKEN);

        assertThat(rec.getWorkflowStatus())
                .isEqualTo(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        assertThat(response.getStatus())
                .isEqualTo(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
        assertThat(rec.getAuditorReturnComment()).isEqualTo("Please evidence the rest.");
        verify(notificationService, times(1)).notifyDepartmentOfReturn(rec, "Please evidence the rest.", TOKEN);
    }

    @Test
    void directorCanReturnWithoutAuditorValidation() {
        AuditRecommendation rec = recommendation();
        DepartmentResponse response = draft(rec);
        stubResponse(response);
        stubDirector();

        service.returnByDirector(88L, "Resubmit with full evidence.", "director@example.com", TOKEN);

        assertThat(rec.getWorkflowStatus())
                .isEqualTo(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        assertThat(response.getStatus())
                .isEqualTo(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
        assertThat(response.getAuditorValidatedBy()).isNull();
        assertThat(response.getDirectorVerdict()).isNull();
        verify(notificationService, times(1)).notifyDepartmentOfReturn(rec, "Resubmit with full evidence.", TOKEN);
    }

    @Test
    void nonDirectorCannotGiveFinalValidation() {
        AuditRecommendation rec = recommendation();
        DepartmentResponse response = draft(rec);
        stubResponse(response);

        UserInfo auditor = new UserInfo();
        auditor.setEmail("auditor@example.com");
        auditor.setRole(Role.INTERNAL_AUDITOR);
        when(currentUserContext.requireUser(anyString(), any())).thenReturn(auditor);

        org.junit.jupiter.api.Assertions.assertThrows(BusinessRuleException.class, () ->
                service.validateByDirector(88L, "FULLY_IMPLEMENTED", "x", "auditor@example.com", TOKEN));
    }

    @Test
    void invalidValidationStatusIsRejected() {
        AuditRecommendation rec = recommendation();
        DepartmentResponse response = draft(rec);
        stubResponse(response);
        stubDirector();

        org.junit.jupiter.api.Assertions.assertThrows(BusinessRuleException.class, () ->
                service.validateByDirector(88L, "MADE_UP", "x", "director@example.com", TOKEN));
    }

}
