package auca.ac.rw.audit.util;

import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermissionUtilTest {

    private User user(Role role) {
        User u = new User();
        u.setRole(role);
        return u;
    }

    private AuditRecommendation iaRec() {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        rec.setResponsibleDepartment("DTD");
        return rec;
    }

    @Test
    void adminCanManageUsersAndBackups() {
        assertTrue(PermissionUtil.canManageUsers(user(Role.ADMIN)));
        assertTrue(PermissionUtil.canManageBackups(user(Role.ADMIN)));
    }

    @Test
    void adminCannotApproveSignupsDirectly() {
        assertFalse(PermissionUtil.canApproveSignups(user(Role.ADMIN)));
        assertFalse(PermissionUtil.isDelegatedSignupApprover(user(Role.ADMIN)));
    }

    @Test
    void adminHasNoAuditWorkflowAccess() {
        User admin = user(Role.ADMIN);
        AuditRecommendation rec = iaRec();
        assertFalse(PermissionUtil.canUploadOrEditRecommendations(admin));
        assertFalse(PermissionUtil.canEditAnyRecommendation(admin));
        assertFalse(PermissionUtil.canSendReminders(admin));
        assertFalse(PermissionUtil.canRequestMeetings(admin));
        assertFalse(PermissionUtil.canValidateRecommendations(admin));
        assertFalse(PermissionUtil.canViewRecommendation(admin, rec));
        assertFalse(PermissionUtil.canUploadEvidence(admin, rec));
        assertFalse(PermissionUtil.isAuditee(admin));
        assertFalse(PermissionUtil.isDepartmentalUser(admin));
        assertFalse(PermissionUtil.canRespondToRecommendation(admin, rec));
    }

    @Test
    void adminAndCommissionerHaveReadOnlyFullVisibility() {
        assertTrue(PermissionUtil.canViewAllRecommendations(user(Role.ADMIN)));
        assertTrue(PermissionUtil.canViewAllRecommendations(user(Role.COMMISSIONER_GENERAL)));
        assertFalse(PermissionUtil.canViewAllRecommendations(user(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canViewAllRecommendations(user(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canViewAllRecommendations(user(Role.DIRECTOR_IA)));
        assertFalse(PermissionUtil.canViewAllRecommendations(user(Role.TEAM_LEADER_QMS)));
        assertFalse(PermissionUtil.canViewAllRecommendations(user(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canViewAllRecommendations(null));
    }

    @Test
    void existingUserManagementIsAvailableToManagementRoles() {
        assertTrue(PermissionUtil.canManageUsers(user(Role.ADMIN)));
        assertTrue(PermissionUtil.canManageUsers(user(Role.DIRECTOR_IA)));
        assertTrue(PermissionUtil.canManageUsers(user(Role.TEAM_LEADER_QMS)));
        assertFalse(PermissionUtil.canManageUsers(user(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canManageUsers(user(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canManageUsers(user(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canManageUsers(user(Role.COMMISSIONER_GENERAL)));
    }

    @Test
    void backupsRemainAdminOnly() {
        assertFalse(PermissionUtil.canManageBackups(user(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canManageBackups(user(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canManageBackups(user(Role.DIRECTOR_IA)));
        assertFalse(PermissionUtil.canManageBackups(user(Role.TEAM_LEADER_QMS)));
        assertFalse(PermissionUtil.canManageBackups(user(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canManageBackups(user(Role.COMMISSIONER_GENERAL)));
    }

    @Test
    void signupApprovalCapabilitiesPreserved() {
        assertTrue(PermissionUtil.canApproveSignups(user(Role.DIRECTOR_IA)));
        assertTrue(PermissionUtil.canApproveSignups(user(Role.TEAM_LEADER_QMS)));
        assertFalse(PermissionUtil.canApproveSignups(user(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignups(user(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignups(user(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canApproveSignups(user(Role.COMMISSIONER_GENERAL)));
    }

    @Test
    void trackRoutingUnaffectedByAdminRole() {
        assertTrue(PermissionUtil.isIAEARecommendation(iaRec()));
        assertFalse(PermissionUtil.isQmsRecommendation(iaRec()));
        assertTrue(PermissionUtil.isAuditorForRec(user(Role.INTERNAL_AUDITOR), iaRec()));
        assertTrue(PermissionUtil.isDirectorForRec(user(Role.DIRECTOR_IA), iaRec()));
        assertFalse(PermissionUtil.isAuditorForRec(user(Role.ADMIN), iaRec()));
        assertFalse(PermissionUtil.isDirectorForRec(user(Role.ADMIN), iaRec()));
    }

    private auca.ac.rw.audit.model.SignupRequest signupRequest(Role requestedRole) {
        auca.ac.rw.audit.model.SignupRequest sr = new auca.ac.rw.audit.model.SignupRequest();
        sr.setRequestedRole(requestedRole);
        return sr;
    }

    @Test
    void delegationTracks() {
        assertTrue(PermissionUtil.delegationTrack(Role.INTERNAL_AUDITOR).equals("AUDIT"));
        assertTrue(PermissionUtil.delegationTrack(Role.QMS_AUDITOR).equals("QMS"));
        assertTrue(PermissionUtil.signupRequestTrack(Role.INTERNAL_AUDITOR).equals("AUDIT"));
        assertTrue(PermissionUtil.signupRequestTrack(Role.QMS_AUDITOR).equals("QMS"));
        assertTrue(PermissionUtil.signupRequestTrack(Role.DEPARTMENTAL_STAFF).equals("AUDIT"));
        assertFalse(PermissionUtil.isDelegatedSignupApprover(user(Role.INTERNAL_AUDITOR)));
        User delegated = user(Role.INTERNAL_AUDITOR);
        delegated.setSignupApprovalDelegated(true);
        assertTrue(PermissionUtil.isDelegatedSignupApprover(delegated));
        assertFalse(PermissionUtil.isDelegatedSignupApprover(null));
    }

    @Test
    void delegatedAuditorApprovesOnlyOwnTrack() {
        User delegatedAudit = user(Role.INTERNAL_AUDITOR);
        delegatedAudit.setSignupApprovalDelegated(true);
        assertTrue(PermissionUtil.canApproveSignupRequest(delegatedAudit, signupRequest(Role.INTERNAL_AUDITOR)));
        assertTrue(PermissionUtil.canApproveSignupRequest(delegatedAudit, signupRequest(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canApproveSignupRequest(delegatedAudit, signupRequest(Role.QMS_AUDITOR)));

        User delegatedQms = user(Role.QMS_AUDITOR);
        delegatedQms.setSignupApprovalDelegated(true);
        assertTrue(PermissionUtil.canApproveSignupRequest(delegatedQms, signupRequest(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(delegatedQms, signupRequest(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(delegatedQms, signupRequest(Role.DEPARTMENTAL_STAFF)));
    }

    @Test
    void nonDelegatedAuditorCannotApprove() {
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.INTERNAL_AUDITOR), signupRequest(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.QMS_AUDITOR), signupRequest(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.ADMIN), signupRequest(Role.INTERNAL_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.DEPARTMENTAL_STAFF), signupRequest(Role.DEPARTMENTAL_STAFF)));
    }

    @Test
    void directorsApproveOnlyTheirOwnTrack() {
        assertTrue(PermissionUtil.canApproveSignupRequest(user(Role.DIRECTOR_IA), signupRequest(Role.INTERNAL_AUDITOR)));
        assertTrue(PermissionUtil.canApproveSignupRequest(user(Role.DIRECTOR_IA), signupRequest(Role.DEPARTMENTAL_STAFF)));
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.DIRECTOR_IA), signupRequest(Role.QMS_AUDITOR)));
        assertTrue(PermissionUtil.canApproveSignupRequest(user(Role.TEAM_LEADER_QMS), signupRequest(Role.QMS_AUDITOR)));
        assertFalse(PermissionUtil.canApproveSignupRequest(user(Role.TEAM_LEADER_QMS), signupRequest(Role.INTERNAL_AUDITOR)));
    }
}
