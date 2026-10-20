import { canAccessSummaryMatrix, ROLES } from '../utils/roleUtils';

describe('summaryMatrix role gate', () => {
  test('Director IA, Unit Director (DIRECTOR) and Team Leader QMS only', () => {
    expect(canAccessSummaryMatrix(ROLES.DIRECTOR_IA)).toBe(true);
    expect(canAccessSummaryMatrix(ROLES.DIRECTOR)).toBe(true);
    expect(canAccessSummaryMatrix(ROLES.TEAM_LEADER_QMS)).toBe(true);
    // Department leadership above unit level is NOT matrix-authorized (fail closed).
    expect(canAccessSummaryMatrix(ROLES.ASSISTANT_COMMISSIONER)).toBe(false);
    expect(canAccessSummaryMatrix(ROLES.COMMISSIONER)).toBe(false);
    expect(canAccessSummaryMatrix(ROLES.INTERNAL_AUDITOR)).toBe(false);
    expect(canAccessSummaryMatrix(ROLES.DEPARTMENTAL_STAFF)).toBe(false);
    expect(canAccessSummaryMatrix(ROLES.ADMIN)).toBe(false);
    expect(canAccessSummaryMatrix(ROLES.COMMISSIONER_GENERAL)).toBe(false);
  });
});
