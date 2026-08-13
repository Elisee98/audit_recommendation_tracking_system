import * as XLSX from 'xlsx';
import { jsPDF } from 'jspdf';
import autoTable from 'jspdf-autotable';

/* ════════════════════════════════════════════════════════════════
   Client-side "Implementation Status Matrix" export engine.
   Filters the recommendation dataset by the ACTIVE department
   context AND the checked/selected personnel, then writes the
   matrix (Department | Total | Fully | Partial | Not Impl. |
   Beyond | N/A | Rate) to .xlsx or .pdf entirely in the browser.
   ════════════════════════════════════════════════════════════════ */

const MATRIX_HEADERS = ['Department', 'Total', 'Fully', 'Partial', 'Not Impl.', 'Beyond', 'N/A', 'Rate'];

const PERSON_FIELDS = ['assignedFocalPerson', 'assignedImplementingStaff', 'responsibleStaff'];

function normalizePerson(value) {
  return value && typeof value === 'string' ? value.trim() : '';
}

/** Distinct personnel mentioned on a recommendation (focal person, implementing staff, responsible staff). */
export function collectPeople(recs) {
  const set = new Set();
  (recs || []).forEach((r) => {
    PERSON_FIELDS.forEach((k) => {
      const v = normalizePerson(r[k]);
      if (v) set.add(v);
    });
  });
  return [...set].sort((a, b) => a.localeCompare(b));
}

/** Filter by department context AND selected personnel (empty people list = All People). */
export function filterMatrixDataset(recs, { department = null, people = [] }) {
  const want = Array.isArray(people) ? people.filter((p) => normalizePerson(p)) : [];
  return (recs || []).filter((r) => {
    if (department && (r.responsibleDepartment || 'Unknown') !== department) return false;
    if (want.length > 0) {
      const hit = PERSON_FIELDS.some((k) => want.includes(normalizePerson(r[k])));
      if (!hit) return false;
    }
    return true;
  });
}

function bucketOf(rec) {
  switch (rec.validationStatus || rec.implementationStatus || 'NOT_IMPLEMENTED') {
    case 'FULLY_IMPLEMENTED':            return 'fullyImplemented';
    case 'PARTIALLY_IMPLEMENTED':
    case 'IN_PROGRESS':                  return 'partiallyImplemented';
    case 'BEYOND_RRA_MANAGEMENT_CONTROL': return 'beyondControl';
    case 'NOT_APPLICABLE':               return 'notApplicable';
    default:                             return 'notImplemented';
  }
}

function emptyTotals() {
  return { total: 0, fullyImplemented: 0, partiallyImplemented: 0, notImplemented: 0, beyondControl: 0, notApplicable: 0 };
}

/** Aggregate the filtered dataset into the matrix row shape (matches the on-screen columns). */
export function buildMatrixRows(dataset) {
  const byDept = {};
  const overall = emptyTotals();
  (dataset || []).forEach((r) => {
    const dept = r.responsibleDepartment || 'Unknown';
    if (!byDept[dept]) byDept[dept] = emptyTotals();
    byDept[dept].total++;
    byDept[dept][bucketOf(r)]++;
    overall.total++;
    overall[bucketOf(r)]++;
  });

  const rows = Object.entries(byDept)
    .sort((a, b) => b[1].total - a[1].total)
    .map(([dept, s]) => ({
      Department: dept,
      Total: s.total,
      Fully: s.fullyImplemented,
      Partial: s.partiallyImplemented,
      'Not Impl.': s.notImplemented,
      Beyond: s.beyondControl,
      'N/A': s.notApplicable,
      Rate: `${Math.round((s.fullyImplemented / Math.max(s.total, 1)) * 100)}%`,
    }));

  rows.push({
    Department: 'Total',
    Total: overall.total,
    Fully: overall.fullyImplemented,
    Partial: overall.partiallyImplemented,
    'Not Impl.': overall.notImplemented,
    Beyond: overall.beyondControl,
    'N/A': overall.notApplicable,
    Rate: `${Math.round((overall.fullyImplemented / Math.max(overall.total, 1)) * 100)}%`,
  });

  return rows;
}

/** Human-readable export meta line, e.g. "Department: DTD · People: 2 · RRA ARTS". */
export function exportMeta(dataset, { department = null, people = [] } = {}) {
  const bits = [];
  bits.push(`Department: ${department || 'All Departments'}`);
  bits.push(`People: ${people && people.length ? people.join(', ') : 'All People'}`);
  bits.push(`Recommendations: ${dataset.length}`);
  return bits.join('  |  ');
}

function sanitizeFilename(part) {
  return (part || 'all').replace(/[^a-zA-Z0-9_-]/g, '_');
}

/** Flatten a recommendation to a plain row for the raw (second) Excel sheet. */
function recToRow(r) {
  return {
    'Finding ID': r.recommendationNumber || 'N/A',
    'Audit engagement': r.auditEngagementTitle || 'N/A',
    'Finding': r.findingTitle || 'N/A',
    'Recommendation': r.recommendation || 'N/A',
    'Department': r.responsibleDepartment || 'N/A',
    'Audit Type': r.auditType || 'N/A',
    'Recommendation Type': r.recommendationType || 'N/A',
    'Status': (r.validationStatus || r.implementationStatus || 'PENDING').replace(/_/g, ' '),
    'Focal Person': r.assignedFocalPerson || '—',
    'Implementing Staff': r.assignedImplementingStaff || '—',
    'Responsible Staff': r.responsibleStaff || '—',
    'Deadline': r.initialDeadline || r.deadline || '—',
    'Actual Implementation': r.actualImplementationDate || '—',
  };
}

/** Dual-layer .xlsx export: matrix sheet + raw recommendation sheet. */
export function exportMatrixToExcel(dataset, meta = {}) {
  const rows = buildMatrixRows(dataset);
  const wb = XLSX.utils.book_new();

  const ws = XLSX.utils.json_to_sheet(rows, { header: MATRIX_HEADERS });
  ws['!cols'] = MATRIX_HEADERS.map((h) => ({ wch: h === 'Department' ? 46 : 9 }));
  XLSX.utils.book_append_sheet(wb, ws, 'Implementation Status Matrix');

  const raw = XLSX.utils.json_to_sheet((dataset || []).map(recToRow));
  raw['!cols'] = [{ wch: 14 }, { wch: 42 }, { wch: 36 }, { wch: 60 }, { wch: 46 }, { wch: 12 }, { wch: 16 }, { wch: 20 }, { wch: 20 }, { wch: 22 }, { wch: 20 }, { wch: 14 }, { wch: 14 }];
  XLSX.utils.book_append_sheet(wb, raw, 'Recommendations');

  const filename = `RRA_ARTS_Matrix_${sanitizeFilename(meta.department || 'all')}_${meta.dateStamp || new Date().toISOString().slice(0, 10)}.xlsx`;
  XLSX.writeFile(wb, filename);
}

/** .pdf export of the matrix using jsPDF + jspdf-autotable. */
export function exportMatrixToPDF(dataset, meta = {}) {
  const rows = buildMatrixRows(dataset);
  const body = rows.map((r) => Object.keys(r).map((k) => r[k]));

  const doc = new jsPDF({ orientation: 'landscape', unit: 'pt', format: 'a4' });

  doc.setFontSize(14);
  doc.text('RRA — Implementation Status Matrix', 40, 40);
  doc.setFontSize(9);
  doc.setTextColor(100);
  doc.text(exportMeta(dataset, meta), 40, 56);
  doc.setFontSize(8);
  doc.text(`Generated: ${meta.dateStamp || new Date().toISOString().slice(0, 10)} · ARTS`, 40, 70);
  doc.setTextColor(0);

  autoTable(doc, {
    head: [MATRIX_HEADERS],
    body,
    foot: [body[body.length - 1]],
    startY: 84,
    theme: 'striped',
    headStyles: { fillColor: [37, 99, 235], textColor: 255, fontStyle: 'bold' },
    footStyles: { fillColor: [241, 245, 249], textColor: [15, 23, 42], fontStyle: 'bold' },
    columnStyles: {
      0: { fontStyle: 'bold', cellWidth: 240 },
    },
  });

  const filename = `RRA_ARTS_Matrix_${sanitizeFilename(meta.department || 'all')}_${meta.dateStamp || new Date().toISOString().slice(0, 10)}.pdf`;
  doc.save(filename);
}
