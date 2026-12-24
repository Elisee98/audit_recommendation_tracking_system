package com.rra.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.rra.audit.client.UserClient;
import com.rra.audit.dto.InternalAuditDispatchRequest;
import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.WorkflowUpdateRequest;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DirectorWorkflowRegressionTest {

    private AuditRecommendationRepository repository;
    private CurrentUserContext currentUserContext;
    private AuditRecommendationEntityMapper entityMapper;
    private UserClient userClient;
    private AuditRecommendationWorkflowService service;

    @BeforeEach
    void setUp() {
        repository = mock(AuditRecommendationRepository.class);
        currentUserContext = mock(CurrentUserContext.class);
        RecommendationNotificationService notifications = mock(RecommendationNotificationService.class);
        AuditRecommendationChangeLogService changeLog = mock(AuditRecommendationChangeLogService.class);
        entityMapper = new AuditRecommendationEntityMapper(mock(com.rra.audit.repository.DepartmentRepository.class));
        AuditLogService auditLog = mock(AuditLogService.class);
        userClient = mock(UserClient.class);
        service = new AuditRecommendationWorkflowService(repository, currentUserContext, notifications,
                changeLog, entityMapper, auditLog, userClient);
    }

    @Test
    void iaDirectorCanDispatchRecommendationWithoutAUnit() {
        AuditRecommendation rec = recommendation(AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT);
        rec.setResponsibleDepartment("Finance");
        UserInfo director = user("director@example.test", Role.DIRECTOR_IA);
        UserInfo focal = user("focal@example.test", Role.DEPARTMENTAL_STAFF);
        focal.setDepartment("Finance");
        when(repository.findById(1L)).thenReturn(Optional.of(rec));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentUserContext.requireUser("director@example.test", "token")).thenReturn(director);
        when(currentUserContext.requireUser("focal@example.test", "token")).thenReturn(focal);
        when(userClient.hasDelegatedAuthority("director@example.test", "IA_DISPATCH", "token")).thenReturn(false);

        service.internalAuditDirectorDispatch(1L, dispatchRequest(), "director@example.test", "token");

        assertThat(rec.getResponsibleUnit()).isNull();
        assertThat(rec.getWorkflowStatus()).isEqualTo(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        assertThat(rec.getAssignedFocalPerson()).isEqualTo("focal@example.test");
    }

    @Test
    void directorCanReturnForwardedRecommendationToAuditor() {
        assertDirectorReturnSucceeds(AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT);
    }

    @Test
    void directorCanReturnRecommendationDuringValidation() {
        assertDirectorReturnSucceeds(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        assertDirectorReturnSucceeds(AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED);
    }

    @Test
    void auditorResubmissionToDirectorRefreshesSubmissionDate() {
        AuditRecommendation rec = recommendation(AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED);
        rec.setSubmittedAt(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
        UserInfo auditor = user("auditor@example.test", Role.INTERNAL_AUDITOR);
        when(repository.findById(1L)).thenReturn(Optional.of(rec));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentUserContext.requireUser(auditor.getEmail(), "token")).thenReturn(auditor);
        WorkflowUpdateRequest request = new WorkflowUpdateRequest();
        request.setWorkflowStatus("PROPOSED_TO_DIRECTOR");

        service.updateWorkflowStatus(1L, request, auditor.getEmail(), "token");

        assertThat(rec.getSubmittedAt()).isAfter(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
    }

    @Test
    void repeatedCreateRequestKeyReturnsExistingRecommendationInsteadOfSavingDuplicate() {
        AuditRecommendationRepository createRepository = mock(AuditRecommendationRepository.class);
        CurrentUserContext createContext = mock(CurrentUserContext.class);
        AuditRecommendationEntityMapper mapper = new AuditRecommendationEntityMapper(
                mock(com.rra.audit.repository.DepartmentRepository.class));
        AuditRecommendationService createService = new AuditRecommendationService(
                createRepository, createContext, mock(RecommendationNotificationService.class),
                mock(AuditRecommendationChangeLogService.class), mapper,
                mock(AuditRecommendationWorkflowService.class), mock(com.rra.audit.client.EvidenceClient.class),
                mock(UserClient.class));
        UserInfo auditor = user("auditor@example.test", Role.INTERNAL_AUDITOR);
        AuditRecommendation existing = recommendation(AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT);
        existing.setRecommendationNumber("IA-EXISTING");
        existing.setUploadedByUserEmail(auditor.getEmail());
        existing.setCreateRequestKey("retry-key");
        when(createContext.requireUser(auditor.getEmail(), "token")).thenReturn(auditor);
        when(createRepository.findByCreateRequestKey("retry-key")).thenReturn(Optional.of(existing));
        AuditRecommendationRequest request = new AuditRecommendationRequest();
        request.setCreateRequestKey("retry-key");

        var response = createService.createRecommendation(request, auditor.getEmail(), "token");

        assertThat(response.getRecommendationNumber()).isEqualTo("IA-EXISTING");
        verify(createRepository, never()).save(any());
    }

    @Test
    void auditorCannotWriteFinalValidationVerdict() {
        AuditRecommendation rec = recommendation(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        UserInfo auditor = user("auditor@example.test", Role.INTERNAL_AUDITOR);
        when(repository.findById(1L)).thenReturn(Optional.of(rec));
        when(currentUserContext.requireUser(auditor.getEmail(), "token")).thenReturn(auditor);
        WorkflowUpdateRequest request = new WorkflowUpdateRequest();
        request.setWorkflowStatus("AUDITOR_VALIDATED");
        request.setValidationStatus("FULLY_IMPLEMENTED");

        assertThatThrownBy(() -> service.updateWorkflowStatus(1L, request, auditor.getEmail(), "token"))
                .hasMessageContaining("Only the responsible director");
        assertThat(rec.getValidationStatus()).isNull();
    }

    @Test
    void departmentStaffCannotSeeValidationBeforeDirectorFinalizesIt() {
        AuditRecommendation rec = recommendation(AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED);
        rec.setResponsibleDepartment("Finance");
        rec.setValidationStatus(AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED);
        rec.setImplementationStatus(AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED);
        UserInfo staff = user("staff@example.test", Role.DEPARTMENTAL_STAFF);
        staff.setDepartment("Finance");
        when(repository.findById(1L)).thenReturn(Optional.of(rec));
        when(currentUserContext.requireUser(staff.getEmail(), "token")).thenReturn(staff);
        AuditRecommendationService recommendationService = new AuditRecommendationService(repository,
                currentUserContext, mock(RecommendationNotificationService.class),
                mock(AuditRecommendationChangeLogService.class), entityMapper, service,
                mock(com.rra.audit.client.EvidenceClient.class), userClient);

        var response = recommendationService.getRecommendationById(1L, staff.getEmail(), "token");

        assertThat(response.getValidationStatus()).isNull();
        assertThat(response.getImplementationStatus()).isNull();
    }

    private void assertDirectorReturnSucceeds(AuditRecommendation.WorkflowStatus startingStatus) {
        AuditRecommendation rec = recommendation(startingStatus);
        UserInfo director = user("director@example.test", Role.DIRECTOR_IA);
        when(repository.findById(1L)).thenReturn(Optional.of(rec));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentUserContext.requireUser("director@example.test", "token")).thenReturn(director);
        WorkflowUpdateRequest request = new WorkflowUpdateRequest();
        request.setWorkflowStatus("RETURNED_TO_AUDITOR");
        request.setComment("Please revise");

        service.updateWorkflowStatus(1L, request, "director@example.test", "token");

        assertThat(rec.getWorkflowStatus()).isEqualTo(AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR);
        assertThat(rec.getDirectorComment()).isEqualTo("Please revise");
    }

    private InternalAuditDispatchRequest dispatchRequest() {
        InternalAuditDispatchRequest request = new InternalAuditDispatchRequest();
        request.setFocalPersonEmail("focal@example.test");
        return request;
    }

    private AuditRecommendation recommendation(AuditRecommendation.WorkflowStatus status) {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setId(1L);
        rec.setRecommendationNumber("IA-1");
        rec.setFindingTitle("Finding");
        rec.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        rec.setWorkflowStatus(status);
        return rec;
    }

    private UserInfo user(String email, Role role) {
        UserInfo user = new UserInfo();
        user.setEmail(email);
        user.setUserId(email);
        user.setRole(role);
        return user;
    }
}
