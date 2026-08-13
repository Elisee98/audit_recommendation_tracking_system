const TERMINAL_OUTCOMES = new Set([
  'FULLY_IMPLEMENTED',
  'NOT_APPLICABLE',
  'BEYOND_RRA_MANAGEMENT_CONTROL',
]);

const VALIDATION_IN_PROGRESS = new Set([
  'SUBMITTED_FOR_VALIDATION',
  'AUDITOR_VALIDATED',
  'PROPOSED_TO_DIRECTOR',
  'RETURNED_TO_AUDITOR',
]);

export const recommendationOutcome = (recommendation) =>
  recommendation?.validationStatus || recommendation?.implementationStatus || 'PENDING';

export const isTerminalRecommendation = (recommendation) =>
  TERMINAL_OUTCOMES.has(recommendationOutcome(recommendation));

export const canDepartmentSubmitEvidence = (recommendation) => {
  if (!recommendation?.dispatchedAt) return false;
  if (isTerminalRecommendation(recommendation)) return false;
  if (VALIDATION_IN_PROGRESS.has(recommendation.workflowStatus)) return false;
  if (recommendation.workflowStatus === 'VALIDATED_BY_DIRECTOR' && !recommendation.validationStatus) return false;
  return true;
};

export { TERMINAL_OUTCOMES, VALIDATION_IN_PROGRESS };
