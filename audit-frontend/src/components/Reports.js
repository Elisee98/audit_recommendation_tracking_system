import React, { useState, useEffect, useRef, useMemo } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { auditRecommendationService, reportExportService, evidenceService } from '../services/api';
import NotificationBell from './NotificationBell';
import RecommendationSearch from './RecommendationSearch';
import DepartmentResponseModal from './DepartmentResponseModal';
import { isSystemAdministrator, getUserRole, getUserDepartment, canUploadRecommendations, canSubmitDepartmentEvidence, canAccessAdminFeatures, logout } from '../utils/roleUtils';
import Toast, { useToast } from './Toast';
import { statusColor } from '../styles/statusTokens';
import Navbar from './Navbar';
import './Reports.css';

/** Align with export: overdue (past due, not done) or late completion (done after due). */
function redFlagForRecommendation(rec) {
  const dueRaw = rec.deadline || rec.initialDeadline;
  if (!dueRaw) return { text: '—', danger: false };
  const due = new Date(dueRaw);
  if (Number.isNaN(due.getTime())) return { text: '—', danger: false };
  due.setHours(0, 0, 0, 0);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const act = rec.actualImplementationDate ? new Date(rec.actualImplementationDate) : null;
  if (act) {
    act.setHours(0, 0, 0, 0);
    if (act > due) {
      const days = Math.round((act - due) / (1000 * 60 * 60 * 24));
      return { text: `Late completion (${days}d)`, danger: true };
    }
    return { text: 'On time', danger: false };
  }
  if (due < today) {
    const days = Math.round((today - due) / (1000 * 60 * 60 * 24));
    return { text: `Overdue (${days}d)`, danger: true };
  }
  return { text: 'On track', danger: false };
}

// Distinct label per recommendation type — QMS is kept separate from Internal/External Audit.
function auditTypeLabel(rec) {
  switch (rec.recommendationType) {
    case 'IA': return 'Internal Audit (IA)';
    case 'EA': return 'External Audit (EA)';
    case 'QMS_IA': return 'QMS Internal';
    case 'QMS_EA': return 'QMS External';
    default: return rec.recommendationType || '—';
  }
}

function pageBtnStyle(disabled, active = false) {
  return {
    padding: '0.35rem 0.65rem', borderRadius: '6px', fontSize: '0.82rem', cursor: disabled ? 'default' : 'pointer',
    border: `1px solid ${active ? 'var(--color-primary)' : 'var(--color-border)'}`,
    background: active ? 'var(--color-primary)' : disabled ? 'var(--color-surface-alt)' : 'var(--color-surface)',
    color: active ? '#fff' : disabled ? 'var(--color-text-muted)' : 'var(--color-text)',
    fontWeight: active ? 700 : 400,
  };
}

function buildPageNumbers(current, total) {
  const pages = [];
  const start = Math.max(1, Math.min(current - 2, total - 4));
  const end   = Math.min(total, Math.max(current + 2, 5));
  if (start > 1) { pages.push(1); if (start > 2) pages.push('…'); }
  for (let i = start; i <= end; i++) pages.push(i);
  if (end < total) { if (end < total - 1) pages.push('…'); pages.push(total); }
  return pages;
}

const SORT_FIELD = {
  CREATED: 'createdAt',
  UPLOADED: 'uploadedAt',
  SUBMITTED: 'submittedAt',
};

function sortKeyMs(rec, sortKey) {
  const field = SORT_FIELD[sortKey] || 'createdAt';
  const v = rec[field];
  if (!v) return null;
  const t = new Date(v).getTime();
  return Number.isNaN(t) ? null : t;
}

/** Calendar yyyy-MM-dd in local time for the sort field (matches filter / export). */
function dateKeyForSortField(rec, sortKey) {
  const field = SORT_FIELD[sortKey] || 'createdAt';
  const v = rec[field];
  if (!v) return null;
  const d = new Date(v);
  if (Number.isNaN(d.getTime())) return null;
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function normalizeDateRange(fromStr, toStr) {
  let from = fromStr && String(fromStr).trim() ? fromStr : null;
  let to = toStr && String(toStr).trim() ? toStr : null;
  if (from && to && from > to) {
    const tmp = from;
    from = to;
    to = tmp;
  }
  return { from, to };
}

function passesListDateFilter(rec, sortKey, fromStr, toStr) {
  const { from, to } = normalizeDateRange(fromStr, toStr);
  if (!from && !to) return true;
  const key = dateKeyForSortField(rec, sortKey);
  if (!key) return false;
  if (from && key < from) return false;
  if (to && key > to) return false;
  return true;
}

const Reports = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedDepartment, setSelectedDepartment] = useState('');
  const [userEmail, setUserEmail] = useState('');
  const [userRole, setUserRole] = useState(null);
  const [userDepartment, setUserDepartment] = useState('');
  const [allRecommendations, setAllRecommendations] = useState([]);
  const [filteredRecommendations, setFilteredRecommendations] = useState([]);
  /** ALL | IA | EA | QMS_IA | QMS_EA — exact recommendation type (QMS kept separate) */
  const [listAuditScope, setListAuditScope] = useState('ALL');
  /** CREATED | UPLOADED | SUBMITTED */
  const [listSortBy, setListSortBy] = useState('CREATED');
  /** ASC | DESC */
  const [listSortDir, setListSortDir] = useState('DESC');
  /** Inclusive period filter on the same calendar date as "Sort by" (yyyy-MM-dd from inputs) */
  const [listDateFrom, setListDateFrom] = useState('');
  const [listDateTo, setListDateTo] = useState('');
  /** Today's date in yyyy-MM-dd — used as the max value for date filter inputs */
  const todayStr = new Date().toISOString().split('T')[0];
  const [showRecommendationsList, setShowRecommendationsList] = useState(true);
  const [sidebarHidden, setSidebarHidden] = useState(true);
  const [highlightedId, setHighlightedId] = useState(null);
  const highlightedRowRef = useRef(null);
  const [responseRecId, setResponseRecId] = useState(null); // ID for the response modal
  const [standaloneInbox, setStandaloneInbox] = useState([]);
  const [loadingStandaloneInbox, setLoadingStandaloneInbox] = useState(false);
  const [exporting, setExporting] = useState(null);
  const { toasts, showToast, removeToast } = useToast();
  const [listPage, setListPage] = useState(1);
  const PAGE_SIZE = 10;

  useEffect(() => {
    // Get user email, role, and department from localStorage
    const email = localStorage.getItem('userEmail');
    const role = getUserRole();
    const department = getUserDepartment();
    setUserEmail(email || '');
    setUserRole(role);
    setUserDepartment(department || '');
    
    // Departmental staff are locked to their own department
    if (canSubmitDepartmentEvidence(role) && department) {
      setSelectedDepartment(department);
    }
  }, []);
  const [stats, setStats] = useState({
    departmentStats: {},
    overallStats: {
      total: 0,
      fullyImplemented: 0,
      partiallyImplemented: 0,
      notImplemented: 0,
      beyondControl: 0,
      notApplicable: 0,
    },
  });

  const departments = [
    '',
    'Commissioner General Office (CG Office)',
    'Domestic Taxes Department (DTD)',
    'Customs Services Department (CSD)',
    'Finance Department (FIND)',
    'Information Technology & Digital Transformation Department (ITDTD)',
    'Legal Services and Board Affairs Department (LSBAD)',
    'Strategy and Risk Analysis Department (SRAD)',
    'Internal audit and Integrity Department (IAID)',
    'Administration and Logistics Division (ALD)',
    'Human Resource (HR)',
    'Strategic Intelligence and Investigation Division (SIID)',
    'Taxpayer Service and Communication Division (TPS)',
    'Taxpayer Audit Division (TAD)',
    'Provincial and Decentralized Revenue Division (PDRD)',
    'Debt Management Division (DMD)',
    'Registration, filing and Payment Division (RFPD)',
    'Tax Control and Operational Support Division (TCOSD)',
    'Customs Operations Divisions (COD)',
    'Customs Operations Support Division (COSD)',
    'Single Project Implementation Unit (SPIU)',
    'Compliance Risk Analysis and Data Analytics Division (CRADAD)',
    'Planning, Research and Statistics Division (PRSD)',
    'Revenue Accounting Division (RAD)',
  ];

  const listForTable = useMemo(() => {
    let list = [...filteredRecommendations];
    if (listAuditScope !== 'ALL') {
      // Exact recommendation-type match (IA / EA / QMS_IA / QMS_EA) — QMS kept separate.
      list = list.filter((rec) => rec.recommendationType === listAuditScope);
    }
    list = list.filter((rec) => passesListDateFilter(rec, listSortBy, listDateFrom, listDateTo));
    const asc = listSortDir === 'ASC';
    list.sort((a, b) => {
      const ka = sortKeyMs(a, listSortBy);
      const kb = sortKeyMs(b, listSortBy);
      if (ka == null && kb == null) return (a.id || 0) - (b.id || 0);
      if (ka == null) return 1;
      if (kb == null) return -1;
      const cmp = ka - kb;
      return asc ? cmp : -cmp;
    });
    return list;
  }, [filteredRecommendations, listAuditScope, listSortBy, listSortDir, listDateFrom, listDateTo]);

  // Reset to page 1 whenever the filtered/sorted list changes
  useEffect(() => { setListPage(1); }, [listForTable]);

  const totalPages = Math.max(1, Math.ceil(listForTable.length / PAGE_SIZE));
  const pagedList  = listForTable.slice((listPage - 1) * PAGE_SIZE, listPage * PAGE_SIZE);

  const exportOpts = useMemo(() => {
    const { from, to } = normalizeDateRange(listDateFrom, listDateTo);
    return {
      auditScope: listAuditScope,
      sortBy: listSortBy,
      sortDir: listSortDir,
      ...(from ? { dateFrom: from } : {}),
      ...(to ? { dateTo: to } : {}),
    };
  }, [listAuditScope, listSortBy, listSortDir, listDateFrom, listDateTo]);

  const handleExportExcel = async () => {
    setExporting('excel');
    try {
      await reportExportService.exportToExcel(selectedDepartment || null, exportOpts);
      showToast({ type: 'success', message: 'Excel report downloaded successfully' });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to export to Excel' });
    } finally {
      setExporting(null);
    }
  };

  const handleExportPDF = async () => {
    setExporting('pdf');
    try {
      await reportExportService.exportToPDF(selectedDepartment || null, exportOpts);
      showToast({ type: 'success', message: 'PDF report downloaded successfully' });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to export to PDF' });
    } finally {
      setExporting(null);
    }
  };

  useEffect(() => {
    // Departmental staff are always locked to their own department
    if (canSubmitDepartmentEvidence(userRole) && userDepartment && selectedDepartment !== userDepartment) {
      setSelectedDepartment(userDepartment);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedDepartment, userRole, userDepartment]);

  useEffect(() => {
    fetchRecommendations();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedDepartment]);

  // Read ?highlight=<id> from URL and scroll/highlight that row after data loads
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const hid = params.get('highlight');
    if (hid) {
      setHighlightedId(Number(hid));
      setShowRecommendationsList(true);
    }
  }, [location.search]);

  useEffect(() => {
    if (highlightedId && !loading && highlightedRowRef.current) {
      highlightedRowRef.current.scrollIntoView({ behavior: 'smooth', block: 'center' });
      // Clear highlight after 4 seconds
      const timer = setTimeout(() => setHighlightedId(null), 4000);
      return () => clearTimeout(timer);
    }
  }, [highlightedId, loading, listForTable]);

  useEffect(() => {
    if (!userRole || !canUploadRecommendations(userRole) || canSubmitDepartmentEvidence(userRole)) {
      setStandaloneInbox([]);
      return undefined;
    }
    let cancelled = false;
    (async () => {
      setLoadingStandaloneInbox(true);
      try {
        const list = await evidenceService.getPendingStandaloneEvidence(null);
        if (!cancelled) setStandaloneInbox(Array.isArray(list) ? list : []);
      } catch {
        if (!cancelled) setStandaloneInbox([]);
      } finally {
        if (!cancelled) setLoadingStandaloneInbox(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [userRole]);

  const fetchRecommendations = async () => {
    try {
      setLoading(true);
      setError('');
      const data = await auditRecommendationService.getAllRecommendations();
      
      // Departmental staff see only their own department's recommendations.
      // Auditors and directors see everything — the backend already scopes by track.
      let filteredData = data;
      if (canSubmitDepartmentEvidence(userRole) && userDepartment) {
        filteredData = data.filter(rec => rec.responsibleDepartment === userDepartment);
      }
      
      setAllRecommendations(filteredData);
      setFilteredRecommendations(filteredData);
      calculateStats(filteredData);
    } catch (err) {
      setError(err.message || 'Failed to load recommendations');
      console.error('Error fetching recommendations:', err);
    } finally {
      setLoading(false);
    }
  };

  const handleFilteredResults = (filtered) => {
    setFilteredRecommendations(filtered);
    calculateStats(filtered);
  };

  const calculateStats = (recs) => {
    // Filter by selected department if one is selected
    const filteredRecs = selectedDepartment 
      ? recs.filter((rec) => rec.responsibleDepartment === selectedDepartment)
      : recs;

    const departmentStats = {};
    const overallStats = {
      total: filteredRecs.length,
      fullyImplemented: 0,
      partiallyImplemented: 0,
      notImplemented: 0,
      beyondControl: 0,
      notApplicable: 0,
    };

    filteredRecs.forEach((rec) => {
      const status = rec.implementationStatus || 'PENDING';
      const validationStatus = rec.validationStatus || status;

      // Count overall stats
      if (validationStatus === 'FULLY_IMPLEMENTED') {
        overallStats.fullyImplemented++;
      } else if (validationStatus === 'PARTIALLY_IMPLEMENTED') {
        overallStats.partiallyImplemented++;
      } else if (validationStatus === 'BEYOND_RRA_MANAGEMENT_CONTROL') {
        overallStats.beyondControl++;
      } else if (validationStatus === 'NOT_APPLICABLE') {
        overallStats.notApplicable++;
      } else {
        overallStats.notImplemented++;
      }

      // Department stats
      const dept = rec.responsibleDepartment || 'Unassigned';
      if (!departmentStats[dept]) {
        departmentStats[dept] = {
          total: 0,
          fullyImplemented: 0,
          partiallyImplemented: 0,
          notImplemented: 0,
          beyondControl: 0,
          notApplicable: 0,
        };
      }
      departmentStats[dept].total++;
      if (validationStatus === 'FULLY_IMPLEMENTED') {
        departmentStats[dept].fullyImplemented++;
      } else if (validationStatus === 'PARTIALLY_IMPLEMENTED') {
        departmentStats[dept].partiallyImplemented++;
      } else if (validationStatus === 'BEYOND_RRA_MANAGEMENT_CONTROL') {
        departmentStats[dept].beyondControl++;
      } else if (validationStatus === 'NOT_APPLICABLE') {
        departmentStats[dept].notApplicable++;
      } else {
        departmentStats[dept].notImplemented++;
      }
    });

    setStats({
      departmentStats,
      overallStats,
    });
  };

  const calculatePercentage = (count, total) => {
    if (total === 0) return 0;
    return Math.round((count / total) * 100);
  };

  const sortedStats = Object.entries(stats.departmentStats).sort((a, b) => b[1].total - a[1].total);

  const handleLogout = () => {
    logout(navigate);
  };

  return (
    <Navbar activePage="reports">
        {/* Header */}
        <header className="reports-header-compact">
          <div className="header-content-compact">
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
              <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
              <div className="header-title-compact">
                <h1>{userRole && canAccessAdminFeatures(userRole) ? 'Dashboard & Reports' : 'Department Reports'}</h1>
                <p>{userRole && canAccessAdminFeatures(userRole) ? 'Implementation Statistics & Analytics' : `Implementation status for ${userDepartment || 'your department'}`}</p>
              </div>
            </div>
            <div className="header-actions-compact">
              <NotificationBell userEmail={userEmail} />
              <div className="export-buttons">
                <button 
                  className="btn-export btn-excel" 
                  onClick={handleExportExcel}
                  disabled={!!exporting}
                  title="Export to Excel using the list sort and Audit type filter below"
                >
                  {exporting === 'excel' ? 'Exporting…' : 'Export Excel'}
                </button>
                <button 
                  className="btn-export btn-pdf" 
                  onClick={handleExportPDF}
                  disabled={!!exporting}
                  title="Export to PDF using the list sort and Audit type filter below"
                >
                  {exporting === 'pdf' ? 'Exporting…' : 'Export PDF'}
                </button>
              </div>
              <button className="btn-secondary" onClick={() => navigate('/home')}>
                Back to Home
              </button>
            </div>
          </div>
        </header>

        <main className="reports-main-with-sidebar">
        {error && (
          <div className="error-message">
            {error}
            <button onClick={fetchRecommendations} className="retry-btn">Retry</button>
          </div>
        )}

        {loading ? (
          <div className="loading-message">Loading reports...</div>
        ) : (
          <>
            {userRole && canUploadRecommendations(userRole) && !canSubmitDepartmentEvidence(userRole) && (
              <section className="reports-standalone-inbox-section">
                <h2 className="section-title">Department evidence (awaiting recommendation)</h2>
                <p className="reports-inbox-hint">
                  Evidence submitted by departments before a formal recommendation exists. Use <strong>Create recommendation</strong>{' '}
                  to open Audit Entry with this evidence linked, or open the same flow from your notification bell.
                </p>
                {loadingStandaloneInbox && <p className="reports-inbox-hint">Loading…</p>}
                {!loadingStandaloneInbox && standaloneInbox.length === 0 && (
                  <p className="reports-inbox-hint">No pending department evidence.</p>
                )}
                {!loadingStandaloneInbox && standaloneInbox.length > 0 && (
                  <div className="reports-inbox-table-wrap">
                    <table className="reports-inbox-table">
                      <thead>
                        <tr>
                          <th>Department</th>
                          <th>File / summary</th>
                          <th>Submitted</th>
                          <th>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {standaloneInbox.map((ev) => (
                          <tr key={ev.id}>
                            <td>{ev.submitterDepartment || '—'}</td>
                            <td>
                              <div>{ev.fileName || 'Text only'}</div>
                              {ev.implementationActivities && (
                                <div className="reports-inbox-sub">
                                  {ev.implementationActivities.length > 120
                                    ? `${ev.implementationActivities.slice(0, 120)}…`
                                    : ev.implementationActivities}
                                </div>
                              )}
                            </td>
                            <td>{ev.uploadedAt ? new Date(ev.uploadedAt).toLocaleString() : '—'}</td>
                            <td>
                              <button
                                type="button"
                                className="btn-secondary"
                                onClick={() => navigate(`/audit-entry?standaloneEvidenceId=${ev.id}`)}
                              >
                                Create recommendation
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>
            )}

            {/* Rework required — only for auditors whose recs were returned by the director */}
            {(userRole === 'INTERNAL_AUDITOR' || userRole === 'QMS_AUDITOR') && (() => {
              const returnedRecs = allRecommendations.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR');
              if (returnedRecs.length === 0) return null;
              return (
                <section className="reports-standalone-inbox-section" style={{ borderLeft: '4px solid var(--warning)', background: 'var(--warning-bg)' }}>
                  <h2 className="section-title" style={{ color: 'var(--warning-ink)' }}>
                    Rework required ({returnedRecs.length})
                  </h2>
                  <p className="reports-inbox-hint">
                    The director returned the following recommendation{returnedRecs.length !== 1 ? 's' : ''} to you for rework.
                    Open each one, revise as needed, and resubmit for validation.
                  </p>
                  <div className="reports-inbox-table-wrap">
                    <table className="reports-inbox-table">
                      <thead>
                        <tr>
                          <th>Finding ID</th>
                          <th>Finding title</th>
                          <th>Department</th>
                          <th>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {returnedRecs.map((rec) => (
                          <tr key={rec.id}>
                            <td>{rec.recommendationNumber || '—'}</td>
                            <td>{rec.findingTitle || '—'}</td>
                            <td>{rec.responsibleDepartment || '—'}</td>
                            <td>
                              <button
                                type="button"
                                className="btn-secondary"
                                onClick={() => navigate(`/audit-entry/${rec.id}`)}
                              >
                                Edit &amp; resubmit
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </section>
              );
            })()}

            {/* Search and Filter Section */}
            <section className="reports-search-section">
              <div className="section-header-with-toggle">
                <h2 className="section-title">Search Recommendations</h2>
                <button 
                  className="btn-secondary"
                  onClick={() => setShowRecommendationsList(!showRecommendationsList)}
                >
                  {showRecommendationsList ? 'Hide List' : 'Show List'}
                </button>
              </div>
              <RecommendationSearch 
                recommendations={allRecommendations}
                onFilteredResults={handleFilteredResults}
              />
              <div className="reports-list-controls">
                <div className="reports-list-control">
                  <label htmlFor="reports-audit-scope">Audit type</label>
                  <select
                    id="reports-audit-scope"
                    className="filter-select"
                    value={listAuditScope}
                    onChange={(e) => setListAuditScope(e.target.value)}
                  >
                    <option value="ALL">All types</option>
                    <option value="IA">Internal Audit (IA)</option>
                    <option value="EA">External Audit (EA)</option>
                    <option value="QMS_IA">QMS Internal</option>
                    <option value="QMS_EA">QMS External</option>
                  </select>
                </div>
                <div className="reports-list-control">
                  <label htmlFor="reports-sort-by">Sort by date</label>
                  <select
                    id="reports-sort-by"
                    className="filter-select"
                    value={listSortBy}
                    onChange={(e) => setListSortBy(e.target.value)}
                  >
                    <option value="CREATED">Created</option>
                    <option value="UPLOADED">Uploaded</option>
                    <option value="SUBMITTED">Submitted to focal</option>
                  </select>
                </div>
                <div className="reports-list-control">
                  <label htmlFor="reports-sort-dir">Order</label>
                  <select
                    id="reports-sort-dir"
                    className="filter-select"
                    value={listSortDir}
                    onChange={(e) => setListSortDir(e.target.value)}
                  >
                    <option value="DESC">Newest first</option>
                    <option value="ASC">Oldest first</option>
                  </select>
                </div>
                <div className="reports-list-control reports-list-control--dates">
                  <span className="reports-date-period-label">Date period</span>
                  <div className="reports-date-inputs">
                    <label htmlFor="reports-date-from" className="reports-date-sublabel">
                      From
                    </label>
                    <input
                      id="reports-date-from"
                      type="date"
                      className="filter-select reports-date-input"
                      value={listDateFrom}
                      max={todayStr}
                      onChange={(e) => {
                        const v = e.target.value;
                        setListDateFrom(v && v > todayStr ? todayStr : v);
                      }}
                    />
                    <label htmlFor="reports-date-to" className="reports-date-sublabel">
                      To
                    </label>
                    <input
                      id="reports-date-to"
                      type="date"
                      className="filter-select reports-date-input"
                      value={listDateTo}
                      max={todayStr}
                      onChange={(e) => {
                        const v = e.target.value;
                        setListDateTo(v && v > todayStr ? todayStr : v);
                      }}
                    />
                  </div>
                  <p className="reports-date-hint">
                    Filters by calendar day on the same field as &quot;Sort by date&quot; (e.g. 1 Mar–30 Mar for
                    created/uploaded/submitted). Leave blank for all dates. Excel/PDF export uses this period too.
                  </p>
                </div>
              </div>
              {showRecommendationsList && listForTable.length > 0 && (
                <div className="recommendations-list-table">
                  <table className="recommendations-table">
                    <thead>
                      <tr>
                        <th>Finding ID</th>
                        <th>Audit engagement title</th>
                        <th>Audit finding</th>
                        <th>Recommendation (summary)</th>
                        <th>Department</th>
                        <th>Audit Type</th>
                        <th>Director status</th>
                        <th>Dispatched to dept.</th>
                        <th>Initial impl. deadline</th>
                        <th>Actual implementation</th>
                        <th>Red flag</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pagedList.map((rec) => {
                        const isHighlighted = rec.id === highlightedId;
                        const rf = redFlagForRecommendation(rec);
                        const rowBg = rf.danger ? 'var(--danger-bg)' : undefined;
                        const recShort = rec.recommendation
                          ? rec.recommendation.length > 120
                            ? `${rec.recommendation.slice(0, 120)}…`
                            : rec.recommendation
                          : 'N/A';
                        return (
                          <tr
                            key={rec.id}
                            ref={isHighlighted ? highlightedRowRef : null}
                            className={isHighlighted ? 'row-highlighted' : ''}
                            style={rowBg ? { backgroundColor: rowBg } : {}}
                          >
                            <td className="finding-id">{rec.recommendationNumber || 'N/A'}</td>
                            <td>{rec.auditEngagementTitle || 'N/A'}</td>
                            <td className="finding-title">{rec.findingTitle || 'N/A'}</td>
                            <td className="finding-title" title={rec.recommendation || ''}>{recShort}</td>
                            <td>{rec.responsibleDepartment || 'N/A'}</td>
                            <td>{auditTypeLabel(rec)}</td>
                            <td>
                              {rec.workflowStatus === 'RETURNED_TO_AUDITOR' && (
                                <span style={{ display: 'inline-block', marginBottom: '0.25rem', padding: '0.2rem 0.5rem', borderRadius: '4px', fontSize: '0.78rem', fontWeight: 700, background: 'var(--warning-bg)', color: 'var(--warning-ink)', border: '1px solid var(--warning-border)' }}>
                                  Rework required
                                </span>
                              )}
                              {rec.validationStatus ? (
                                <span className={`status-badge status-${rec.validationStatus?.toLowerCase().replace('_', '-')}`}>
                                  {rec.validationStatus?.replace(/_/g, ' ')}
                                </span>
                              ) : (
                                <span style={{color: 'var(--color-text-muted)', fontStyle: 'italic'}}>Pending Review</span>
                              )}
                            </td>
                            <td>{rec.dispatchedAt ? new Date(rec.dispatchedAt).toLocaleDateString() : 'N/A'}</td>
                            <td>{rec.initialDeadline ? new Date(rec.initialDeadline).toLocaleDateString() : 'N/A'}</td>
                            <td>{rec.actualImplementationDate ? new Date(rec.actualImplementationDate).toLocaleDateString() : 'N/A'}</td>
                            <td style={rf.danger ? { color: 'var(--danger)', fontWeight: 600 } : {}}>{rf.text}</td>
                            <td className="rec-actions-cell">
                              {/* View details — all users (opens a full page for a clear, reliable view) */}
                              <button
                                className="btn-view-rec"
                                onClick={() => navigate(`/recommendations/${rec.id}`)}
                                title="View full recommendation details"
                              >
                                View
                              </button>
                              {/* Submit evidence — dept staff only, when rec is dispatched */}
                              {canSubmitDepartmentEvidence(userRole) && (
                                <button
                                  type="button"
                                  className="btn-submit-evidence"
                                  onClick={() => setResponseRecId(rec.id)}
                                  title="Submit evidence for this recommendation"
                                >
                                  Submit evidence
                                </button>
                              )}
                              {/* Edit — only for auditors (both tracks) */}
                              {(userRole === 'INTERNAL_AUDITOR' || userRole === 'QMS_AUDITOR') && (
                                <button
                                  className="btn-edit-rec"
                                  onClick={() => navigate(`/audit-entry/${rec.id}`)}
                                  title="Edit this recommendation"
                                >
                                  Edit
                                </button>
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
              {showRecommendationsList && listForTable.length > 0 && (
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem', padding: '0.75rem 0.5rem', borderTop: '1px solid var(--color-border)', flexWrap: 'wrap' }}>
                  {totalPages > 1 && (
                    <>
                      <button onClick={() => setListPage(1)} disabled={listPage === 1} style={pageBtnStyle(listPage === 1)}>«</button>
                      <button onClick={() => setListPage(p => p - 1)} disabled={listPage === 1} style={pageBtnStyle(listPage === 1)}>‹ Prev</button>
                      {buildPageNumbers(listPage, totalPages).map((p, i) =>
                        p === '…'
                          ? <span key={`e${i}`} style={{ padding: '0 0.25rem', color: 'var(--color-text-muted)' }}>…</span>
                          : <button key={p} onClick={() => setListPage(p)} style={pageBtnStyle(false, p === listPage)}>{p}</button>
                      )}
                      <button onClick={() => setListPage(p => p + 1)} disabled={listPage === totalPages} style={pageBtnStyle(listPage === totalPages)}>Next ›</button>
                      <button onClick={() => setListPage(totalPages)} disabled={listPage === totalPages} style={pageBtnStyle(listPage === totalPages)}>»</button>
                    </>
                  )}
                  <span style={{ marginLeft: totalPages > 1 ? '0.5rem' : 0, fontSize: '0.82rem', color: 'var(--color-text-muted)' }}>
                    {listForTable.length} item{listForTable.length !== 1 ? 's' : ''}{totalPages > 1 ? ` · page ${listPage}/${totalPages}` : ''}
                  </span>
                </div>
              )}
              {showRecommendationsList && listForTable.length === 0 && (
                <div className="no-results">No recommendations found matching your search criteria.</div>
              )}
            </section>

          </>
        )}
        </main>

        <footer className="reports-footer-compact">
          <p>&copy; 2026 Rwanda Revenue Authority - Internal Audit and Integrity Department</p>
        </footer>

        {/* Department Response Modal */}
        {responseRecId && (
          <DepartmentResponseModal
            recommendationId={responseRecId}
            onClose={() => setResponseRecId(null)}
            onSuccess={() => {
              fetchRecommendations();
              setResponseRecId(null);
            }}
            showToast={showToast}
          />
        )}
        <Toast toasts={toasts} remove={removeToast} />
    </Navbar>
  );
};

export default Reports;

