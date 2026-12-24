/**
 * implementationStatus.js — shared option list for the implementation-status
 * vocabulary (AuditRecommendation.ImplementationStatus on the backend).
 *
 * Both the department's own "Department Implementation Assessment" and the
 * auditor's verdict picker must offer the same six values with the same labels
 * and colours, otherwise the two statements stop being comparable. This module
 * is the single definition; it was lifted verbatim out of AuditorValidation.js
 * so that screen renders exactly as before.
 *
 * Department responses store their claim on
 * `department_responses.department_claimed_status`. Internal Audit owns
 * `audit_recommendations.implementation_status` and overwrites it on approval,
 * so the two are deliberately kept separate.
 */
export const IMPL_OPTIONS = [
  { value: 'FULLY_IMPLEMENTED', label: 'Fully Implemented', color: 'var(--success)', desc: 'Evidence confirms the recommendation is fully implemented.' },
  { value: 'PARTIALLY_IMPLEMENTED', label: 'Partially Implemented', color: 'var(--warning)', desc: 'Some actions done; further work remains.' },
  { value: 'IN_PROGRESS', label: 'In Progress', color: 'var(--info)', desc: 'Implementation has started but is not complete.' },
  { value: 'NOT_IMPLEMENTED', label: 'Not Implemented', color: 'var(--danger)', desc: 'No adequate implementation/evidence provided.' },
  { value: 'NOT_APPLICABLE', label: 'Not Applicable', color: 'var(--brand-400)', desc: 'The recommendation no longer applies.' },
  { value: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA Management Control', color: 'var(--neutral-status)', desc: 'Outside the authority of RRA management.' },
];

// Department reports exclude the legacy In Progress value; auditors keep the full list.
export const DEPARTMENT_IMPL_OPTIONS = IMPL_OPTIONS.filter((option) => option.value !== 'IN_PROGRESS');

/** Look up one option by its enum value, or undefined when unrecognised/absent. */
export const implOption = (value) =>
  IMPL_OPTIONS.find((option) => option.value === value);

/**
 * Label for a stored value, or `fallback` (default "Not provided") when the
 * response predates the department assessment feature or carries no value.
 */
export const implLabel = (value, fallback = 'Not provided') => {
  const option = implOption(value);
  return option ? option.label : fallback;
};

/** True when a justification must accompany this assessment at submit time. */
export const requiresJustification = (value) =>
  Boolean(value) && value !== 'FULLY_IMPLEMENTED';
