package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.CreateUserRequest;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.SignupRequest;
import rra.gov.rw.audit.model.SignupRequestStatus;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AdministrativeChangeLogRepository;
import rra.gov.rw.audit.repository.SignupRequestRepository;
import rra.gov.rw.audit.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserManagementServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AdministrativeChangeLogRepository adminChangeLogRepository;
    @Mock private SignupRequestRepository signupRequestRepository;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;

    private UserManagementService service;

    private User user(Long id, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setRole(role);
        u.setUserId(email.split("@")[0]);
        return u;
    }

    @BeforeEach
    void setUp() {
        service = new UserManagementService(userRepository, passwordEncoder,
                adminChangeLogRepository, signupRequestRepository, emailService);
        ReflectionTestUtils.setField(service, "notificationService", notificationService);
    }

    // ------------------------------------------------------------------
    // Delegation assignment / removal
    // ------------------------------------------------------------------

    @Test
    void nonAdminCannotAssignDelegation() {
        User director = user(1L, "director@rra.gov.rw", Role.DIRECTOR_IA);
        when(userRepository.findByEmail(director.getEmail())).thenReturn(Optional.of(director));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.assignSignupApprovalDelegation(2L, director.getEmail()));
        assertTrue(ex.getMessage().contains("only ADMIN"));
    }

    @Test
    void cannotDelegateToNonAuditorRole() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User target = user(2L, "staff@rra.gov.rw", Role.DEPARTMENTAL_STAFF);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.assignSignupApprovalDelegation(2L, admin.getEmail()));
        assertTrue(ex.getMessage().contains("INTERNAL_AUDITOR"));
    }

    @Test
    void assignDelegationSetsFlagAndAudits() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User target = user(2L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(userRepository.findByRoleAndSignupApprovalDelegatedTrue(Role.INTERNAL_AUDITOR))
                .thenReturn(Collections.emptyList());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.assignSignupApprovalDelegation(2L, admin.getEmail());
        assertTrue(Boolean.TRUE.equals(response.getSignupApprovalDelegated()));
        verify(userRepository).save(target);
        verify(adminChangeLogRepository).save(any());
    }

    @Test
    void maxTwoDelegatesPerTrackEnforced() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User third = user(3L, "third@rra.gov.rw", Role.INTERNAL_AUDITOR);
        when(userRepository.findById(3L)).thenReturn(Optional.of(third));
        when(userRepository.findByRoleAndSignupApprovalDelegatedTrue(Role.INTERNAL_AUDITOR))
                .thenReturn(Arrays.asList(
                        user(4L, "a@rra.gov.rw", Role.INTERNAL_AUDITOR),
                        user(5L, "b@rra.gov.rw", Role.INTERNAL_AUDITOR)));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.assignSignupApprovalDelegation(3L, admin.getEmail()));
        assertTrue(ex.getMessage().contains("Maximum of 2"));
        verify(userRepository, never()).save(third);
    }

    @Test
    void qmsDelegationCountIndependentOfAuditTrack() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User qms = user(2L, "qms@rra.gov.rw", Role.QMS_AUDITOR);
        when(userRepository.findById(2L)).thenReturn(Optional.of(qms));
        when(userRepository.findByRoleAndSignupApprovalDelegatedTrue(Role.QMS_AUDITOR))
                .thenReturn(Collections.emptyList());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.assignSignupApprovalDelegation(2L, admin.getEmail());
        assertTrue(Boolean.TRUE.equals(response.getSignupApprovalDelegated()));
    }

    @Test
    void assignIsIdempotentWhenAlreadyDelegated() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User target = user(2L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        target.setSignupApprovalDelegated(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        var response = service.assignSignupApprovalDelegation(2L, admin.getEmail());
        assertTrue(Boolean.TRUE.equals(response.getSignupApprovalDelegated()));
        verify(userRepository, never()).save(target);
    }

    @Test
    void removeDelegationClearsFlag() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        User target = user(2L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        target.setSignupApprovalDelegated(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.removeSignupApprovalDelegation(2L, admin.getEmail());
        assertFalse(Boolean.TRUE.equals(response.getSignupApprovalDelegated()));
    }

    // ------------------------------------------------------------------
    // Signup approval authorization
    // ------------------------------------------------------------------

    private SignupRequest pendingRequest(Long id, Role requestedRole, String email) {
        SignupRequest sr = new SignupRequest();
        sr.setId(id);
        sr.setUserId("newuser");
        sr.setEmail(email != null ? email : "newuser@rra.gov.rw");
        sr.setPhone("0783000000");
        sr.setPasswordHash("hash");
        sr.setRequestedRole(requestedRole);
        sr.setStatus(SignupRequestStatus.PENDING);
        return sr;
    }

    @Test
    void adminCannotApproveSignupRequest() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        SignupRequest sr = pendingRequest(1L, Role.INTERNAL_AUDITOR, null);
        when(signupRequestRepository.findById(1L)).thenReturn(Optional.of(sr));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.approveSignupRequest(1L, admin.getEmail()));
        assertTrue(ex.getMessage().contains("Access denied"));
    }

    @Test
    void delegatedAuditorApprovesOwnTrackRequest() {
        User approver = user(1L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        approver.setSignupApprovalDelegated(true);
        when(userRepository.findByEmail(approver.getEmail())).thenReturn(Optional.of(approver));
        SignupRequest sr = pendingRequest(1L, Role.INTERNAL_AUDITOR, null);
        when(signupRequestRepository.findById(1L)).thenReturn(Optional.of(sr));
        when(userRepository.existsByEmail("newuser@rra.gov.rw")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(signupRequestRepository.save(any(SignupRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.approveSignupRequest(1L, approver.getEmail());
        assertEquals("newuser@rra.gov.rw", response.getEmail());
        verify(notificationService).notifyApplicantOfApproval(sr);
    }

    @Test
    void delegatedInternalAuditorApprovesDepartmentalStaffRequest() {
        User approver = user(1L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        approver.setSignupApprovalDelegated(true);
        when(userRepository.findByEmail(approver.getEmail())).thenReturn(Optional.of(approver));
        SignupRequest sr = pendingRequest(1L, Role.DEPARTMENTAL_STAFF, null);
        when(signupRequestRepository.findById(1L)).thenReturn(Optional.of(sr));
        when(userRepository.existsByEmail("newuser@rra.gov.rw")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(signupRequestRepository.save(any(SignupRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.approveSignupRequest(1L, approver.getEmail());

        assertEquals(Role.DEPARTMENTAL_STAFF, response.getRole());
        verify(notificationService).notifyApplicantOfApproval(sr);
    }

    @Test
    void delegatedAuditorCannotApproveCrossTrackRequest() {
        User approver = user(1L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        approver.setSignupApprovalDelegated(true);
        when(userRepository.findByEmail(approver.getEmail())).thenReturn(Optional.of(approver));
        SignupRequest sr = pendingRequest(1L, Role.QMS_AUDITOR, null);
        when(signupRequestRepository.findById(1L)).thenReturn(Optional.of(sr));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.approveSignupRequest(1L, approver.getEmail()));
        assertTrue(ex.getMessage().contains("Access denied"));
    }

    @Test
    void delegatedInternalAuditorSeesAuditAndDepartmentalPendingRequests() {
        User approver = user(1L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        approver.setSignupApprovalDelegated(true);
        when(userRepository.findByEmail(approver.getEmail())).thenReturn(Optional.of(approver));

        SignupRequest audit = pendingRequest(1L, Role.INTERNAL_AUDITOR, null);
        SignupRequest qms = pendingRequest(2L, Role.QMS_AUDITOR, null);
        SignupRequest staff = pendingRequest(3L, Role.DEPARTMENTAL_STAFF, "staff@rra.gov.rw");
        when(signupRequestRepository.findByStatus(SignupRequestStatus.PENDING))
                .thenReturn(Arrays.asList(audit, qms, staff));

        var responses = service.getPendingSignupRequests(approver.getEmail());
        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).getId());
        assertEquals(3L, responses.get(1).getId());
    }

    @Test
    void nonApproverCannotViewPendingRequests() {
        User staff = user(1L, "staff@rra.gov.rw", Role.DEPARTMENTAL_STAFF);
        when(userRepository.findByEmail(staff.getEmail())).thenReturn(Optional.of(staff));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.getPendingSignupRequests(staff.getEmail()));
        assertTrue(ex.getMessage().contains("Access denied"));
    }

    @Test
    void delegatedAuditorCannotViewAllUserAccounts() {
        User auditor = user(1L, "auditor@rra.gov.rw", Role.INTERNAL_AUDITOR);
        auditor.setSignupApprovalDelegated(true);
        when(userRepository.findByEmail(auditor.getEmail())).thenReturn(Optional.of(auditor));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.getAllUsers(auditor.getEmail()));

        assertTrue(ex.getMessage().contains("view all users"));
        verify(userRepository, never()).findAll();
    }

    @Test
    void directorAndQmsTeamLeaderCanViewAllUserAccounts() {
        User director = user(1L, "director@rra.gov.rw", Role.DIRECTOR_IA);
        when(userRepository.findByEmail(director.getEmail())).thenReturn(Optional.of(director));
        when(userRepository.findAll()).thenReturn(Collections.emptyList());

        assertTrue(service.getAllUsers(director.getEmail()).isEmpty());

        User teamLeader = user(2L, "qmsleader@rra.gov.rw", Role.TEAM_LEADER_QMS);
        when(userRepository.findByEmail(teamLeader.getEmail())).thenReturn(Optional.of(teamLeader));

        assertTrue(service.getAllUsers(teamLeader.getEmail()).isEmpty());
        verify(userRepository, org.mockito.Mockito.times(2)).findAll();
    }

    @Test
    void directorCannotResetAdminPassword() {
        User director = user(1L, "director@rra.gov.rw", Role.DIRECTOR_IA);
        User admin = user(2L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(director.getEmail())).thenReturn(Optional.of(director));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.resetPassword(admin.getId(), null, director.getEmail()));

        assertTrue(ex.getMessage().contains("Only ADMIN"));
        verify(userRepository, never()).save(admin);
    }

    // ------------------------------------------------------------------
    // User creation
    // ------------------------------------------------------------------

    private CreateUserRequest createRequest(String password) {
        CreateUserRequest req = new CreateUserRequest();
        req.setUserId("newuser");
        req.setEmail("new@rra.gov.rw");
        req.setPhone("0783000000");
        req.setDepartment("Internal audit and Integrity Department (IAID)");
        req.setRole("INTERNAL_AUDITOR");
        req.setPassword(password);
        return req;
    }

    @Test
    void createUserUsesProvidedPasswordAndRequiresFirstLoginChange() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmail("new@rra.gov.rw")).thenReturn(false);
        when(userRepository.existsByUserId("newuser")).thenReturn(false);
        when(passwordEncoder.encode("Admin@12345")).thenReturn("encoded-admin-set");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createUser(createRequest("Admin@12345"), admin.getEmail());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("encoded-admin-set", saved.getPassword());
        assertTrue(saved.getIsTempPassword());
        verify(emailService, never()).sendTempPasswordEmail(any(), any());
    }

    @Test
    void directorCannotCreateUser() {
        User director = user(1L, "director@rra.gov.rw", Role.DIRECTOR_IA);
        when(userRepository.findByEmail(director.getEmail())).thenReturn(Optional.of(director));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.createUser(createRequest("Admin@12345"), director.getEmail()));

        assertTrue(ex.getMessage().contains("Only ADMIN"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void qmsTeamLeaderCannotCreateUser() {
        User teamLeader = user(1L, "qmsleader@rra.gov.rw", Role.TEAM_LEADER_QMS);
        when(userRepository.findByEmail(teamLeader.getEmail())).thenReturn(Optional.of(teamLeader));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.createUser(createRequest("Admin@12345"), teamLeader.getEmail()));

        assertTrue(ex.getMessage().contains("Only ADMIN"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void createUserWithoutPasswordGeneratesAndEmailsTemporaryPassword() {
        User admin = user(1L, "admin@rra.gov.rw", Role.ADMIN);
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmail("new@rra.gov.rw")).thenReturn(false);
        when(userRepository.existsByUserId("newuser")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("encoded-temp");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createUser(createRequest(""), admin.getEmail());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("encoded-temp", saved.getPassword());
        assertTrue(saved.getIsTempPassword());
        verify(emailService).sendTempPasswordEmail(eq("new@rra.gov.rw"), any());
    }
}
