package com.rra.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.util.PermissionUtil;
import org.junit.jupiter.api.Test;

class RecommendationRoutingTest {

    @Test
    void internalAuditRecommendationsGoToInternalAuditDirector() {
        for (AuditRecommendation.RecommendationType type : new AuditRecommendation.RecommendationType[]{
                AuditRecommendation.RecommendationType.IA,
                AuditRecommendation.RecommendationType.EA,
                AuditRecommendation.RecommendationType.OAG}) {
            assertThat(PermissionUtil.initialDispatchStatus(type))
                    .isEqualTo(AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT);
            assertThat(PermissionUtil.directorRoleForType(type)).isEqualTo(Role.DIRECTOR_IA);
        }
    }

    @Test
    void qmsRecommendationsGoToQmsTeamLeaderDispatchQueue() {
        for (AuditRecommendation.RecommendationType type : new AuditRecommendation.RecommendationType[]{
                AuditRecommendation.RecommendationType.QMS_IA,
                AuditRecommendation.RecommendationType.QMS_EA}) {
            assertThat(PermissionUtil.initialDispatchStatus(type))
                    .isEqualTo(AuditRecommendation.WorkflowStatus.PENDING_DISPATCH);
            assertThat(PermissionUtil.directorRoleForType(type)).isEqualTo(Role.TEAM_LEADER_QMS);
        }
    }

    @Test
    void auditorAndDispatchDirectorRolesRemainTrackSpecific() {
        AuditRecommendation internal = new AuditRecommendation();
        internal.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        AuditRecommendation qms = new AuditRecommendation();
        qms.setRecommendationType(AuditRecommendation.RecommendationType.QMS_IA);
        UserInfo auditor = user(Role.INTERNAL_AUDITOR);
        UserInfo qmsAuditor = user(Role.QMS_AUDITOR);
        UserInfo director = user(Role.DIRECTOR_IA);
        UserInfo qmsLead = user(Role.TEAM_LEADER_QMS);

        assertThat(PermissionUtil.isAuditorForRec(auditor, internal)).isTrue();
        assertThat(PermissionUtil.isAuditorForRec(auditor, qms)).isFalse();
        assertThat(PermissionUtil.isAuditorForRec(qmsAuditor, qms)).isTrue();
        assertThat(PermissionUtil.isAuditorForRec(qmsAuditor, internal)).isFalse();
        assertThat(PermissionUtil.isDirectorForRec(director, internal)).isTrue();
        assertThat(PermissionUtil.isDirectorForRec(director, qms)).isFalse();
        assertThat(PermissionUtil.isDirectorForRec(qmsLead, qms)).isTrue();
        assertThat(PermissionUtil.isDirectorForRec(qmsLead, internal)).isFalse();
    }

    @Test
    void assignedAuditorQueueExcludesUnassignedCreator() {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        rec.setUploadedByUserEmail("creator@rra.gov.rw");
        rec.setAssignedAuditorEmails("auditor.dept@rra.gov.rw");

        UserInfo creator = user(Role.INTERNAL_AUDITOR);
        creator.setEmail("creator@rra.gov.rw");
        UserInfo assigned = user(Role.INTERNAL_AUDITOR);
        assigned.setEmail("auditor.dept@rra.gov.rw");

        assertThat(PermissionUtil.isAuditorForQueue(assigned, rec)).isTrue();
        assertThat(PermissionUtil.isAuditorForQueue(creator, rec)).isFalse();
    }

    private UserInfo user(Role role) {
        UserInfo user = new UserInfo();
        user.setRole(role);
        return user;
    }
}
