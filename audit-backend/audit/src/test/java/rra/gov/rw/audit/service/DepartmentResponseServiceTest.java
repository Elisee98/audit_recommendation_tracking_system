package rra.gov.rw.audit.service;

import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.DepartmentResponse;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.DepartmentResponseRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.RecommendationWorkflowPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentResponseServiceTest {

    @Mock private DepartmentResponseRepository responseRepository;
    @Mock private AuditRecommendationRepository recommendationRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private EmailService emailService;

    private DepartmentResponseService service;
    private AuditRecommendation recommendation;
    private DepartmentResponse response;
    private User director;

    @BeforeEach
    void setUp() {
        service = new DepartmentResponseService(responseRepository, recommendationRepository,
                userRepository, notificationService, emailService);

        director = new User();
        director.setEmail("director@rra.gov.rw");
        director.setRole(Role.DIRECTOR_IA);

        recommendation = new AuditRecommendation();
        recommendation.setId(10L);
        recommendation.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);

        response = new DepartmentResponse();
        response.setId(20L);
        response.setRecommendation(recommendation);

        when(userRepository.findByEmail(director.getEmail())).thenReturn(Optional.of(director));
        when(responseRepository.findById(response.getId())).thenReturn(Optional.of(response));
        when(responseRepository.save(any(DepartmentResponse.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @ParameterizedTest
    @EnumSource(value = AuditRecommendation.ValidationStatus.class,
            names = {"FULLY_IMPLEMENTED", "NOT_APPLICABLE", "BEYOND_RRA_MANAGEMENT_CONTROL"})
    void terminalDirectorOutcomesCloseRecommendation(AuditRecommendation.ValidationStatus verdict) {
        service.validateByDirector(response.getId(), verdict.name(), "Accepted", director.getEmail());

        assertEquals(AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR,
                recommendation.getWorkflowStatus());
        assertEquals(DepartmentResponse.ResponseStatus.VALIDATED_BY_DIRECTOR, response.getStatus());
        assertEquals(verdict, recommendation.getValidationStatus());
        verify(notificationService).notifyRecommendationValidated(recommendation, director.getEmail());
        verify(notificationService, never()).notifyDepartmentOfReturn(any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = AuditRecommendation.ValidationStatus.class,
            names = {"PARTIALLY_IMPLEMENTED", "NOT_IMPLEMENTED"})
    void incompleteDirectorOutcomesRemainOpenForMoreEvidence(AuditRecommendation.ValidationStatus verdict) {
        service.validateByDirector(response.getId(), verdict.name(), "More evidence required", director.getEmail());

        assertEquals(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR,
                recommendation.getWorkflowStatus());
        assertEquals(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT, response.getStatus());
        assertEquals(verdict, recommendation.getValidationStatus());
        assertEquals("More evidence required", recommendation.getAuditorReturnComment());
        recommendation.setDispatchedAt(LocalDateTime.now());
        recommendation.setImplementationStatus(AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED);
        assertTrue(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));
        verify(notificationService).notifyDepartmentOfReturn(recommendation, "More evidence required");
        verify(notificationService, never()).notifyRecommendationValidated(any(), any());
    }
}
