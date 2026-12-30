// Role constants and authorization utilities

export const ROLES = {
  INTERNAL_AUDITOR: 'INTERNAL_AUDITOR',
  QMS_AUDITOR: 'QMS_AUDITOR',
  DIRECTOR_IA: 'DIRECTOR_IA',
  TEAM_LEADER_QMS: 'TEAM_LEADER_QMS',
  DEPARTMENTAL_STAFF: 'DEPARTMENTAL_STAFF',
  DIRECTOR: 'DIRECTOR',
  ASSISTANT_COMMISSIONER: 'ASSISTANT_COMMISSIONER',
  COMMISSIONER: 'COMMISSIONER',
  COMMISSIONER_GENERAL: 'COMMISSIONER_GENERAL',
  ADMIN: 'ADMIN',
};

// ── Session accessors ──────────────────────────────────────────

export const getUserRole = () => localStorage.getItem('userRole');
export const getUserEmail = () => localStorage.getItem('userEmail');
export const getUserDepartment = () => localStorage.getItem('userDepartment');
export const getUserSubUnit = () => localStorage.getItem('userSubUnit');

export const getSignupApprovalDelegated = () =>
  localStorage.getItem('signupApprovalDelegated') === 'true';

export const logout = (navigateFn) => {
  localStorage.removeItem('jwtToken');
  localStorage.removeItem('sessionLastActivity');
  localStorage.removeItem('userEmail');
  localStorage.removeItem('userRole');
  localStorage.removeItem('userDepartment');
  localStorage.removeItem('userDivision');
  localStorage.removeItem('userSubUnit');
  localStorage.removeItem('userId');
  localStorage.removeItem('signupApprovalDelegated');
  navigateFn('/login', { replace: true });
};

// ── Role predicates ────────────────────────────────────────────

/** Directors and Team Leaders — the management / director-tier roles. */
export const isManagementRole = (role) =>
  role === ROLES.DIRECTOR_IA || role === ROLES.TEAM_LEADER_QMS;

/** Auditors (IA track + QMS track) — create recommendations and perform 1st validation. */
export const isAuditor = (role) =>
  role === ROLES.INTERNAL_AUDITOR || role === ROLES.QMS_AUDITOR;

/** Department focal person or staff — may submit recommendation evidence. */
export const canSubmitDepartmentEvidence = (role) => role === ROLES.DEPARTMENTAL_STAFF;

/** Auditee = the audited department user. Only sees recommendations after dispatch. */
export const isAuditee = (role) => role === ROLES.DEPARTMENTAL_STAFF;

/**
 * Departmental leadership (Access Matrix): Director, Assistant Commissioner, Commissioner.
 * Full Section/Unit-filtered access to their OWN department, own-department comments,
 * NO access to other departments. Not auditees — response/evidence submission stays with staff.
 */
export const isDepartmentalLeader = (role) =>
  role === ROLES.DIRECTOR ||
  role === ROLES.ASSISTANT_COMMISSIONER ||
  role === ROLES.COMMISSIONER;

/** Summary Matrix: Director IA, Unit Director (DIRECTOR), Team Leader QMS. */
export const canAccessSummaryMatrix = (role) =>
  role === ROLES.DIRECTOR_IA || role === ROLES.DIRECTOR || role === ROLES.TEAM_LEADER_QMS;

/** Department-scoped users (staff + leadership). */
export const isDepartmentScopedUser = (role) =>
  role === ROLES.DEPARTMENTAL_STAFF || isDepartmentalLeader(role);

/** Commissioner General — read-only view across both tracks. */
export const isCommissionerGeneral = (role) => role === ROLES.COMMISSIONER_GENERAL;

// ── Track helpers ──────────────────────────────────────────────

/** The track a role belongs to: 'AUDIT' | 'QMS' | null. */
export const trackForRole = (role) => {
  if (role === ROLES.INTERNAL_AUDITOR || role === ROLES.DIRECTOR_IA) return 'AUDIT';
  if (role === ROLES.QMS_AUDITOR || role === ROLES.TEAM_LEADER_QMS) return 'QMS';
  return null;
};

export const delegationTrackForRole = trackForRole;

// ── Permission grants ──────────────────────────────────────────

export const canUploadRecommendations = (role) =>
  role === ROLES.INTERNAL_AUDITOR ||
  role === ROLES.QMS_AUDITOR ||
  role === ROLES.DIRECTOR_IA ||
  role === ROLES.TEAM_LEADER_QMS;

export const canCreateRecommendation = canUploadRecommendations;
export const canEditAnyRecommendation = isManagementRole;
export const canSendReminders = canUploadRecommendations;
export const canRequestMeetings = isManagementRole;
export const canViewDepartmentRecommendations = (role) =>
  role === ROLES.DEPARTMENTAL_STAFF || isDepartmentalLeader(role);

export const canAccessAdminFeatures = (role) => role === ROLES.ADMIN;

export const canManageExistingUsers = (role) =>
  role === ROLES.ADMIN || isManagementRole(role);

export const canAccessUserManagement = (role, delegated = false) =>
  canManageExistingUsers(role) || canApproveSignups(role, delegated);

export const canApproveSignups = (role, delegated = false) =>
  isManagementRole(role) ||
  ((role === ROLES.INTERNAL_AUDITOR || role === ROLES.QMS_AUDITOR) && delegated === true);

export const canManageSignupApprovalDelegation = (role) => role === ROLES.ADMIN || isManagementRole(role);
export const isEligibleForSignupApprovalDelegation = isAuditor;

// ── Display helpers ────────────────────────────────────────────

export const getDirectorTitle = (role) => {
  if (role === ROLES.DIRECTOR_IA) return 'Director – Internal Audit & Integrity';
  if (role === ROLES.TEAM_LEADER_QMS) return 'Team Leader QMS';
  return 'Director';
};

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

// ── Dispatch visibility ────────────────────────────────────────

const DISPATCHED_WORKFLOW_STATUSES = new Set([
  'ASSIGNED_TO_FOCAL_PERSON',
  'ASSIGNED_TO_DEPARTMENT_DIRECTOR',
  'RETURNED_BY_AUDITOR',
  'RETURNED_TO_FOCAL_PERSON',
  'SUBMITTED_FOR_VALIDATION',
  'PROPOSED_TO_DIRECTOR',
  'VALIDATED_BY_DIRECTOR',
]);

export const isRecommendationDispatched = (rec) =>
  !!rec && (rec.dispatchedAt != null || DISPATCHED_WORKFLOW_STATUSES.has(rec.workflowStatus));

export const shouldHideFromAuditee = (role, rec) =>
  isAuditee(role) && !isRecommendationDispatched(rec);
