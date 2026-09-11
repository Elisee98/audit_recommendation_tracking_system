export const STATUS_META = {
  FULLY_IMPLEMENTED:            { label: 'Fully implemented',      className: 'am-badge-green' },
  PARTIALLY_IMPLEMENTED:        { label: 'Partially implemented',  className: 'am-badge-yellow' },
  IN_PROGRESS:                  { label: 'In progress',            className: 'am-badge-yellow' },
  NOT_IMPLEMENTED:              { label: 'Not implemented',        className: 'am-badge-red' },
  BEYOND_RRA_MANAGEMENT_CONTROL:{ label: 'Beyond RRA control',     className: 'am-badge-purple' },
  NOT_APPLICABLE:               { label: 'Not applicable',         className: 'am-badge-blue' },
  PENDING:                      { label: 'Pending review',         className: 'am-badge-grey' },
};

export const LEGEND = [
  { key: 'FULLY_IMPLEMENTED', label: 'Fully implemented', className: 'am-badge-green' },
  { key: 'PARTIALLY_IMPLEMENTED', label: 'Partially implemented', className: 'am-badge-yellow' },
  { key: 'NOT_IMPLEMENTED', label: 'Not implemented', className: 'am-badge-red' },
  { key: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA control', className: 'am-badge-purple' },
  { key: 'NOT_APPLICABLE', label: 'Not applicable', className: 'am-badge-blue' },
  { key: 'PENDING', label: 'Pending review', className: 'am-badge-grey' },
];

// Auditor / director monitoring view stage labels.
export const STAGE_LABELS_AUDITOR = {
  DRAFT: 'New — being authored',
  PENDING_DISPATCH: 'Pending — not yet dispatched',
  FORWARDED_TO_INTERNAL_AUDIT: 'Forwarded for Internal Audit review',
  ASSIGNED_TO_DEPARTMENT_DIRECTOR: 'At department director — awaiting assignment',
  ASSIGNED_TO_FOCAL_PERSON: 'Open — awaiting evidence',
  RETURNED_BY_AUDITOR: 'Returned — awaiting resubmit',
  RETURNED_BY_DIRECTOR: 'Returned by director — awaiting resubmit',
  RETURNED_TO_FOCAL_PERSON: 'Returned — awaiting resubmit',
  SUBMITTED_FOR_VALIDATION: 'In validation',
  AUDITOR_VALIDATED: 'Validated by auditor',
  RETURNED_TO_AUDITOR: 'Back at auditor',
  PROPOSED_TO_DIRECTOR: 'At director',
  VALIDATED_BY_DIRECTOR: 'Closed (final)',
  ASSIGNED_TO_STAFF: 'With implementing staff',
};

// Department monitoring / evidence-page stage labels.
export const STAGE_LABELS_DEPARTMENT = {
  DRAFT: 'Draft',
  PENDING_DISPATCH: 'Awaiting dispatch',
  FORWARDED_TO_INTERNAL_AUDIT: 'Forwarded for Internal Audit review',
  ASSIGNED_TO_DEPARTMENT_DIRECTOR: 'At department director — awaiting assignment',
  ASSIGNED_TO_FOCAL_PERSON: 'Open — awaiting evidence',
  RETURNED_BY_AUDITOR: 'Returned — awaiting resubmit',
  RETURNED_TO_FOCAL_PERSON: 'Returned — awaiting resubmit',
  RETURNED_BY_DIRECTOR: 'Returned — awaiting resubmit',
  SUBMITTED_FOR_VALIDATION: 'In validation',
  AUDITOR_VALIDATED: 'In validation',
  RETURNED_TO_AUDITOR: 'Back at auditor',
  PROPOSED_TO_DIRECTOR: 'At director',
  VALIDATED_BY_DIRECTOR: 'Closed (final)',
  ASSIGNED_TO_STAFF: 'With implementing staff',
};

// Status shown in the matrix: the validation verdict when one exists, otherwise the
// implementation status recorded on the recommendation, otherwise "pending".
export const resolveStatus = (r) => r.validationStatus || r.implementationStatus || 'PENDING';