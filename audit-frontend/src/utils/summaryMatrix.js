export const MATRIX_COLUMNS = [
  { key: 'label', label: 'Department / Unit' },
  { key: 'tnr', label: 'TNR (A)' },
  { key: 'fi', label: 'FI (B)', status: 'FULLY_IMPLEMENTED' },
  { key: 'pi', label: 'PI (C)', status: 'PARTIALLY_IMPLEMENTED' },
  { key: 'ni', label: 'NI (D)', status: 'NOT_IMPLEMENTED' },
  { key: 'notApplicable', label: 'N/A', status: 'NOT_APPLICABLE' },
  { key: 'beyondControl', label: 'Beyond Control', status: 'BEYOND_RRA_MANAGEMENT_CONTROL' },
  { key: 'cPlusD', label: 'C + D' },
  { key: 'pctFi', label: '% FI', pct: true },
  { key: 'pctPi', label: '% PI', pct: true },
  { key: 'pctNi', label: '% NI', pct: true },
  { key: 'pctCPlusD', label: '% C+D', pct: true },
];

export const fmtPct = (v) => `${Number(v || 0).toFixed(1)}%`;

export const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

export const isValidIsoDate = (v) => {
  if (!v) return false;
  if (!DATE_RE.test(v)) return false;
  const [y, m, d] = v.split('-').map(Number);
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  const dt = new Date(`${v}T00:00:00`);
  return !Number.isNaN(dt.getTime())
    && dt.getFullYear() === y && dt.getMonth() + 1 === m && dt.getDate() === d;
};

/** Query params for the matrix endpoints. Blank/invalid values are omitted, never sent as empty strings. */
export const buildMatrixParams = (dateFrom = '', dateTo = '') => {
  const params = new URLSearchParams();
  const from = (dateFrom || '').trim();
  const to = (dateTo || '').trim();
  if (isValidIsoDate(from)) params.set('dateFrom', from);
  if (isValidIsoDate(to)) params.set('dateTo', to);
  return params;
};

export const periodError = (dateFrom = '', dateTo = '') => {
  const from = (dateFrom || '').trim();
  const to = (dateTo || '').trim();
  if (from && !isValidIsoDate(from)) return 'Start date is not a valid calendar date (YYYY-MM-DD).';
  if (to && !isValidIsoDate(to)) return 'End date is not a valid calendar date (YYYY-MM-DD).';
  if (from && to && from > to) return 'Invalid reporting period: start date must be on or before end date.';
  return '';
};

export const todayIso = () => new Date().toISOString().slice(0, 10);
