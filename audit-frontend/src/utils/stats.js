export const STATUS_ITEMS = [
  { key: 'fullyImplemented',     label: 'Fully Implemented',    short: 'Fully'   },
  { key: 'partiallyImplemented', label: 'Partially Implemented', short: 'Partial' },
  { key: 'notImplemented',       label: 'Not Implemented',       short: 'Not Impl.' },
  { key: 'beyondControl',        label: 'Beyond RRA Control',    short: 'Beyond'  },
  { key: 'notApplicable',        label: 'Not Applicable',        short: 'N/A'     },
];

// ── Shared status vocabulary ───────────────────────────────────
// Mirrors report-service ReportService.isFullyImplemented/isInProgress/
// isNotImplemented: the combined "implementationStatus + workflowStatus"
// string is the single rule everywhere (backend buildStats, trend,
// Dashboard matrix, Reports filters). Do NOT branch on validationStatus
// or implementationStatus alone — both drift from the backend.

/** Backend-equivalent: FULLY_IMPLEMENTED anywhere, or any VALIDATED token. */
export function isFullyImplemented(rec) {
  const v = `${rec?.implementationStatus || ''} ${rec?.workflowStatus || ''}`;
  return v.includes('FULLY_IMPLEMENTED') || v.includes('VALIDATED');
}

/** Backend-equivalent: IN_PROGRESS or PARTIALLY_IMPLEMENTED anywhere. */
export function isInProgressRec(rec) {
  const v = `${rec?.implementationStatus || ''} ${rec?.workflowStatus || ''}`;
  return v.includes('IN_PROGRESS') || v.includes('PARTIALLY_IMPLEMENTED');
}

/** Backend-equivalent: NOT_IMPLEMENTED anywhere (checked after fully). */
export function isNotImplementedRec(rec) {
  const v = `${rec?.implementationStatus || ''} ${rec?.workflowStatus || ''}`;
  return v.includes('NOT_IMPLEMENTED');
}

/** Backend-equivalent overdue rule: past deadline and not fully implemented. */
export function isOverdueRec(rec, today = new Date()) {
  if (!rec?.deadline || isFullyImplemented(rec)) return false;
  const due = new Date(rec.deadline);
  if (Number.isNaN(due.getTime())) return false;
  const d = new Date(due); d.setHours(0, 0, 0, 0);
  const t = new Date(today); t.setHours(0, 0, 0, 0);
  return d < t;
}

export function pct(num, total) {
  return total === 0 ? 0 : Math.round((num / total) * 100);
}

/** Single bucket rule shared by Dashboard + Reports (matches backend). */
function matrixBucket(rec) {
  if (isFullyImplemented(rec)) return 'fullyImplemented';
  if (isInProgressRec(rec)) return 'partiallyImplemented';
  return 'notImplemented';
}

// Group a flattened recommendation list by department using the shared
// backend-equivalent bucket rule. Keeps the legacy shape
// { total, fullyImplemented, partiallyImplemented, notImplemented,
//   beyondControl, notApplicable } so all existing charts keep working;
// beyondControl/notApplicable stay 0 until a dedicated dimension lands.
export function buildDeptStats(list) {
  const byDept = {};
  (list || []).forEach((rec) => {
    const dept = rec.responsibleDepartment || 'Unknown';
    if (!byDept[dept]) byDept[dept] = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
    byDept[dept].total++;
    byDept[dept][matrixBucket(rec)]++;
  });
  return byDept;
}

// Bucket a flattened recommendation list into one overall status summary
// using the same backend-equivalent rule as buildDeptStats.
export function buildOverallFromList(list) {
  const s = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
  (list || []).forEach((rec) => {
    s.total++;
    s[matrixBucket(rec)]++;
  });
  return s;
}