// Role utility functions

export const ROLES = {
  INTERNAL_AUDITOR: 'INTERNAL_AUDITOR',
  QMS_AUDITOR: 'QMS_AUDITOR',
  DIRECTOR_IA: 'DIRECTOR_IA',
  TEAM_LEADER_QMS: 'TEAM_LEADER_QMS',
  DEPARTMENTAL_STAFF: 'DEPARTMENTAL_STAFF',
  COMMISSIONER_GENERAL: 'COMMISSIONER_GENERAL',
  ADMIN: 'ADMIN',
};

export const getUserRole = () => {
  return localStorage.getItem('userRole');
};

export const getUserEmail = () => {
  return localStorage.getItem('userEmail');
};

export const getUserDepartment = () => {
  return localStorage.getItem('userDepartment');
};

/** True when the logged-in auditor is an ADMIN-delegated backup signup approver. */
export const getSignupApprovalDelegated = () => {
  return localStorage.getItem('signupApprovalDelegated') === 'true';
};

/**
 * Signup-approval gating. Directors are permanent approvers; auditors approve only
 * when ADMIN has explicitly delegated the capability (never ADMIN itself).
 */
export const canApproveSignups = (role, delegated = false) => {
  return role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS ||
         ((role === ROLES.INTERNAL_AUDITOR || role === ROLES.QMS_AUDITOR) && delegated === true);
};

/** Only ADMIN can grant/revoke the delegated backup signup-approval capability. */
export const canManageSignupApprovalDelegation = (role) => role === ROLES.ADMIN;

/** Full account administration and database backups belong to ADMIN only. */
export const canAccessAdminFeatures = (role) => role === ROLES.ADMIN;

/** Existing-user management; only ADMIN may create new accounts. */
export const canManageExistingUsers = (role) =>
  role === ROLES.ADMIN || role === ROLES.DIRECTOR_IA || role === ROLES.TEAM_LEADER_QMS;

/** ADMIN sees accounts; directors and delegated auditors see signup approvals. */
export const canAccessUserManagement = (role, delegated = false) =>
  canManageExistingUsers(role) || canApproveSignups(role, delegated);

/** The roles eligible for ADMIN-delegated signup approval (auditors, per track). */
export const isEligibleForSignupApprovalDelegation = (role) =>
  role === ROLES.INTERNAL_AUDITOR || role === ROLES.QMS_AUDITOR;

/** The track a delegation applies to: 'AUDIT' | 'QMS' | null. */
export const delegationTrackForRole = (role) => trackForRole(role);

export const canUploadRecommendations = (role) => {
  return role === ROLES.INTERNAL_AUDITOR ||
         role === ROLES.QMS_AUDITOR ||
         role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

// Auditors, directors, QMS team leader, commissioners and admin can CREATE new recommendations
export const canCreateRecommendation = (role) => {
  return role === ROLES.INTERNAL_AUDITOR ||
         role === ROLES.QMS_AUDITOR ||
         role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

export const canEditAnyRecommendation = (role) => {
  return role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

export const canSendReminders = (role) => {
  return role === ROLES.INTERNAL_AUDITOR ||
         role === ROLES.QMS_AUDITOR ||
         role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

export const canRequestMeetings = (role) => {
  return role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

export const canViewDepartmentRecommendations = (role) => {
  return role === ROLES.DEPARTMENTAL_STAFF;
};

/** Commissioner General — read-only view of all recommendations across both tracks, PDF/Excel export only. */
export const isCommissionerGeneral = (role) => role === ROLES.COMMISSIONER_GENERAL;

/** Department focal person or staff — may submit recommendation evidence to Internal Audit */
export const canSubmitDepartmentEvidence = (role) => {
  return role === ROLES.DEPARTMENTAL_STAFF;
};

/** Auditee = the audited department user. They may only see recommendations once officially dispatched. */
export const isAuditee = (role) => role === ROLES.DEPARTMENTAL_STAFF;

/** Workflow statuses that only exist AFTER a recommendation has been dispatched to its department. */
const DISPATCHED_WORKFLOW_STATUSES = new Set([
  'ASSIGNED_TO_FOCAL_PERSON',
  'RETURNED_BY_AUDITOR',
  'RETURNED_TO_FOCAL_PERSON',
  'SUBMITTED_FOR_VALIDATION',
  'PROPOSED_TO_DIRECTOR',
  'VALIDATED_BY_DIRECTOR',
]);

/** True when a recommendation has officially been dispatched (dispatchedAt set, or a post-dispatch workflow status). */
export const isRecommendationDispatched = (rec) =>
  !!rec && (rec.dispatchedAt != null || DISPATCHED_WORKFLOW_STATUSES.has(rec.workflowStatus));

/** True when an auditee must NOT see this recommendation yet (pre-dispatch). */
export const shouldHideFromAuditee = (role, rec) =>
  isAuditee(role) && !isRecommendationDispatched(rec);

export const isDirector = (role) => {
  return role === ROLES.DIRECTOR_IA || role === ROLES.TEAM_LEADER_QMS;
};

/** Auditors (audit track + QMS track) — create recommendations and perform the 1st validation. */
export const isAuditor = (role) => {
  return role === ROLES.INTERNAL_AUDITOR || role === ROLES.QMS_AUDITOR;
};

/** The track a role belongs to: 'AUDIT' (IA/EA), 'QMS', or null. */
export const trackForRole = (role) => {
  if (role === ROLES.INTERNAL_AUDITOR || role === ROLES.DIRECTOR_IA) return 'AUDIT';
  if (role === ROLES.QMS_AUDITOR || role === ROLES.TEAM_LEADER_QMS) return 'QMS';
  return null;
};

/** Recommendation-type options offered to a creator, by track. */
export const recommendationTypeOptions = (role) => {
  if (role === ROLES.QMS_AUDITOR || role === ROLES.TEAM_LEADER_QMS) {
    return [
      { value: 'QMS/IA', label: 'Internal QMS (QMS/IA)' },
      { value: 'QMS/EA', label: 'External QMS (QMS/EA)' },
    ];
  }
  return [
    { value: 'IA', label: 'Internal Audit (IA)' },
    { value: 'EA', label: 'External Audit (EA)' },
  ];
};

export const isDirectorIA = (role) => role === ROLES.DIRECTOR_IA || role === ROLES.TEAM_LEADER_QMS;

// All management roles that see the management/director-style dashboard
export const isManagementRole = (role) => {
  return role === ROLES.DIRECTOR_IA ||
         role === ROLES.TEAM_LEADER_QMS;
};

export const getDirectorTitle = (role) => {
  if (role === ROLES.DIRECTOR_IA) return 'Director – Internal Audit & Integrity';
  if (role === ROLES.TEAM_LEADER_QMS) return 'Team Leader QMS';
  return 'Director';
};

/**
 * Clears all session data from localStorage and navigates to /login.
 * Call this from every "Logout" button so the ProtectedRoute
 * redirects back to login when the user presses the browser Back button.
 *
 * @param {Function} navigateFn – react-router-dom's navigate() function
 */
export const logout = (navigateFn) => {
  localStorage.removeItem('jwtToken');
  localStorage.removeItem('userEmail');
  localStorage.removeItem('userRole');
  localStorage.removeItem('userDepartment');
  localStorage.removeItem('userId');
  localStorage.removeItem('signupApprovalDelegated');
  navigateFn('/login', { replace: true });
};

