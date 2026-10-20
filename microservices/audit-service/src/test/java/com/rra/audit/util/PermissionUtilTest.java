package com.rra.audit.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import org.junit.jupiter.api.Test;

/**
 * Queue visibility + authorization for recommendation ownership. The uploader
 * is recorded for history; the assigned responsible auditor is the queue
 * owner. Pinned behavior: isAuditorForRec (track routing) is unchanged.
 */
class PermissionUtilTest {

    private AuditRecommendation rec(String assignedAuditorEmails, String uploaderEmail) {
        AuditRecommendation rec = new AuditRecommendation();
        rec.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        rec.setUploadedByUserEmail(uploaderEmail);
        rec.setAssignedAuditorEmails(assignedAuditorEmails);
        rec.setWorkflowStatus(AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT);
        return rec;
    }

    private UserInfo auditor(String email) {
        UserInfo u = new UserInfo();
        u.setEmail(email);
        u.setRole(Role.INTERNAL_AUDITOR);
        return u;
    }

    @Test
    void assignedAuditorSeesRecInQueue() {
        AuditRecommendation rec = rec("auditor.dept@rra.gov.rw", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("auditor.dept@rra.gov.rw"), rec)).isTrue();
    }

    @Test
    void creatorWithoutAssignmentDoesNotSeeRecInQueue() {
        AuditRecommendation rec = rec("auditor.dept@rra.gov.rw", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("creator@rra.gov.rw"), rec)).isFalse();
    }

    @Test
    void unrelatedAuditorDoesNotSeeRecInQueue() {
        AuditRecommendation rec = rec("auditor.dept@rra.gov.rw", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("other@rra.gov.rw"), rec)).isFalse();
    }

    @Test
    void assignmentIsCaseInsensitive() {
        AuditRecommendation rec = rec("Auditor.Dept@RRA.Gov.RW", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("auditor.dept@rra.gov.rw"), rec)).isTrue();
    }

    @Test
    void multipleAssignedAuditorsAllSeeRec() {
        AuditRecommendation rec = rec("a@rra.gov.rw,b@rra.gov.rw", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("b@rra.gov.rw"), rec)).isTrue();
    }

    @Test
    void uploaderWhoIsAlsoAssignedAuditorSeesRec() {
        AuditRecommendation rec = rec("creator@rra.gov.rw", "creator@rra.gov.rw");
        assertThat(PermissionUtil.isAuditorForQueue(auditor("creator@rra.gov.rw"), rec)).isTrue();
    }

    @Test
    void nullSafety() {
        assertThat(PermissionUtil.isAuditorForQueue(null, null)).isFalse();
        assertThat(PermissionUtil.isAuditorForQueue(auditor("a@rra.gov.rw"), null)).isFalse();
        assertThat(PermissionUtil.isAuditorForAssignment(null, null)).isFalse();
    }

    @Test
    void queueStatusesMatchWorkflowEnum() {
        AuditRecommendation.WorkflowStatus[] statuses = PermissionUtil.AUDIT_QUEUE_STATUSES.toArray(new AuditRecommendation.WorkflowStatus[0]);
        assertThat(statuses).contains(
                AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT,
                AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION,
                AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED,
                AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR,
                AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR,
                AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
    }
}
