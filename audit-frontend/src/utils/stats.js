export const STATUS_ITEMS = [
  { key: 'fullyImplemented',     label: 'Fully Implemented',    short: 'Fully'   },
  { key: 'partiallyImplemented', label: 'Partially Implemented', short: 'Partial' },
  { key: 'notImplemented',       label: 'Not Implemented',       short: 'Not Impl.' },
  { key: 'beyondControl',        label: 'Beyond RRA Control',    short: 'Beyond'  },
  { key: 'notApplicable',        label: 'Not Applicable',        short: 'N/A'     },
];

export function pct(num, total) {
  return total === 0 ? 0 : Math.round((num / total) * 100);
}

// Group a flattened recommendation list by department and bucket each row by its
// recorded validation status.
export function buildDeptStats(list) {
  const byDept = {};
  list.forEach((rec) => {
    const vs = rec.validationStatus || 'NOT_IMPLEMENTED';
    const dept = rec.responsibleDepartment || 'Unknown';
    if (!byDept[dept]) byDept[dept] = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
    byDept[dept].total++;
    if (vs === 'FULLY_IMPLEMENTED')                    byDept[dept].fullyImplemented++;
    else if (vs === 'PARTIALLY_IMPLEMENTED')           byDept[dept].partiallyImplemented++;
    else if (vs === 'BEYOND_RRA_MANAGEMENT_CONTROL')   byDept[dept].beyondControl++;
    else if (vs === 'NOT_APPLICABLE')                  byDept[dept].notApplicable++;
    else                                               byDept[dept].notImplemented++;
  });
  return byDept;
}

// Bucket a flattened recommendation list into one overall status summary.
export function buildOverallFromList(list) {
  const s = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
  list.forEach((rec) => {
    const vs = rec.validationStatus || 'NOT_IMPLEMENTED';
    s.total++;
    if (vs === 'FULLY_IMPLEMENTED')                    s.fullyImplemented++;
    else if (vs === 'PARTIALLY_IMPLEMENTED')           s.partiallyImplemented++;
    else if (vs === 'BEYOND_RRA_MANAGEMENT_CONTROL')   s.beyondControl++;
    else if (vs === 'NOT_APPLICABLE')                  s.notApplicable++;
    else                                               s.notImplemented++;
  });
  return s;
}