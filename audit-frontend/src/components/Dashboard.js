import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardService, auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import { statusColor } from '../styles/statusTokens';
import {
  getUserRole, getUserDepartment,
  canSubmitDepartmentEvidence,
} from '../utils/roleUtils';
import Toast, { useToast } from './Toast';
import './Dashboard.css';

const DEPT_COLORS = [
  '#3b82f6','#10b981','#f59e0b','#ef4444','#8b5cf6',
  '#06b6d4','#f97316','#84cc16','#ec4899','#6366f1',
];

function pct(num, total) {
  return total === 0 ? 0 : Math.round((num / total) * 100);
}

function buildDeptStats(list) {
  const byDept = {};
  list.forEach((rec) => {
    const vs = rec.validationStatus || 'NOT_IMPLEMENTED';
    const dept = rec.responsibleDepartment || 'Unknown';
    if (!byDept[dept]) byDept[dept] = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
    byDept[dept].total++;
    if (vs === 'FULLY_IMPLEMENTED')              byDept[dept].fullyImplemented++;
    else if (vs === 'PARTIALLY_IMPLEMENTED')     byDept[dept].partiallyImplemented++;
    else if (vs === 'BEYOND_RRA_MANAGEMENT_CONTROL') byDept[dept].beyondControl++;
    else if (vs === 'NOT_APPLICABLE')            byDept[dept].notApplicable++;
    else                                         byDept[dept].notImplemented++;
  });
  return byDept;
}

function buildOverallFromList(list) {
  const s = { total:0, fullyImplemented:0, partiallyImplemented:0, notImplemented:0, beyondControl:0, notApplicable:0 };
  list.forEach((rec) => {
    const vs = rec.validationStatus || 'NOT_IMPLEMENTED';
    s.total++;
    if (vs === 'FULLY_IMPLEMENTED')              s.fullyImplemented++;
    else if (vs === 'PARTIALLY_IMPLEMENTED')     s.partiallyImplemented++;
    else if (vs === 'BEYOND_RRA_MANAGEMENT_CONTROL') s.beyondControl++;
    else if (vs === 'NOT_APPLICABLE')            s.notApplicable++;
    else                                         s.notImplemented++;
  });
  return s;
}

// SVG donut arc helper
function donutArc(value, total, r = 72, cx = 100, cy = 100) {
  if (total === 0) return { dasharray: '0 452.4', dashoffset: '113.1' };
  const circumference = 2 * Math.PI * r;
  const filled = (value / total) * circumference;
  return { dasharray: `${filled} ${circumference}`, dashoffset: `${circumference / 4}` };
}

const STATUS_ITEMS = [
  { key: 'fullyImplemented',      label: 'Fully Implemented',   short: 'Fully' },
  { key: 'partiallyImplemented',  label: 'Partially Implemented', short: 'Partially' },
  { key: 'notImplemented',        label: 'Not Implemented',     short: 'Not Impl.' },
  { key: 'beyondControl',         label: 'Beyond RRA Control',  short: 'Beyond Ctrl' },
  { key: 'notApplicable',         label: 'Not Applicable',      short: 'N/A' },
];

const Dashboard = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [dsStats, setDsStats] = useState({ totalRecommendations:0, pending:0, inProgress:0, completed:0, overdue:0, uploaded:0, submitted:0, validated:0 });
  const [allRecs, setAllRecs]     = useState([]);
  const [loading, setLoading]     = useState(true);
  const [userEmail]   = useState(() => localStorage.getItem('userEmail') || '');
  const userRole      = getUserRole();
  const userDepartment = getUserDepartment();
  const isDeptStaff   = canSubmitDepartmentEvidence(userRole);

  useEffect(() => {
    (async () => {
      try {
        setLoading(true);
        const dept = isDeptStaff ? userDepartment : null;
        const [stats, recs] = await Promise.all([
          dashboardService.getDashboardStats(dept),
          auditRecommendationService.getAllRecommendations(),
        ]);
        setDsStats(stats || {});
        setAllRecs(Array.isArray(recs) ? recs : []);
      } catch {
        showToast({ type: 'error', message: 'Failed to load dashboard data' });
      } finally {
        setLoading(false);
      }
    })();
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const overall  = useMemo(() => buildOverallFromList(allRecs), [allRecs]);
  const byDept   = useMemo(() => buildDeptStats(allRecs), [allRecs]);
  const topDepts = useMemo(
    () => Object.entries(byDept).sort((a, b) => b[1].total - a[1].total).slice(0, 10),
    [byDept],
  );

  const total = overall.total || 1;
  const maxBar = Math.max(...STATUS_ITEMS.map(s => overall[s.key] || 0), 1);

  // Pie arcs (multi-segment)
  const pieArcs = useMemo(() => {
    let cumAngle = -90; // start at top
    return STATUS_ITEMS.map((s) => {
      const v = overall[s.key] || 0;
      const angle = (v / total) * 360;
      const start = cumAngle;
      cumAngle += angle;
      const end = cumAngle;
      const r = 80;
      const cx = 100; const cy = 100;
      const toRad = (a) => (a * Math.PI) / 180;
      const x1 = cx + r * Math.cos(toRad(start));
      const y1 = cy + r * Math.sin(toRad(start));
      const x2 = cx + r * Math.cos(toRad(end));
      const y2 = cy + r * Math.sin(toRad(end));
      const large = angle > 180 ? 1 : 0;
      const d = v > 0 ? `M ${cx} ${cy} L ${x1} ${y1} A ${r} ${r} 0 ${large} 1 ${x2} ${y2} Z` : '';
      return { ...s, d, color: statusColor(s.key), value: v };
    });
  }, [overall, total]);

  // Donut for overall completion
  const { dasharray, dashoffset } = donutArc(overall.fullyImplemented, overall.total);

  const KPI_CARDS = [
    { label: 'Total', value: dsStats.totalRecommendations, color: '#3b82f6', bg: '#eff6ff',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg> },
    { label: 'Pending', value: dsStats.pending, color: '#f59e0b', bg: '#fffbeb',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg> },
    { label: 'In Progress', value: dsStats.inProgress, color: '#8b5cf6', bg: '#f5f3ff',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M23 12a11.05 11.05 0 0 0-22 0zm-5 7a3 3 0 0 1-6 0v-7"/></svg> },
    { label: 'Completed', value: dsStats.completed, color: '#10b981', bg: '#ecfdf5',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="20 6 9 17 4 12"/></svg> },
    { label: 'Overdue', value: dsStats.overdue, color: '#ef4444', bg: '#fef2f2',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg> },
    { label: 'Validated', value: dsStats.validated, color: '#06b6d4', bg: '#ecfeff',
      icon: <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg> },
  ];

  return (
    <Navbar activePage="dashboard">
      {/* ── Page Header ── */}
      <header className="db-page-header">
        <div className="db-header-brand">
          <img src="/Logo.jpeg" alt="RRA" className="db-logo" onClick={() => navigate('/home')} />
          <div className="db-header-titles">
            <h1 className="db-page-title">Analytics Dashboard</h1>
            <p className="db-page-subtitle">
              Rwanda Revenue Authority — Audit Recommendation Tracking System
              {isDeptStaff && userDepartment && <span className="db-dept-tag">{userDepartment}</span>}
            </p>
          </div>
        </div>
        <div className="db-header-actions">
          <NotificationBell userEmail={userEmail} />
          <button className="db-action-btn db-action-btn--ghost" onClick={() => navigate('/reports')}>
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
            Reports
          </button>
          <button className="db-action-btn db-action-btn--primary" onClick={() => navigate('/home')}>
            Home
          </button>
        </div>
      </header>

      <main className="db-main">
        {loading ? (
          <div className="db-spinner-wrap">
            <div className="db-spinner" />
            <p>Loading analytics…</p>
          </div>
        ) : (
          <>
            {/* ── KPI Cards ── */}
            <section className="db-kpi-grid">
              {KPI_CARDS.map((card) => (
                <div className="db-kpi-card" key={card.label}>
                  <div className="db-kpi-icon" style={{ background: card.bg, color: card.color }}>
                    {card.icon}
                  </div>
                  <div className="db-kpi-body">
                    <p className="db-kpi-label">{card.label}</p>
                    <p className="db-kpi-value" style={{ color: card.color }}>{card.value}</p>
                  </div>
                  <div className="db-kpi-bar" style={{ background: card.bg }}>
                    <div className="db-kpi-bar-fill" style={{ width: `${pct(card.value, dsStats.totalRecommendations || 1)}%`, background: card.color }} />
                  </div>
                </div>
              ))}
            </section>

            {/* ── Charts row ── */}
            <section className="db-charts-grid">
              {/* Bar chart */}
              <div className="db-chart-panel">
                <div className="db-panel-head">
                  <div>
                    <h3 className="db-panel-title">Implementation Status</h3>
                    <p className="db-panel-sub">Recommendations breakdown by validation status</p>
                  </div>
                </div>
                <div className="db-bar-chart">
                  {STATUS_ITEMS.map((s) => {
                    const v = overall[s.key] || 0;
                    const h = Math.round((v / maxBar) * 100);
                    return (
                      <div className="db-bar-col" key={s.key}>
                        <div className="db-bar-track">
                          <div className="db-bar-fill" style={{ height: `${h}%`, background: statusColor(s.key) }} title={`${s.label}: ${v}`}>
                            {v > 0 && <span className="db-bar-num">{v}</span>}
                          </div>
                        </div>
                        <p className="db-bar-lbl">{s.short}</p>
                        <p className="db-bar-pct" style={{ color: statusColor(s.key) }}>{pct(v, overall.total)}%</p>
                      </div>
                    );
                  })}
                </div>
              </div>

              {/* Donut + pie panel */}
              <div className="db-chart-panel">
                <div className="db-panel-head">
                  <div>
                    <h3 className="db-panel-title">Completion Overview</h3>
                    <p className="db-panel-sub">Overall implementation rate and distribution</p>
                  </div>
                </div>
                <div className="db-donut-pie-row">
                  {/* Donut */}
                  <div className="db-donut-wrap">
                    <svg viewBox="0 0 200 200" className="db-donut-svg">
                      <circle cx="100" cy="100" r="72" fill="none" stroke="#f1f5f9" strokeWidth="28"/>
                      <circle cx="100" cy="100" r="72" fill="none"
                        stroke={statusColor('fullyImplemented')} strokeWidth="28"
                        strokeDasharray={dasharray} strokeDashoffset={dashoffset}
                        transform="rotate(0 100 100)" strokeLinecap="round"
                      />
                    </svg>
                    <div className="db-donut-label">
                      <span className="db-donut-pct">{pct(overall.fullyImplemented, overall.total)}%</span>
                      <span className="db-donut-sub">Fully done</span>
                    </div>
                  </div>
                  {/* Pie */}
                  <div className="db-pie-col">
                    <svg viewBox="0 0 200 200" className="db-pie-svg">
                      {pieArcs.map((arc) => (
                        arc.d ? <path key={arc.key} d={arc.d} fill={arc.color} stroke="#fff" strokeWidth="2" opacity="0.9"/> : null
                      ))}
                    </svg>
                    <div className="db-pie-legend">
                      {STATUS_ITEMS.map((s) => (
                        <div className="db-legend-row" key={s.key}>
                          <span className="db-legend-dot" style={{ background: statusColor(s.key) }}/>
                          <span className="db-legend-text">{s.label}</span>
                          <span className="db-legend-val" style={{ color: statusColor(s.key) }}>
                            {overall[s.key] || 0}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            </section>

            {/* ── Department Performance ── */}
            {topDepts.length > 0 && (
              <section className="db-dept-panel">
                <div className="db-panel-head">
                  <div>
                    <h3 className="db-panel-title">Department Performance</h3>
                    <p className="db-panel-sub">Implementation status per department — top {topDepts.length}</p>
                  </div>
                  <div className="db-dept-legend-inline">
                    {STATUS_ITEMS.map((s) => (
                      <span className="db-inline-legend" key={s.key}>
                        <span className="db-legend-dot" style={{ background: statusColor(s.key) }}/>
                        {s.short}
                      </span>
                    ))}
                  </div>
                </div>
                <div className="db-dept-rows">
                  {topDepts.map(([dept, ds], idx) => (
                    <div className="db-dept-row" key={dept}>
                      <div className="db-dept-label">
                        <span className="db-dept-avatar" style={{ background: DEPT_COLORS[idx % DEPT_COLORS.length] }}>
                          {dept.charAt(0)}
                        </span>
                        <span className="db-dept-name" title={dept}>{dept}</span>
                      </div>
                      <div className="db-dept-bar-wrap">
                        <div className="db-dept-bar">
                          {ds.total > 0 && STATUS_ITEMS.map((s) => (
                            (ds[s.key] || 0) > 0 && (
                              <div key={s.key}
                                className="db-dept-seg"
                                style={{ width:`${((ds[s.key] || 0)/ds.total)*100}%`, background: statusColor(s.key) }}
                                title={`${s.label}: ${ds[s.key] || 0}`}
                              />
                            )
                          ))}
                        </div>
                        <span className="db-dept-count">{ds.total}</span>
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            )}

            {/* ── Matrix Table ── */}
            {topDepts.length > 0 && (
              <section className="db-table-panel">
                <div className="db-panel-head">
                  <div>
                    <h3 className="db-panel-title">Implementation Status Matrix</h3>
                    <p className="db-panel-sub">Detailed breakdown by department</p>
                  </div>
                </div>
                <div className="db-table-scroll">
                  <table className="db-table">
                    <thead>
                      <tr>
                        <th>Department</th>
                        <th>Total</th>
                        {STATUS_ITEMS.map((s) => (
                          <th key={s.key} style={{ color: statusColor(s.key) }}>{s.short}</th>
                        ))}
                        <th>Rate</th>
                      </tr>
                    </thead>
                    <tbody>
                      {topDepts.map(([dept, ds]) => (
                        <tr key={dept}>
                          <td className="db-td-dept">{dept}</td>
                          <td className="db-td-num db-td-total">{ds.total}</td>
                          {STATUS_ITEMS.map((s) => (
                            <td key={s.key} className="db-td-num" style={{ color: statusColor(s.key) }}>
                              {ds[s.key] || 0}
                              <span className="db-td-pct"> {pct(ds[s.key] || 0, ds.total)}%</span>
                            </td>
                          ))}
                          <td className="db-td-rate">
                            <div className="db-mini-bar">
                              <div className="db-mini-fill" style={{ width:`${pct(ds.fullyImplemented, ds.total)}%` }}/>
                            </div>
                            <span className="db-mini-pct">{pct(ds.fullyImplemented, ds.total)}%</span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                    <tfoot>
                      <tr>
                        <td className="db-td-dept"><strong>Total</strong></td>
                        <td className="db-td-num db-td-total"><strong>{overall.total}</strong></td>
                        {STATUS_ITEMS.map((s) => (
                          <td key={s.key} className="db-td-num" style={{ color: statusColor(s.key) }}>
                            <strong>{overall[s.key] || 0}</strong>
                          </td>
                        ))}
                        <td className="db-td-rate">
                          <div className="db-mini-bar">
                            <div className="db-mini-fill" style={{ width:`${pct(overall.fullyImplemented, overall.total)}%` }}/>
                          </div>
                          <span className="db-mini-pct">{pct(overall.fullyImplemented, overall.total)}%</span>
                        </td>
                      </tr>
                    </tfoot>
                  </table>
                </div>
              </section>
            )}

            {topDepts.length === 0 && !loading && (
              <div className="db-empty">
                <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="var(--color-text-muted)" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
                  <line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/>
                </svg>
                <p>No recommendation data available yet.</p>
                <button className="db-action-btn db-action-btn--primary" onClick={() => navigate('/audit-entry')}>
                  Create first recommendation
                </button>
              </div>
            )}
          </>
        )}
      </main>

      <footer className="db-footer">
        &copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department
      </footer>

      <Toast toasts={toasts} remove={removeToast} />
    </Navbar>
  );
};

export default Dashboard;
