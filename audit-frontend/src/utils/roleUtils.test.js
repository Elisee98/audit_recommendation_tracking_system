import {
  ROLES,
  isManagementRole,
  isAuditor,
  canManageExistingUsers,
  canApproveSignups,
  canManageSignupApprovalDelegation,
  isEligibleForSignupApprovalDelegation,
  delegationTrackForRole,
} from './roleUtils';

describe('roleUtils', () => {
  describe('canManageSignupApprovalDelegation', () => {
    it('allows ADMIN, Director IA and Team Leader QMS', () => {
      expect(canManageSignupApprovalDelegation(ROLES.ADMIN)).toBe(true);
      expect(canManageSignupApprovalDelegation(ROLES.DIRECTOR_IA)).toBe(true);
      expect(canManageSignupApprovalDelegation(ROLES.TEAM_LEADER_QMS)).toBe(true);
    });

    it('does not allow auditors or staff', () => {
      expect(canManageSignupApprovalDelegation(ROLES.INTERNAL_AUDITOR)).toBe(false);
      expect(canManageSignupApprovalDelegation(ROLES.QMS_AUDITOR)).toBe(false);
      expect(canManageSignupApprovalDelegation(ROLES.DEPARTMENTAL_STAFF)).toBe(false);
    });
  });

  describe('isManagementRole', () => {
    it('recognises Directors and Team Leaders', () => {
      expect(isManagementRole(ROLES.DIRECTOR_IA)).toBe(true);
      expect(isManagementRole(ROLES.TEAM_LEADER_QMS)).toBe(true);
      expect(isManagementRole(ROLES.DIRECTOR)).toBe(false);
      expect(isManagementRole(ROLES.ADMIN)).toBe(false);
    });
  });

  describe('canManageExistingUsers', () => {
    it('allows admins and management roles', () => {
      expect(canManageExistingUsers(ROLES.ADMIN)).toBe(true);
      expect(canManageExistingUsers(ROLES.DIRECTOR_IA)).toBe(true);
      expect(canManageExistingUsers(ROLES.TEAM_LEADER_QMS)).toBe(true);
      expect(canManageExistingUsers(ROLES.INTERNAL_AUDITOR)).toBe(false);
    });
  });

  describe('canApproveSignups', () => {
    it('allows management roles and delegated auditors', () => {
      expect(canApproveSignups(ROLES.DIRECTOR_IA)).toBe(true);
      expect(canApproveSignups(ROLES.TEAM_LEADER_QMS)).toBe(true);
      expect(canApproveSignups(ROLES.INTERNAL_AUDITOR, true)).toBe(true);
      expect(canApproveSignups(ROLES.INTERNAL_AUDITOR, false)).toBe(false);
    });
  });

  describe('isEligibleForSignupApprovalDelegation', () => {
    it('only auditors are eligible', () => {
      expect(isEligibleForSignupApprovalDelegation(ROLES.INTERNAL_AUDITOR)).toBe(true);
      expect(isEligibleForSignupApprovalDelegation(ROLES.QMS_AUDITOR)).toBe(true);
      expect(isEligibleForSignupApprovalDelegation(ROLES.DIRECTOR_IA)).toBe(false);
    });
  });

  describe('delegationTrackForRole', () => {
    it('maps tracks correctly', () => {
      expect(delegationTrackForRole(ROLES.INTERNAL_AUDITOR)).toBe('AUDIT');
      expect(delegationTrackForRole(ROLES.QMS_AUDITOR)).toBe('QMS');
      expect(delegationTrackForRole(ROLES.DIRECTOR_IA)).toBe('AUDIT');
      expect(delegationTrackForRole(ROLES.TEAM_LEADER_QMS)).toBe('QMS');
      expect(delegationTrackForRole(ROLES.DEPARTMENTAL_STAFF)).toBeNull();
    });
  });
});
