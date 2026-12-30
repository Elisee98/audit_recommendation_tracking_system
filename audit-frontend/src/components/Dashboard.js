import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardService, auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import { statusColor } from '../styles/statusTokens';
import { getUserRole, getUserDepartment, canSubmitDepartmentEvidence, isDepartmentalLeader } from '../utils/roleUtils';
import { useDepartmentContext } from '../utils/departmentContext';
import { STATUS_ITEMS, pct, buildDeptStats, buildOverallFromList, isFullyImplemented, isOverdueRec } from '../utils/stats';
import Toast, { useToast } from './Toast';
import './Dashboard.css';

const DEPT_COLORS = [
  '#2563eb','#10b981','#f59e0b','#ef4444','#8b5cf6',
  '#06b6d4','#f97316','#84cc16','#ec4899','#6366f1',
];

/* Classify a record into a matrix bucket with the shared backend-equivalent
   rule (see utils/stats). Kept as a thin local alias so the matrix and
   overall stay in sync with buildDeptStats/buildOverallFromList. */
function implBucket(rec) {
  if (isFullyImplemented(rec)) return 'fullyImplemented';
  const v = `${rec?.implementationStatus || ''} ${rec?.workflowStatus || ''}`;
  if (v.includes('IN_PROGRESS') || v.includes('PARTIALLY_IMPLEMENTED')) return 'partiallyImplemented';
  return 'notImplemented';
}

function buildOverallFromImpl(list) {
  const s = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
  list.forEach((rec) => {
    s.total++;
    s[implBucket(rec)]++;
  });
  return s;
}

function buildDeptStatsImpl(list) {
  const byDept = {};
  list.forEach((rec) => {
    const dept = rec.responsibleDepartment || 'Unknown';
    if (!byDept[dept]) byDept[dept] = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
    byDept[dept].total++;
    byDept[dept][implBucket(rec)]++;
  });
  return byDept;
}

/* Status-card filter predicates (mirror report-service ReportService stats). */
function matchesActiveFilter(rec, filter) {
  switch (filter) {
    case 'completed':
      return isFullyImplemented(rec);
    case 'pending':
      return !isFullyImplemented(rec);
    case 'overdue':
      return isOverdueRec(rec);
    case 'total':
    default:
      return true;
  }
}

/* ── Stat Card (admin/um-stat-card style) ── */
function StatCard({ label, value, sub, color, bg, icon, active = false, onClick }) {
  return (
    <div
      className={`jh-stat-card${active ? ' jh-stat-card--active' : ''}`}
      onClick={onClick}
      style={{
        cursor: onClick ? 'pointer' : undefined,
        borderColor: active ? color : undefined,
        background: active ? `${color}14` : undefined,
      }}
    >
      <span className="jh-stat-icon" style={{ background: bg, color }}>{icon}</span>
      <span className="jh-stat-text">
        <span className="jh-stat-value" style={{ color }}>{value}</span>
        <span className="jh-stat-label">{label}</span>
        {sub && <span className="jh-stat-sub">{sub}</span>}
      </span>
    </div>
  );
}

/* ── Pipeline Area Chart ── */
function PipelineAreaChart({ dsStats }) {
  const total   = dsStats.totalRecommendations || dsStats.total || 0;
  const hasData = total > 0;

  const stages = [
    { label: 'Created',   val: hasData ? total                    : 80 },
    { label: 'Uploaded',  val: hasData ? (dsStats.uploaded  || 0) : 60 },
    { label: 'Submitted', val: hasData ? (dsStats.submitted || 0) : 40 },
    { label: 'Validated', val: hasData ? (dsStats.validated || 0) : 25 },
    { label: 'Done',      val: hasData ? (dsStats.completed || 0) : 15 },
  ];

  const maxVal = Math.max(...stages.map(s => s.val), 1);

  const W = 520, H = 175;
  const PAD = { l: 32, r: 32, t: 28, b: 30 };
  const cW = W - PAD.l - PAD.r;
  const cH = H - PAD.t - PAD.b;

  const pts = stages.map((s, i) => ({
    x: PAD.l + (i / (stages.length - 1)) * cW,
    y: PAD.t + (1 - s.val / maxVal) * cH,
    label: s.label,
    val: s.val,
  }));

  // Smooth cubic bezier line
  let linePath = `M ${pts[0].x} ${pts[0].y}`;
  for (let i = 1; i < pts.length; i++) {
    const cpx = (pts[i - 1].x + pts[i].x) / 2;
    linePath += ` C ${cpx} ${pts[i-1].y} ${cpx} ${pts[i].y} ${pts[i].x} ${pts[i].y}`;
  }
  const areaPath = `${linePath} L ${pts[pts.length-1].x} ${PAD.t + cH} L ${pts[0].x} ${PAD.t + cH} Z`;

  const gridVals = [0.25, 0.5, 0.75, 1];

  return (
    <svg viewBox={`0 0 ${W} ${H}`} width="100%" xmlns="http://www.w3.org/2000/svg">
      <defs>
        <linearGradient id="jhAreaGrad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%"   stopColor="#2563eb" stopOpacity="0.18"/>
          <stop offset="100%" stopColor="#2563eb" stopOpacity="0"/>
        </linearGradient>
      </defs>

      {/* Horizontal grid lines */}
      {gridVals.map((t, i) => {
        const y = PAD.t + (1 - t) * cH;
        return (
          <line key={i} x1={PAD.l} y1={y} x2={W - PAD.r} y2={y}
            stroke="var(--color-border)" strokeWidth="1" strokeDasharray="4,5"/>
        );
      })}

      {/* Baseline */}
      <line x1={PAD.l} y1={PAD.t + cH} x2={W - PAD.r} y2={PAD.t + cH}
        stroke="var(--color-border)" strokeWidth="1"/>

      {/* Area fill */}
      <path d={areaPath} fill="url(#jhAreaGrad)"/>

      {/* Line */}
      <path d={linePath} stroke="#2563eb" strokeWidth="2.5"
        fill="none" strokeLinecap="round" strokeLinejoin="round"/>

      {/* Data points + labels */}
      {pts.map((pt, i) => (
        <g key={i}>
          <circle cx={pt.x} cy={pt.y} r="5" fill="var(--color-surface)" stroke="#2563eb" strokeWidth="2.5"/>
          <text x={pt.x} y={pt.y - 10} textAnchor="middle"
            fill="var(--color-text)" fontSize="11" fontWeight="700" fontFamily="sans-serif">
            {pt.val}
          </text>
          <text x={pt.x} y={PAD.t + cH + 16} textAnchor="middle"
            fill="var(--color-text-muted)" fontSize="11" fontFamily="sans-serif" fontWeight="600">
            {pt.label}
          </text>
        </g>
      ))}
    </svg>
  );
}

/* ── Status Donut ── */
function StatusDonut({ overall }) {
  const total = Math.max(overall.total, 1);
  const R = 68, RI = 44, CX = 100, CY = 100;

  const toRad = (a) => (a * Math.PI) / 180;
  let cumAngle = -90;

  const segs = STATUS_ITEMS.map((s) => {
    const v  = overall[s.key] || 0;
    const angle = (v / total) * 360;
    const start = cumAngle;
    cumAngle += angle;
    const end = cumAngle;
    if (v === 0) return { ...s, v, d: '' };
    const x1 = CX + R  * Math.cos(toRad(start)), y1 = CY + R  * Math.sin(toRad(start));
    const x2 = CX + R  * Math.cos(toRad(end)),   y2 = CY + R  * Math.sin(toRad(end));
    const x3 = CX + RI * Math.cos(toRad(end)),   y3 = CY + RI * Math.sin(toRad(end));
    const x4 = CX + RI * Math.cos(toRad(start)), y4 = CY + RI * Math.sin(toRad(start));
    const large = angle > 180 ? 1 : 0;
    const d = `M${x1} ${y1} A${R} ${R} 0 ${large} 1 ${x2} ${y2} L${x3} ${y3} A${RI} ${RI} 0 ${large} 0 ${x4} ${y4}Z`;
    return { ...s, v, d };
  });

  const fullyPct = pct(overall.fullyImplemented, overall.total);

  return (
    <div className="jh-donut-inner">
      <div className="jh-donut-svg-wrap">
        <svg viewBox="0 0 200 200" width="170" height="170">
          <circle cx={CX} cy={CY} r={R} fill="none" stroke="#f1f5f9" strokeWidth="24"/>
          {segs.map((s) => s.d ? (
            <path key={s.key} d={s.d} fill={statusColor(s.key)} stroke="white" strokeWidth="1.5"/>
          ) : null)}
          <text x={CX} y={CY - 6} textAnchor="middle"
            fill="#0f172a" fontSize="22" fontWeight="800" fontFamily="sans-serif">
            {fullyPct}%
          </text>
          <text x={CX} y={CY + 14} textAnchor="middle"
            fill="#64748b" fontSize="10" fontFamily="sans-serif">
            complete
          </text>
        </svg>
      </div>
      <div className="jh-donut-legend">
        {STATUS_ITEMS.map((s) => (
          <div key={s.key} className="jh-legend-row">
            <span className="jh-legend-dot" style={{ background: statusColor(s.key) }}/>
            <span className="jh-legend-lbl">{s.short}</span>
            <span className="jh-legend-pct">{pct(overall[s.key] || 0, overall.total)}%</span>
          </div>
        ))}
      </div>
    </div>
  );
}

/* ── Department List ── */
function DeptList({ topDepts }) {
  if (topDepts.length === 0) {
    return <p className="jh-no-data">No department data yet.</p>;
  }
  const maxTotal = Math.max(...topDepts.map(([, ds]) => ds.total), 1);
  return (
    <div className="jh-dept-list">
      {topDepts.slice(0, 6).map(([dept, ds], idx) => (
        <div key={dept} className="jh-dept-row">
          <div className="jh-dept-avatar" style={{ background: DEPT_COLORS[idx % DEPT_COLORS.length] }}>
            {dept.charAt(0).toUpperCase()}
          </div>
          <div className="jh-dept-info">
            <div className="jh-dept-name-line">
              <span className="jh-dept-name" title={dept}>{dept}</span>
              <span className="jh-dept-total">{ds.total}</span>
            </div>
            <div className="jh-dept-bar-track">
              <div className="jh-dept-bar-fill"
                style={{ width: `${(ds.total / maxTotal) * 100}%`, background: DEPT_COLORS[idx % DEPT_COLORS.length] }}/>
            </div>
          </div>
          <span className="jh-dept-pct-badge"
            style={{ color: DEPT_COLORS[idx % DEPT_COLORS.length] }}>
            {pct(ds.fullyImplemented, ds.total)}%
          </span>
        </div>
      ))}
    </div>
  );
}

/* ══════════════════════════════════════════════
   Main Dashboard Component
   ══════════════════════════════════════════════ */
const Dashboard = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [dsStats, setDsStats] = useState({
    totalRecommendations:0, pending:0, inProgress:0,
    completed:0, overdue:0, uploaded:0, submitted:0, validated:0,
  });
  const [allRecs, setAllRecs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [matrixPage, setMatrixPage] = useState(1);
  const [activeFilter, setActiveFilter] = useState('total');
  const [selectedDept, selectDept, clearDept] = useDepartmentContext();
  const MATRIX_PAGE_SIZE = 5;

  const [userEmail] = useState(() => localStorage.getItem('userEmail') || '');
  const userRole     = getUserRole();
  const userDept     = getUserDepartment();
  const isDeptStaff  = canSubmitDepartmentEvidence(userRole);
  const isDeptScoped = isDeptStaff || isDepartmentalLeader(userRole);

  useEffect(() => {
    if (isDeptScoped) selectDept(userDept || null);
    (async () => {
      try {
        setLoading(true);
        setError('');
        const dept = isDeptScoped ? userDept : selectedDept;
        const [stats, recs] = await Promise.all([
          dashboardService.getDashboardStats(dept),
          auditRecommendationService.getAllRecommendations(),
        ]);
        setDsStats(stats || {});
        const recommendationList = Array.isArray(recs) ? recs : [];
        setAllRecs(isDeptScoped && userDept
          ? recommendationList.filter((rec) => (rec.responsibleDepartment || '').trim().toLowerCase() === userDept.trim().toLowerCase())
          : recommendationList);
      } catch (err) {
        const message = err?.message || 'Failed to load dashboard data';
        setError(message);
        showToast({ type: 'error', message: 'Dashboard unavailable', subMessage: message });
      } finally {
        setLoading(false);
      }
    })();
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const filteredRecs = useMemo(
    () => (activeFilter === 'total' ? allRecs : allRecs.filter((r) => matchesActiveFilter(r, activeFilter))),
    [allRecs, activeFilter],
  );
  const overall = useMemo(
    () => (activeFilter === 'total' ? buildOverallFromList(allRecs) : buildOverallFromImpl(filteredRecs)),
    [activeFilter, allRecs, filteredRecs],
  );
  const byDept = useMemo(
    () => (activeFilter === 'total' ? buildDeptStats(allRecs) : buildDeptStatsImpl(filteredRecs)),
    [activeFilter, allRecs, filteredRecs],
  );
  const topDepts = useMemo(
    () => Object.entries(byDept).sort((a, b) => b[1].total - a[1].total).slice(0, 10),
    [byDept],
  );
  const allDeptsSorted = useMemo(
    () => Object.entries(byDept).sort((a, b) => b[1].total - a[1].total),
    [byDept],
  );
  const mTotalPages = Math.max(1, Math.ceil(allDeptsSorted.length / MATRIX_PAGE_SIZE));
  const pagedDepts  = allDeptsSorted.slice((matrixPage - 1) * MATRIX_PAGE_SIZE, matrixPage * MATRIX_PAGE_SIZE);

  const completionRate = pct(dsStats.completed || 0, dsStats.totalRecommendations || dsStats.total || 0);

  return (
    <Navbar activePage="dashboard">
      <div className="jh-page">

        {/* ── Page Header ── */}
        <header className="jh-page-header">
          <div className="jh-header-left">
            <img src="/Logo.jpeg" alt="RRA" className="jh-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="jh-page-title">Analytics Dashboard</h1>
              <p className="jh-page-sub">
                Rwanda Revenue Authority — Audit Recommendation Tracking System
                {isDeptStaff && userDept && <span className="jh-dept-chip">{userDept}</span>}
              </p>
            </div>
          </div>
          <div className="jh-header-right">
            <NotificationBell userEmail={userEmail} />
            <button className="jh-btn-primary" onClick={() => navigate('/home')}>Home</button>
          </div>
        </header>

        {loading ? (
          <div className="jh-spinner-wrap">
            <div className="jh-spinner"/>
            <p>Loading analytics…</p>
          </div>
        ) : (
          <><div className="jh-content-grid">

            {error && (
              <div className="jh-error-banner" role="alert" style={{ gridColumn: '1 / -1', background: '#fef2f2', border: '1px solid #fecaca', color: '#991b1b', borderRadius: '10px', padding: '12px 16px', marginBottom: '12px' }}>
                <strong>Dashboard unavailable:</strong> {error}
              </div>
            )}

            {/* Left column */}
            <div className="jh-col-main">

              {/* Stat cards */}
              <div className="jh-stat-cards">
                <StatCard
                  label="Total Recommendations"
                  value={dsStats.totalRecommendations ?? dsStats.total ?? 0}
                  sub={`${completionRate}% completion rate`}
                  color="#2563eb" bg="#eff6ff"
                  icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>}
                  active={activeFilter === 'total'}
                  onClick={() => { setActiveFilter('total'); setMatrixPage(1); }}
                />
                <StatCard
                  label="Completed"
                  value={dsStats.completed ?? 0}
                  sub={`${dsStats.overdue ?? 0} overdue items`}
                  color="#10b981" bg="#ecfdf5"
                  icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="20 6 9 17 4 12"/></svg>}
                  active={activeFilter === 'completed'}
                  onClick={() => { setActiveFilter('completed'); setMatrixPage(1); }}
                />
                <StatCard
                  label="Pending Review"
                  value={dsStats.pending ?? 0}
                  sub="Awaiting implementation"
                  color="#f59e0b" bg="#fffbeb"
                  icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>}
                  active={activeFilter === 'pending'}
                  onClick={() => { setActiveFilter('pending'); setMatrixPage(1); }}
                />
                <StatCard
                  label="Overdue"
                  value={dsStats.overdue ?? 0}
                  sub="Past deadline"
                  color="#ef4444" bg="#fef2f2"
                  icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>}
                  active={activeFilter === 'overdue'}
                  onClick={() => { setActiveFilter('overdue'); setMatrixPage(1); }}
                />
              </div>

              {/* Pipeline chart */}
              <div className="jh-chart-card">
                <div className="jh-chart-head">
                  <div>
                    <h3 className="jh-chart-title">Implementation Pipeline</h3>
                    <p className="jh-chart-sub">Audit recommendations by pipeline stage</p>
                  </div>
                  <span className="jh-live-badge">● Live</span>
                </div>
                <PipelineAreaChart dsStats={dsStats} />
              </div>
            </div>

            {/* Right column */}
            <div className="jh-col-side">

              {/* Status donut */}
              <div className="jh-side-card">
                <h3 className="jh-side-title">Status Breakdown</h3>
                <p className="jh-side-sub">Implementation distribution by status</p>
                <StatusDonut overall={overall} />
              </div>

              {/* Department list */}
              <div className="jh-side-card">
                <h3 className="jh-side-title">Department Performance</h3>
                <p className="jh-side-sub">Top departments by recommendation count</p>
                {topDepts.length === 0 ? (
                  <p className="jh-no-data">No department data yet.</p>
                ) : (
                  <DeptList topDepts={topDepts} />
                )}
              </div>
            </div>
          </div>

          {/* ── Department Matrix ── */}
          {allDeptsSorted.length > 0 && (
            <div className="jh-overview-matrix">
              <div className="jh-table-card">
                <div className="jh-chart-head">
                  <div>
                    <h3 className="jh-chart-title">Implementation Status Matrix</h3>
                    <p className="jh-chart-sub">
                      Detailed breakdown by department
                      {activeFilter !== 'total' && <> · Showing {filteredRecs.length} of {allRecs.length} recommendations</>}
                    </p>
                  </div>
                  {isDeptScoped && userDept ? (
                    <span className="jh-dept-chip">{userDept}</span>
                  ) : selectedDept ? (
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexShrink: 0 }}>
                      <span
                        style={{
                          fontSize: '0.75rem', fontWeight: 600, color: '#2563eb',
                          background: '#eff6ff', border: '1px solid #bfdbfe',
                          borderRadius: '999px', padding: '0.25rem 0.65rem', whiteSpace: 'nowrap',
                        }}
                        title={`Context: ${selectedDept}`}
                      >
                        Context: {selectedDept}
                      </span>
                      <button
                        type="button"
                        onClick={() => clearDept()}
                        title="Clear department context (All Departments)"
                        style={{
                          fontSize: '0.75rem', fontWeight: 600, cursor: 'pointer',
                          color: 'var(--color-text-muted)', background: 'transparent',
                          border: '1px solid var(--color-border)', borderRadius: '999px',
                          padding: '0.25rem 0.6rem', whiteSpace: 'nowrap',
                        }}
                      >
                        Clear
                      </button>
                    </div>
                  ) : null}
                </div>
                <div className="jh-table-scroll table-scrollbar-safe">
                  <table className="jh-table">
                    <thead>
                      <tr>
                        <th>Department</th>
                        <th className="jh-td-num">Total</th>
                        {STATUS_ITEMS.map((s) => (
                          <th key={s.key} className="jh-td-num" style={{ color: statusColor(s.key) }}>{s.short}</th>
                        ))}
                        <th>Rate</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pagedDepts.map(([dept, ds]) => {
                        const isActiveDept = !!selectedDept && selectedDept === dept;
                        return (
                        <tr
                          key={dept}
                          className="jh-matrix-row"
                          onClick={isDeptScoped ? undefined : () => selectDept(dept)}
                          title={isActiveDept ? `${dept} — selected report context` : `Set report context to ${dept}`}
                          style={{
                            cursor: isDeptScoped ? 'default' : 'pointer',
                            background: isActiveDept ? 'rgba(37,99,235,0.08)' : undefined,
                          }}
                        >
                          <td className="jh-td-dept">{dept}</td>
                          <td className="jh-td-num jh-td-bold">{ds.total}</td>
                          {STATUS_ITEMS.map((s) => (
                            <td key={s.key} className="jh-td-num" style={{ color: statusColor(s.key) }}>
                              <span className="jh-td-count">{ds[s.key] || 0}</span>
                              <span className="jh-td-pct">{pct(ds[s.key] || 0, ds.total)}%</span>
                            </td>
                          ))}
                          <td>
                            <div className="jh-rate-wrap">
                              <div className="jh-rate-bar">
                                <div className="jh-rate-fill" style={{ width: `${pct(ds.fullyImplemented, ds.total)}%` }}/>
                              </div>
                              <span className="jh-rate-pct">{pct(ds.fullyImplemented, ds.total)}%</span>
                            </div>
                          </td>
                        </tr>
                        );
                      })}
                    </tbody>
                    <tfoot>
                      <tr
                        onClick={!isDeptScoped && selectedDept ? () => clearDept() : undefined}
                        title={!isDeptScoped && selectedDept ? 'Clear context — All Departments' : undefined}
                        style={!isDeptScoped && selectedDept ? { cursor: 'pointer' } : undefined}
                      >
                        <td className="jh-td-dept"><strong>Total</strong></td>
                        <td className="jh-td-num jh-td-bold"><strong>{overall.total}</strong></td>
                        {STATUS_ITEMS.map((s) => (
                          <td key={s.key} className="jh-td-num" style={{ color: statusColor(s.key) }}>
                            <strong>{overall[s.key] || 0}</strong>
                          </td>
                        ))}
                        <td>
                          <div className="jh-rate-wrap">
                            <div className="jh-rate-bar">
                              <div className="jh-rate-fill" style={{ width: `${pct(overall.fullyImplemented, overall.total)}%` }}/>
                            </div>
                            <span className="jh-rate-pct">{pct(overall.fullyImplemented, overall.total)}%</span>
                          </div>
                        </td>
                      </tr>
                    </tfoot>
                  </table>
                </div>
                {mTotalPages > 1 && (() => {
                  const pages = [];
                  if (mTotalPages <= 7) {
                    for (let i = 1; i <= mTotalPages; i++) pages.push(i);
                  } else if (matrixPage <= 4) {
                    pages.push(1, 2, 3, 4, 5, '…', mTotalPages);
                  } else if (matrixPage >= mTotalPages - 3) {
                    pages.push(1, '…', mTotalPages - 4, mTotalPages - 3, mTotalPages - 2, mTotalPages - 1, mTotalPages);
                  } else {
                    pages.push(1, '…', matrixPage - 1, matrixPage, matrixPage + 1, '…', mTotalPages);
                  }
                  return (
                    <div style={{ display: 'flex', gap: '4px', justifyContent: 'center', padding: '10px 16px', borderTop: '1px solid var(--color-border)', flexWrap: 'wrap' }}>
                      <button
                        onClick={() => setMatrixPage(p => Math.max(1, p - 1))}
                        disabled={matrixPage === 1}
                        style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid var(--color-border)', background: 'var(--color-surface)', cursor: matrixPage === 1 ? 'default' : 'pointer', opacity: matrixPage === 1 ? 0.4 : 1 }}
                      >‹</button>
                      {pages.map((p, i) =>
                        p === '…'
                          ? <span key={`e${i}`} style={{ padding: '4px 8px', color: 'var(--color-text-muted)' }}>…</span>
                          : <button
                              key={p}
                              onClick={() => setMatrixPage(p)}
                              style={{ padding: '4px 10px', borderRadius: '6px', border: `1px solid ${matrixPage === p ? 'var(--color-primary)' : 'var(--color-border)'}`, background: matrixPage === p ? 'var(--color-primary)' : 'var(--color-surface)', color: matrixPage === p ? '#fff' : 'inherit', cursor: 'pointer', fontWeight: matrixPage === p ? 700 : 400 }}
                            >{p}</button>
                      )}
                      <button
                        onClick={() => setMatrixPage(p => Math.min(mTotalPages, p + 1))}
                        disabled={matrixPage === mTotalPages}
                        style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid var(--color-border)', background: 'var(--color-surface)', cursor: matrixPage === mTotalPages ? 'default' : 'pointer', opacity: matrixPage === mTotalPages ? 0.4 : 1 }}
                      >›</button>
                    </div>
                  );
                })()}
              </div>
            </div>
          )}
          </>
        )}

        <footer className="jh-footer">
          &copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department
        </footer>
      </div>

      <Toast toasts={toasts} remove={removeToast} />
    </Navbar>
  );
};

export default Dashboard;
