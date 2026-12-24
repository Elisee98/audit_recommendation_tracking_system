import {
  IMPL_OPTIONS,
  DEPARTMENT_IMPL_OPTIONS,
  implLabel,
  implOption,
  requiresJustification,
} from './implementationStatus';

/**
 * Both department submission paths (DepartmentEvidencePage and
 * DepartmentResponseModal) rely on these rules, and the backend
 * (DepartmentResponseService.submitToAuditor) enforces the same conditions.
 * They are asserted here so the two forms cannot drift apart.
 */
describe('implementationStatus', () => {
  it('omits In Progress from department choices while retaining it for auditors', () => {
    expect(DEPARTMENT_IMPL_OPTIONS.map(o => o.value)).not.toContain('IN_PROGRESS');
    expect(IMPL_OPTIONS.map(o => o.value)).toContain('IN_PROGRESS');
  });

  it('offers the six statuses with human labels', () => {
    expect(IMPL_OPTIONS).toHaveLength(6);
    expect(IMPL_OPTIONS.map(o => o.value)).toEqual([
      'FULLY_IMPLEMENTED',
      'PARTIALLY_IMPLEMENTED',
      'IN_PROGRESS',
      'NOT_IMPLEMENTED',
      'NOT_APPLICABLE',
      'BEYOND_RRA_MANAGEMENT_CONTROL',
    ]);
    IMPL_OPTIONS.forEach((o) => {
      expect(o.label).toBeTruthy();
      expect(o.desc).toBeTruthy();
      // Raw enum values must never leak into the UI.
      expect(o.label).not.toBe(o.value);
    });
  });

  it('requires a justification for every status except Fully Implemented', () => {
    expect(requiresJustification('FULLY_IMPLEMENTED')).toBe(false);
    IMPL_OPTIONS.filter(o => o.value !== 'FULLY_IMPLEMENTED').forEach((o) => {
      expect(requiresJustification(o.value)).toBe(true);
    });
  });

  it('treats a missing status as not requiring justification, but never as valid', () => {
    // An absent value must not silently satisfy the submit-time rule; the forms
    // check for it separately before submitting.
    expect(requiresJustification('')).toBe(false);
    expect(requiresJustification(null)).toBe(false);
    expect(implLabel('')).toBe('Not provided');
    expect(implLabel(null)).toBe('Not provided');
  });

  it('labels known values and falls back for legacy responses', () => {
    expect(implLabel('FULLY_IMPLEMENTED')).toBe('Fully Implemented');
    expect(implLabel('PARTIALLY_IMPLEMENTED')).toBe('Partially Implemented');
    expect(implLabel('SOMETHING_ELSE')).toBe('Not provided');
    expect(implOption('FULLY_IMPLEMENTED').color).toBeTruthy();
    expect(implOption('NOPE')).toBeUndefined();
  });
});
