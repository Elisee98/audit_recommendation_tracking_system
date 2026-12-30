import { MATRIX_COLUMNS, buildMatrixParams, fmtPct, periodError, todayIso } from './summaryMatrix';

describe('summaryMatrix utils', () => {
  test('matrix columns cover TNR/FI/PI/NI/NA/Beyond/C+D/percentages', () => {
    const keys = MATRIX_COLUMNS.map((c) => c.key);
    expect(keys).toEqual(['label', 'tnr', 'fi', 'pi', 'ni', 'notApplicable', 'beyondControl',
      'cPlusD', 'pctFi', 'pctPi', 'pctNi', 'pctCPlusD']);
  });

  test('percent formatter keeps one decimal', () => {
    expect(fmtPct(50)).toBe('50.0%');
    expect(fmtPct(0)).toBe('0.0%');
  });

  test('today ISO is yyyy-MM-dd', () => {
    expect(todayIso()).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  test('buildMatrixParams omits blank and invalid dates (never sends empty strings)', () => {
    expect(buildMatrixParams('', '').toString()).toBe('');
    expect(buildMatrixParams('2025-07-01', '2026-06-30').toString())
      .toBe('dateFrom=2025-07-01&dateTo=2026-06-30');
    expect(buildMatrixParams('not-a-date', '2026-06-30').get('dateFrom')).toBeNull();
    expect(buildMatrixParams('2025-07-01', '').get('dateTo')).toBeNull();
  });

  test('periodError catches invalid and reversed ranges', () => {
    expect(periodError('2026-06-30', '2025-07-01')).toMatch(/on or before/);
    expect(periodError('bad', '')).toMatch(/valid calendar date/);
    expect(periodError('2025-07-01', '2026-06-30')).toBe('');
    expect(periodError('', '')).toBe('');
  });
});
