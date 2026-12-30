import React, { useState, useEffect, useRef, useMemo } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { auditRecommendationService, reportExportService } from '../services/api';
import NotificationBell from './NotificationBell';
import RecommendationSearch from './RecommendationSearch';
import DateRangePicker from './DateRangePicker';
import DepartmentResponseModal from './DepartmentResponseModal';
import ReassignModal from './ReassignModal';
import {
  getUserRole,
  getUserDepartment,
  canUploadRecommendations,
  canSubmitDepartmentEvidence,
  isCommissionerGeneral,
  trackForRole,
  logout,
  isRecommendationDispatched,
  isAuditor,
  isManagementRole
} from '../utils/roleUtils';

import { canDepartmentSubmitEvidence } from '../utils/recommendationWorkflow';
import useDepartmentContext from '../utils/departmentContext';
import { ALL_DEPARTMENTS } from '../utils/departments';
import { collectPeople, filterMatrixDataset, exportMatrixToExcel, exportMatrixToPDF } from '../utils/matrixExport';
import Toast, { useToast } from './Toast';
import { statusColor, statusBadgeMeta } from '../styles/statusTokens';
import Navbar from './Navbar';
import ActionMenu from './ActionMenu';
import { actionIcons } from './actionIcons';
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
function recommendationTypeLabel(rec) {
  switch (rec.recommendationType) {
    case 'IA': return 'Internal Audit (IA)';
    case 'EA': return 'External Audit (EA)';
    case 'OAG': return 'OAG (Office of the Auditor General)';
    case 'QMS_IA': return 'QMS Internal';
    case 'QMS_EA': return 'QMS External';
    default: return rec.recommendationType || '—';
  }
}

function buildPageNumbers(current, total) {
  const pages = [];
  if (total <= 7) {
    for (let i = 1; i <= total; i++) pages.push(i);
  } else if (current <= 4) {
    pages.push(1, 2, 3, 4, 5, '…', total);
  } else if (current >= total - 3) {
    pages.push(1, '…', total - 4, total - 3, total - 2, total - 1, total);
  } else {
    pages.push(1, '…', current - 1, current, current + 1, '…', total);
  }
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
  /** ALL | OPEN | CLOSED — Open = not yet fully implemented; Closed = fully implemented */
  const [listImplementation, setListImplementation] = useState('ALL');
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
  const [reassignRec, setReassignRec] = useState(null); // recommendation for the reassign modal
  const [exporting, setExporting] = useState(null);
  const [matrixExporting, setMatrixExporting] = useState(null);
  const [peopleMode, setPeopleMode] = useState('ALL');
  const [selectedPeople, setSelectedPeople] = useState([]);
  const [contextDept] = useDepartmentContext();
  const { toasts, showToast, removeToast } = useToast();
  const [listPage, setListPage] = useState(1);
  const PAGE_SIZE = 10;
  const listWrapperRef = useRef(null);        // scroll container → drives header + edge shadows
  const [listHeaderShadowed, setListHeaderShadowed] = useState(false);
  const [listScrollable, setListScrollable] = useState(false);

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

  const departments = ['', ...ALL_DEPARTMENTS];

  const listForTable = useMemo(() => {
    let list = [...filteredRecommendations];
    if (selectedDepartment) {
      list = list.filter((rec) => (rec.responsibleDepartment || 'Unknown') === selectedDepartment);
    }
    if (listAuditScope !== 'ALL') {
      // Exact recommendation-type match (IA / EA / QMS_IA / QMS_EA) — QMS kept separate.
      list = list.filter((rec) => rec.recommendationType === listAuditScope);
    }
    if (listImplementation === 'OPEN') {
      list = list.filter((rec) => (rec.implementationStatus || 'PENDING') !== 'FULLY_IMPLEMENTED');
    } else if (listImplementation === 'CLOSED') {
      list = list.filter((rec) => (rec.implementationStatus || 'PENDING') === 'FULLY_IMPLEMENTED');
    } else if (listImplementation !== 'ALL') {
      // Specific implementation status (FULLY_IMPLEMENTED, PARTIALLY_IMPLEMENTED, …)
      list = list.filter((rec) => (rec.implementationStatus || 'PENDING') === listImplementation);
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
  }, [filteredRecommendations, selectedDepartment, listAuditScope, listImplementation, listSortBy, listSortDir, listDateFrom, listDateTo]);

  // Reset to page 1 whenever the filtered/sorted list changes
  useEffect(() => { setListPage(1); }, [listForTable]);

  // Measure horizontal overflow once the page data changes (edge scroll shadow).
  useEffect(() => {
    const el = listWrapperRef.current;
    if (!el) return;
    const update = () =>
      setListScrollable(el.scrollLeft + el.clientWidth < el.scrollWidth - 1);
    update();
    el.addEventListener('scroll', update);
    const ro = new ResizeObserver(update);
    ro.observe(el);
    return () => {
      el.removeEventListener('scroll', update);
      ro.disconnect();
    };
  }, [listForTable]);

  const totalPages = Math.max(1, Math.ceil(listForTable.length / PAGE_SIZE));
  const pagedList  = listForTable.slice((listPage - 1) * PAGE_SIZE, listPage * PAGE_SIZE);
  const pageStart  = listForTable.length === 0 ? 0 : (listPage - 1) * PAGE_SIZE + 1;
  const pageEnd    = Math.min(listPage * PAGE_SIZE, listForTable.length);

  const handleListScroll = (e) => {
    const el = e.currentTarget;
    setListHeaderShadowed(el.scrollTop > 0);
    setListScrollable(el.scrollLeft + el.clientWidth < el.scrollWidth - 1);
  };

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

  // ── Client-side matrix dataset: ACTIVE department context + checked personnel ──
  const matrixDept = contextDept || selectedDepartment || null;
  const matrixScopeRecs = useMemo(
    () => (matrixDept ? allRecommendations.filter((r) => (r.responsibleDepartment || 'Unknown') === matrixDept) : allRecommendations),
    [allRecommendations, matrixDept],
  );
  const peopleList = useMemo(() => collectPeople(matrixScopeRecs), [matrixScopeRecs]);
  const matrixDataset = useMemo(
    () => filterMatrixDataset(allRecommendations, { department: matrixDept, people: selectedPeople }),
    [allRecommendations, matrixDept, selectedPeople],
  );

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

  // ── Dual export matrix engine (client-side xlsx / jspdf) ──
  const matrixExportMeta = () => ({
    department: matrixDept,
    people: peopleMode === 'ALL' ? [] : selectedPeople,
    dateStamp: new Date().toISOString().slice(0, 10),
  });

  const handleMatrixExportExcel = async () => {
    setMatrixExporting('excel');
    try {
      exportMatrixToExcel(matrixDataset, matrixExportMeta());
      showToast({ type: 'success', message: `Matrix Excel downloaded (${matrixDataset.length} recommendation${matrixDataset.length === 1 ? '' : 's'})` });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to export matrix to Excel' });
    } finally {
      setMatrixExporting(null);
    }
  };

  const handleMatrixExportPDF = async () => {
    setMatrixExporting('pdf');
    try {
      exportMatrixToPDF(matrixDataset, matrixExportMeta());
      showToast({ type: 'success', message: `Matrix PDF downloaded (${matrixDataset.length} recommendation${matrixDataset.length === 1 ? '' : 's'})` });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to export matrix to PDF' });
    } finally {
      setMatrixExporting(null);
    }
  };

  const handlePeopleModeChange = (mode) => {
    setPeopleMode(mode);
    if (mode === 'ALL') {
      setSelectedPeople([]);
    } else if (mode === 'SINGLE') {
      setSelectedPeople(selectedPeople.slice(0, 1));
    }
  };

  const togglePerson = (person) => {
    if (peopleMode === 'SINGLE') {
      setSelectedPeople(selectedPeople.includes(person) ? [] : [person]);
    } else {
      setSelectedPeople(
        selectedPeople.includes(person)
          ? selectedPeople.filter((p) => p !== person)
          : [...selectedPeople, person],
      );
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

  // Read ?status=<ALL|OPEN|CLOSED|FULLY_IMPLEMENTED|…> from URL (set via the sidebar dropdown)
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const st = params.get('status');
    if (st) {
      setListImplementation(st);
    }
  }, [location.search]);

  // Read ?department=<name> from URL (set via the Action page matrix) and show that department's recommendations
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const dept = params.get('department');
    if (dept) {
      setSelectedDepartment(dept);
    }
  }, [location.search]);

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


  const fetchRecommendations = async () => {
    try {
      setLoading(true);
      setError('');
      const data = await auditRecommendationService.getAllRecommendations();
      
      // Departmental staff (auditees): only dispatched recommendations for their own department.
      // Undispatched items (DRAFT, PENDING_DISPATCH) are invisible to them.
      let filteredData = data;
      if (canSubmitDepartmentEvidence(userRole) && userDepartment) {
        filteredData = data.filter((rec) =>
          rec.responsibleDepartment === userDepartment && isRecommendationDispatched(rec)
        );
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

  /* Keeps the sidebar dropdown in sync with the page-level implementation-status select. */
  const handleListImplementationChange = (v) => {
    setListImplementation(v);
    const params = new URLSearchParams(location.search);
    params.set('status', v);
    navigate(`/reports?${params.toString()}`, { replace: true });
  };

  /* Presentation helpers for the advanced-filter chips (labels only — no logic change). */
  const advancedChips = [];
  if (listAuditScope !== 'ALL') {
    const scopeLabel = {
      IA: 'Internal Audit (IA)',
      EA: 'External Audit (EA)',
      OAG: 'OAG (Office of the Auditor General)',
      QMS_IA: 'QMS Internal',
      QMS_EA: 'QMS External',
    }[listAuditScope] || listAuditScope;
    advancedChips.push({
      key: 'audit-scope', name: 'Audit type', value: scopeLabel,
      onClear: () => setListAuditScope('ALL'),
    });
  }
  if (listImplementation !== 'ALL') {
    const implLabel = {
      OPEN: 'Open (not fully implemented)',
      CLOSED: 'Closed (fully implemented)',
    }[listImplementation] || listImplementation.replace(/_/g, ' ');
    advancedChips.push({
      key: 'impl-status', name: 'Status', value: implLabel,
      onClear: () => handleListImplementationChange('ALL'),
    });
  }
  if (listSortBy !== 'CREATED') {
    const sortLabel = {
      CREATED: 'Created',
      UPLOADED: 'Uploaded',
      SUBMITTED: 'Submitted to focal',
    }[listSortBy] || listSortBy;
    advancedChips.push({
      key: 'sort-by', name: 'Sort by date', value: sortLabel,
      onClear: () => setListSortBy('CREATED'),
    });
  }
  if (listSortDir !== 'DESC') {
    advancedChips.push({
      key: 'sort-dir', name: 'Order', value: listSortDir === 'ASC' ? 'Oldest first' : 'Newest first',
      onClear: () => setListSortDir('DESC'),
    });
  }
  if (listDateFrom || listDateTo) {
    const fmtChip = (d) => d ? new Date(`${d}T00:00:00`).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : '…';
    advancedChips.push({
      key: 'date', name: 'Date period', value: `${fmtChip(listDateFrom)} – ${fmtChip(listDateTo)}`,
      onClear: () => { setListDateFrom(''); setListDateTo(''); },
    });
  }

  /* ── Advanced-filters slide-over drawer ──
     The drawer edits an in-memory draft; "Apply Filters" commits it through the exact
     same setters/handlers the controls always used, so data filtering is untouched. */
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false);
  const [draftAdvanced, setDraftAdvanced] = useState({
    auditScope: 'ALL', impl: 'ALL', sortBy: 'CREATED', sortDir: 'DESC', dateFrom: '', dateTo: '',
  });

  useEffect(() => {
    if (!showAdvancedFilters) return undefined;
    const onKey = (ev) => {
      if (ev.key === 'Escape') {
        ev.preventDefault();
        setShowAdvancedFilters(false);
      }
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [showAdvancedFilters]);

  const openAdvancedFilters = () => {
    setDraftAdvanced({
      auditScope: listAuditScope,
      impl: listImplementation,
      sortBy: listSortBy,
      sortDir: listSortDir,
      dateFrom: listDateFrom,
      dateTo: listDateTo,
    });
    setShowAdvancedFilters(true);
  };

  const setAdvancedField = (patch) => setDraftAdvanced((prev) => ({ ...prev, ...patch }));

  const applyAdvancedFilters = () => {
    setListAuditScope(draftAdvanced.auditScope);
    handleListImplementationChange(draftAdvanced.impl);
    setListSortBy(draftAdvanced.sortBy);
    setListSortDir(draftAdvanced.sortDir);
    setListDateFrom(draftAdvanced.dateFrom);
    setListDateTo(draftAdvanced.dateTo);
    setShowAdvancedFilters(false);
  };

  const resetAdvancedDraft = () => {
    setDraftAdvanced({ auditScope: 'ALL', impl: 'ALL', sortBy: 'CREATED', sortDir: 'DESC', dateFrom: '', dateTo: '' });
  };

  // Called by the sidebar Reports dropdown BEFORE navigating. When the user re-clicks
  // the status they are already viewing, the URL does not change, so we force a fresh
  // fetch here — the list always refreshes even on a repeat click.
  const handleReportsFilterClick = (status) => {
    if (status === listImplementation) {
      fetchRecommendations();
    }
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
    <Navbar activePage="reports" onReportsFilterClick={handleReportsFilterClick}>
        {/* Header */}
        <header className="reports-header-compact">
          <div className="header-content-compact">
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
              <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
              <div className="header-title-compact">
                <h1>
                  {userRole && canUploadRecommendations(userRole)
                    ? 'Reports'
                    : userRole && isCommissionerGeneral(userRole)
                    ? 'All Recommendations'
                    : 'Department Reports'}
                </h1>
                <p>
                  {userRole && canUploadRecommendations(userRole)
                    ? 'Implementation analytics'
                    : userRole && isCommissionerGeneral(userRole)
                    ? 'Read-only overview'
                    : `${userDepartment || 'Department'} — implementation status`}
                </p>
              </div>
            </div>
            <div className="header-actions-compact">
              <NotificationBell userEmail={userEmail} />
              <div className="export-buttons">
                <button
                  className="btn-export btn-excel"
                  onClick={handleExportExcel}
                  disabled={!!exporting}
                >
                  {exporting === 'excel' ? 'Exporting…' : 'Export Excel'}
                </button>
                <button
                  className="btn-export btn-pdf"
                  onClick={handleExportPDF}
                  disabled={!!exporting}
                >
                  {exporting === 'pdf' ? 'Exporting…' : 'Export PDF'}
                </button>
              </div>
              <button className="btn-secondary btn-home-reports" onClick={() => navigate('/home')}>
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
                <span className="btn-home-text">Home</span>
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
          <div className="table-loading">Loading reports…</div>
        ) : (
          <>

            {/* Returned to dept — only for dept staff whose evidence was sent back by the auditor */}
            {canSubmitDepartmentEvidence(userRole) && (() => {
              const returnedRecs = allRecommendations.filter((r) =>
                r.workflowStatus === 'RETURNED_BY_AUDITOR' ||
                r.workflowStatus === 'RETURNED_TO_FOCAL_PERSON' ||
                r.workflowStatus === 'RETURNED_BY_DIRECTOR'
              );
              if (returnedRecs.length === 0) return null;
              return (
                <section className="reports-standalone-inbox-section" style={{ borderLeft: '4px solid var(--danger)', background: 'var(--danger-bg)' }}>
                  <h2 className="section-title" style={{ color: 'var(--danger)' }}>
                    Evidence returned — action required ({returnedRecs.length})
                  </h2>
                  <p style={{ margin: '-0.5rem 0 1rem', fontSize: '0.88rem', color: 'var(--color-text-muted)' }}>
                    The audit team has requested more implementation evidence. Read the reason below and resubmit.
                  </p>
                  <div className="reports-inbox-table-wrap table-scrollbar-safe">
                    <table className="reports-inbox-table">
                      <thead>
                        <tr>
                          <th>Finding ID</th>
                          <th>Finding title</th>
                          <th>Reason for return</th>
                          <th>Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        {returnedRecs.map((rec) => (
                          <tr key={rec.id}>
                            <td><span className="finding-id">{rec.recommendationNumber || '—'}</span></td>
                            <td title={rec.findingTitle || ''}>{rec.findingTitle || '—'}</td>
                            <td style={{ color: rec.auditorReturnComment ? 'var(--color-text)' : 'var(--color-text-muted)', fontStyle: rec.auditorReturnComment ? 'normal' : 'italic' }}>
                              {rec.auditorReturnComment || 'No reason provided'}
                            </td>
                            <td>
                              <ActionMenu actions={[{
                                key: 'review',
                                label: 'Review & resubmit',
                                icon: actionIcons.send,
                                onClick: () => setResponseRecId(rec.id),
                              }]} />
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </section>
              );
            })()}

            {/* Rework required — only for auditors whose recs were returned by the director */}
            {(userRole === 'INTERNAL_AUDITOR' || userRole === 'QMS_AUDITOR') && (() => {
              const returnedRecs = allRecommendations.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR');
              if (returnedRecs.length === 0) return null;
              return (
                <section className="reports-standalone-inbox-section" style={{ borderLeft: '4px solid var(--warning)', background: 'var(--warning-bg)' }}>
                  <h2 className="section-title" style={{ color: 'var(--warning-ink)' }}>
                    Rework required ({returnedRecs.length})
                  </h2>
                  <div className="reports-inbox-table-wrap table-scrollbar-safe">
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
                            <td><span className="finding-id">{rec.recommendationNumber || '—'}</span></td>
                            <td title={rec.findingTitle || ''}>{rec.findingTitle || '—'}</td>
                            <td>{rec.responsibleDepartment || '—'}</td>
                            <td>
                              <ActionMenu actions={[{
                                key: 'edit',
                                label: 'Edit & resubmit',
                                icon: actionIcons.edit,
                                onClick: () => navigate(`/audit-entry/${rec.id}`),
                              }]} />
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
                  className="btn-secondary reports-view-toggle"
                  onClick={() => setShowRecommendationsList(!showRecommendationsList)}
                  aria-expanded={showRecommendationsList}
                >
                  <span className="reports-view-toggle-icon">
                    {showRecommendationsList ? actionIcons.eyeOff : actionIcons.eye}
                  </span>
                  {showRecommendationsList ? 'Hide List' : 'Show List'}
                </button>
              </div>
              <RecommendationSearch
                recommendations={allRecommendations}
                onFilteredResults={handleFilteredResults}
              />

              {advancedChips.length > 0 && (
                <div className="filter-chips" role="group" aria-label="Active advanced filters">
                  {advancedChips.map((chip) => (
                    <span key={chip.key} className="filter-chip">
                      <span className="filter-chip-name">{chip.name}:</span> {chip.value}
                      <button
                        type="button"
                        className="filter-chip-remove"
                        aria-label={`Remove ${chip.name} filter`}
                        onClick={chip.onClear}
                      >
                        ✕
                      </button>
                    </span>
                  ))}
                </div>
              )}

              <div className="advanced-filters">
                <button
                  type="button"
                  className="advanced-filters-toggle"
                  onClick={openAdvancedFilters}
                  aria-haspopup="dialog"
                >
                  <span className="advanced-filters-toggle-icon">{actionIcons.sliders}</span>
                  Advanced Filters
                  {advancedChips.length > 0 && (
                    <span className="advanced-filters-badge">{advancedChips.length}</span>
                  )}
                </button>
              </div>

              {/*
                ── Personnel filter + client-side matrix export ──
                UI block intentionally removed from the render output.
                The JS logic this block used (peopleMode / peopleList /
                selectedPeople / togglePerson / handlePeopleModeChange /
                matrixExporting / matrixDataset / matrixDept /
                handleMatrixExportExcel / handleMatrixExportPDF) is preserved
                untouched elsewhere in this file so backend fetches and other
                components remain unaffected.
              <section className="reports-personnel-panel">
                <div className="section-header-with-toggle">
                  <h2 className="section-title">Matrix Export — Personnel Filter</h2>
                  <span style={{ fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                    {matrixDept ? `Context: ${matrixDept}` : 'Context: All Departments'} · {matrixDataset.length} recommendation{matrixDataset.length === 1 ? '' : 's'}
                  </span>
                </div>
                <div className="reports-personnel-controls">
                  <div className="reports-list-control">
                    <label htmlFor="reports-people-mode">Select people</label>
                    <select
                      id="reports-people-mode"
                      className="filter-select"
                      value={peopleMode}
                      onChange={(e) => handlePeopleModeChange(e.target.value)}
                    >
                      <option value="ALL">All People</option>
                      <option value="SINGLE">Single Person</option>
                      <option value="MULTI">Multiple People</option>
                    </select>
                  </div>
                  <div className="reports-matrix-export-actions">
                    <button
                      className="btn-export btn-excel"
                      onClick={handleMatrixExportExcel}
                      disabled={!!matrixExporting || matrixDataset.length === 0}
                    >
                      {matrixExporting === 'excel' ? 'Exporting…' : 'Export Matrix (Excel)'}
                    </button>
                    <button
                      className="btn-export btn-pdf"
                      onClick={handleMatrixExportPDF}
                      disabled={!!matrixExporting || matrixDataset.length === 0}
                    >
                      {matrixExporting === 'pdf' ? 'Exporting…' : 'Export Matrix (PDF)'}
                    </button>
                  </div>
                </div>
                {peopleMode !== 'ALL' && peopleList.length > 0 && (
                  <div className="reports-people-checklist">
                    {peopleList.map((person) => {
                      const checked = selectedPeople.includes(person);
                      return (
                        <label key={person} className="reports-people-check">
                          <input
                            type="checkbox"
                            checked={checked}
                            onChange={() => togglePerson(person)}
                          />
                          <span>{person}</span>
                        </label>
                      );
                    })}
                  </div>
                )}
                {peopleMode !== 'ALL' && peopleList.length === 0 && (
                  <p className="reports-date-hint" style={{ marginTop: '0.75rem' }}>
                    No assigned personnel found {matrixDept ? 'for the selected department context' : 'on the current dataset'}.
                  </p>
                )}
                <p className="reports-date-hint" style={{ marginTop: '0.5rem' }}>
                  Exports the Implementation Status Matrix filtered by the active department context AND the selected personnel (xlsx / pdf generated in your browser).
                </p>
              </section>
              */}
              {showRecommendationsList && listForTable.length > 0 && (
                <div
                  ref={listWrapperRef}
                  onScroll={handleListScroll}
                  className={`recommendations-list-table table-scrollbar-safe${listHeaderShadowed ? ' is-header-shadowed' : ''}${listScrollable ? ' is-scrollable' : ''}`}
                >
                  <table className="recommendations-table">
                    <thead>
                      <tr>
                        <th>Finding ID</th>
                        <th>Audit finding</th>
                        <th>Recommendation (summary)</th>
                        <th>Department</th>
                        <th>Audit Type</th>
                        <th>Recommendation Type</th>
                        <th>Director status</th>
                        <th>Dispatched to dept.</th>
                        <th>Initial impl. deadline</th>
                        <th>Actual implementation</th>
                        <th>Red flag</th>
                        <th className="rec-actions-head">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pagedList.map((rec) => {
                        const isHighlighted = rec.id === highlightedId;
                        const rf = redFlagForRecommendation(rec);
                        const recShort = rec.recommendation
                          ? rec.recommendation.length > 120
                            ? `${rec.recommendation.slice(0, 120)}…`
                            : rec.recommendation
                          : 'N/A';

                        /* Build the row's actions. Every action keeps its original
                           handler — only the presentation was refactored so rows
                           with 3+ actions collapse into a kebab menu. */
                        const actions = [];
                        actions.push({
                          key: 'view',
                          label: 'View details',
                          title: 'View full recommendation details',
                          icon: actionIcons.view,
                          onClick: () => navigate(`/recommendations/${rec.id}`),
                        });
                        if (canSubmitDepartmentEvidence(userRole) && canDepartmentSubmitEvidence(rec)) {
                          actions.push({
                            key: 'submit',
                            label: (rec.workflowStatus === 'RETURNED_BY_AUDITOR' ||
                                    rec.workflowStatus === 'RETURNED_TO_FOCAL_PERSON' ||
                                    rec.workflowStatus === 'RETURNED_BY_DIRECTOR')
                              ? 'Resubmit evidence'
                              : 'Submit evidence',
                            title: 'Submit evidence for this recommendation',
                            icon: actionIcons.submit,
                            onClick: () => setResponseRecId(rec.id),
                          });
                        }
                        if (isAuditor(userRole) && rec.implementationStatus !== 'FULLY_IMPLEMENTED') {
                          actions.push({
                            key: 'edit',
                            label: 'Edit',
                            title: 'Edit this recommendation',
                            icon: actionIcons.edit,
                            onClick: () => navigate(`/audit-entry/${rec.id}`),
                          });
                        }
                        if ((isAuditor(userRole) || isManagementRole(userRole)) &&
                            rec.workflowStatus === 'VALIDATED_BY_DIRECTOR' &&
                            ['FULLY_IMPLEMENTED', 'NOT_APPLICABLE'].includes(rec.validationStatus)) {
                          actions.push({
                            key: 'reassign',
                            label: 'Reassign',
                            title: 'Send a linked copy of this recommendation to another department',
                            icon: actionIcons.reassign,
                            divider: true,
                            danger: true,
                            onClick: () => setReassignRec(rec),
                          });
                        }

                        return (
                          <tr
                            key={rec.id}
                            ref={isHighlighted ? highlightedRowRef : null}
                            className={isHighlighted ? 'row-highlighted' : ''}
                          >
                            <td className="finding-id">{rec.recommendationNumber || 'N/A'}</td>
                            <td className="finding-title" title={rec.findingTitle || ''}>{rec.findingTitle || 'N/A'}</td>
                            <td className="finding-title" title={rec.recommendation || ''}>{recShort}</td>
                            <td>{rec.responsibleDepartment || 'N/A'}</td>
                            <td>{rec.auditType || 'N/A'}</td>
                            <td>{recommendationTypeLabel(rec)}</td>
                            <td>
                              {rec.workflowStatus === 'RETURNED_TO_AUDITOR' && (
                                <span style={{ display: 'inline-block', marginBottom: '0.25rem', padding: '0.2rem 0.5rem', borderRadius: '4px', fontSize: '0.78rem', fontWeight: 700, background: 'var(--warning-bg)', color: 'var(--warning-ink)', border: '1px solid var(--warning-border)' }}>
                                  Rework required
                                </span>
                              )}
                              {(rec.workflowStatus === 'RETURNED_BY_AUDITOR' || rec.workflowStatus === 'RETURNED_TO_FOCAL_PERSON') && (
                                <div style={{ marginBottom: '0.3rem' }}>
                                  <span style={{ display: 'inline-block', padding: '0.2rem 0.5rem', borderRadius: '4px', fontSize: '0.78rem', fontWeight: 700, background: 'var(--danger-bg)', color: 'var(--danger)', border: '1px solid var(--danger)' }}>
                                    Returned — revise &amp; resubmit
                                  </span>
                                  {canSubmitDepartmentEvidence(userRole) && rec.auditorReturnComment && (
                                    <div style={{ marginTop: '0.3rem', fontSize: '0.78rem', color: 'var(--danger)', fontStyle: 'italic' }}>
                                      <strong>Reason:</strong> {rec.auditorReturnComment}
                                    </div>
                                  )}
                                </div>
                              )}
                              {rec.validationStatus ? (
                                <span className={`status-badge ${statusBadgeMeta(rec.validationStatus).className}`}>
                                  {statusBadgeMeta(rec.validationStatus).label}
                                </span>
                              ) : (
                                <span style={{color: 'var(--color-text-muted)', fontStyle: 'italic'}}>Pending Review</span>
                              )}
                            </td>
                            <td>{rec.dispatchedAt ? new Date(rec.dispatchedAt).toLocaleDateString() : 'N/A'}</td>
                            <td>{rec.initialDeadline ? new Date(rec.initialDeadline).toLocaleDateString() : 'N/A'}</td>
                            <td>{rec.actualImplementationDate ? new Date(rec.actualImplementationDate).toLocaleDateString() : 'N/A'}</td>
                            <td>
                              {rf.danger ? (
                                <span className="red-flag-badge">{rf.text}</span>
                              ) : (
                                <span className="red-flag-ok">{rf.text}</span>
                              )}
                            </td>
                            <td className="rec-actions-cell">
                              <ActionMenu actions={actions} />
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
              {showRecommendationsList && listForTable.length > 0 && (
                <div className="table-footer">
                  <span className="table-footer-info">
                    Showing {pageStart}–{pageEnd} of {listForTable.length} recommendation{listForTable.length !== 1 ? 's' : ''} · page {listPage} of {totalPages}
                  </span>
                  {totalPages > 1 && (
                    <nav className="table-pagination" role="navigation" aria-label="Pagination">
                      <button
                        className="table-pag-btn"
                        aria-label="Previous page"
                        onClick={() => setListPage(p => Math.max(1, p - 1))}
                        disabled={listPage === 1}
                      >‹</button>
                      {buildPageNumbers(listPage, totalPages).map((p, i) =>
                        p === '…'
                          ? <span key={`e${i}`} className="table-pag-ellipsis">…</span>
                          : <button
                              key={p}
                              className={`table-pag-btn${p === listPage ? ' table-pag-btn--active' : ''}`}
                              aria-current={p === listPage ? 'page' : undefined}
                              onClick={() => setListPage(p)}
                            >{p}</button>
                      )}
                      <button
                        className="table-pag-btn"
                        aria-label="Next page"
                        onClick={() => setListPage(p => Math.min(totalPages, p + 1))}
                        disabled={listPage === totalPages}
                      >›</button>
                    </nav>
                  )}
                </div>
              )}
              {showRecommendationsList && listForTable.length === 0 && (
                <div className="no-results">
                  <svg className="no-results-icon" aria-hidden="true" focusable="false" width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="11" cy="11" r="8"/>
                    <path d="m21 21-4.3-4.3"/>
                  </svg>
                  <span>No recommendations found matching your search criteria.</span>
                </div>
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
        {/* Reassign Modal */}
        <ReassignModal
          rec={reassignRec}
          departments={departments}
          showToast={showToast}
          onClose={() => setReassignRec(null)}
          onReassigned={() => fetchRecommendations()}
        />
        {/* Advanced Filters slide-over drawer (matches the app's am-drawer/um-drawer pattern) */}
        {showAdvancedFilters && (
          <div className="af-drawer" onClick={() => setShowAdvancedFilters(false)} role="dialog" aria-modal="true" aria-label="Advanced filters">
            <div className="af-drawer-panel" onClick={(e) => e.stopPropagation()}>
              <div className="af-drawer-head">
                <div>
                  <h3 className="af-drawer-title">Advanced Filters</h3>
                  <p className="af-drawer-sub">
                    Narrow the list by audit type, implementation status, sort order and date period.
                  </p>
                </div>
                <button
                  type="button"
                  className="af-drawer-close"
                  onClick={() => setShowAdvancedFilters(false)}
                  aria-label="Close advanced filters"
                >
                  ×
                </button>
              </div>
              <div className="af-drawer-body">
                <div className="reports-list-controls af-drawer-controls">
                  <div className="reports-list-control reports-list-control--icon">
                    <label htmlFor="reports-audit-scope">Audit type</label>
                    <div className="filter-select-wrap">
                      <span className="filter-select-icon">{actionIcons.tag}</span>
                      <select
                        id="reports-audit-scope"
                        className="filter-select"
                        value={draftAdvanced.auditScope}
                        onChange={(e) => setAdvancedField({ auditScope: e.target.value })}
                      >
                        <option value="ALL">All types</option>
                        {trackForRole(userRole) !== 'QMS' && (
                          <>
                            <option value="IA">Internal Audit (IA)</option>
                            <option value="EA">External Audit (EA)</option>
                            <option value="OAG">OAG (Office of the Auditor General)</option>
                          </>
                        )}
                        {trackForRole(userRole) !== 'AUDIT' && (
                          <>
                            <option value="QMS_IA">QMS Internal</option>
                            <option value="QMS_EA">QMS External</option>
                          </>
                        )}
                      </select>
                    </div>
                  </div>
                  <div className="reports-list-control reports-list-control--icon">
                    <label htmlFor="reports-impl-status">Status</label>
                    <div className="filter-select-wrap">
                      <span className="filter-select-icon">{actionIcons.statusDot}</span>
                      <select
                        id="reports-impl-status"
                        className="filter-select"
                        value={draftAdvanced.impl}
                        onChange={(e) => setAdvancedField({ impl: e.target.value })}
                      >
                        <option value="ALL">All recommendations</option>
                        <option value="OPEN">Open (not fully implemented)</option>
                        <option value="CLOSED">Closed (fully implemented)</option>
                        <optgroup label="By implementation status">
                          <option value="FULLY_IMPLEMENTED">Fully implemented</option>
                          <option value="PARTIALLY_IMPLEMENTED">Partially implemented</option>
                          <option value="NOT_IMPLEMENTED">Not implemented</option>
                          <option value="BEYOND_RRA_MANAGEMENT_CONTROL">Beyond RRA management control</option>
                          <option value="NOT_APPLICABLE">Not applicable</option>
                        </optgroup>
                      </select>
                    </div>
                  </div>
                  <div className="reports-list-control reports-list-control--icon">
                    <label htmlFor="reports-sort-by">Sort by date</label>
                    <div className="filter-select-wrap">
                      <span className="filter-select-icon">{actionIcons.calendar}</span>
                      <select
                        id="reports-sort-by"
                        className="filter-select"
                        value={draftAdvanced.sortBy}
                        onChange={(e) => setAdvancedField({ sortBy: e.target.value })}
                      >
                        <option value="CREATED">Created</option>
                        <option value="UPLOADED">Uploaded</option>
                        <option value="SUBMITTED">Submitted to focal</option>
                      </select>
                    </div>
                  </div>
                  <div className="reports-list-control reports-list-control--icon">
                    <label htmlFor="reports-sort-dir">Order</label>
                    <div className="filter-select-wrap">
                      <span className="filter-select-icon">{actionIcons.sortOrder}</span>
                      <select
                        id="reports-sort-dir"
                        className="filter-select"
                        value={draftAdvanced.sortDir}
                        onChange={(e) => setAdvancedField({ sortDir: e.target.value })}
                      >
                        <option value="DESC">Newest first</option>
                        <option value="ASC">Oldest first</option>
                      </select>
                    </div>
                  </div>
                  <div className="reports-list-control reports-list-control--dates">
                    <span className="reports-date-period-label">Date period</span>
                    <DateRangePicker
                      from={draftAdvanced.dateFrom}
                      to={draftAdvanced.dateTo}
                      max={todayStr}
                      onFromChange={(v) => setAdvancedField({ dateFrom: v && v > todayStr ? todayStr : v })}
                      onToChange={(v) => setAdvancedField({ dateTo: v && v > todayStr ? todayStr : v })}
                    />
                    <p className="reports-date-hint">
                      Filters by calendar day on the same field as &quot;Sort by date&quot; (e.g. 1 Mar–30 Mar for
                      created/uploaded/submitted). Leave blank for all dates. Excel/PDF export uses this period too.
                    </p>
                  </div>
                </div>
              </div>
              <div className="af-drawer-footer">
                <button type="button" className="btn-secondary af-drawer-reset" onClick={resetAdvancedDraft}>
                  Reset
                </button>
                <button type="button" className="btn-submit af-drawer-apply" onClick={applyAdvancedFilters}>
Find Report
                </button>
              </div>
            </div>
          </div>
        )}
        <Toast toasts={toasts} remove={removeToast} />
    </Navbar>
  );
};

export default Reports;

