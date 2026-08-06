import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardService, reportExportService } from '../services/api';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import { getUserRole, getUserDepartment, getUserEmail, canSubmitDepartmentEvidence } from '../utils/roleUtils';
import Toast, { useToast } from './Toast';
import './Dashboard.css';

function pct(num, total) {
  return total === 0 ? 0 : Math.round((num / total) * 100);
}

/* ── Stat Card ── */
function StatCard({ label, value, sub, color, bg, icon }) {
  return (
    <div className="jh-stat-card" style={{ cursor: 'default' }}>
      <div className="jh-stat-row">
        <p className="jh-stat-label">{label}</p>
        <div className="jh-stat-icon" style={{ background: bg, color }}>{icon}</div>
      </div>
      <p className="jh-stat-value" style={{ color }}>{value}</p>
      {sub && <p className="jh-stat-sub">{sub}</p>}
    </div>
  );
}

/* ══════════════════════════════════════════════
   Progress Summary — role-scoped implementation KPIs
   ══════════════════════════════════════════════ */
const ProgressSummary = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [stats, setStats] = useState({
    totalRecommendations: 0, pending: 0, inProgress: 0,
    completed: 0, overdue: 0, uploaded: 0, submitted: 0, validated: 0,
  });
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState(null);

  const userRole = getUserRole();
  const userDept = getUserDepartment();
  const userEmail = getUserEmail();
  const isDeptStaff = canSubmitDepartmentEvidence(userRole);
  const scopeDept = isDeptStaff ? userDept : null;

  useEffect(() => {
    (async () => {
      try {
        setLoading(true);
        const data = await dashboardService.getDashboardStats(scopeDept);
        setStats(data || {});
      } catch {
        showToast({ type: 'error', message: 'Failed to load progress summary' });
      } finally {
        setLoading(false);
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleExport = async (format) => {
    if (exporting) return;
    setExporting(format);
    try {
      if (format === 'excel') {
        await reportExportService.exportProgressSummaryToExcel(scopeDept);
      } else {
        await reportExportService.exportProgressSummaryToPDF(scopeDept);
      }
      showToast({ type: 'success', message: `Progress summary downloaded (${format.toUpperCase()})` });
    } catch (err) {
      showToast({ type: 'error', message: err.message || `Failed to export progress summary to ${format.toUpperCase()}` });
    } finally {
      setExporting(null);
    }
  };

  const total = stats.totalRecommendations || 0;
  const completed = stats.completed || 0;
  const inProgress = stats.inProgress || 0;
  const overdue = stats.overdue || 0;
  const pending = stats.pending || 0;
  const uploaded = stats.uploaded || 0;
  const submitted = stats.submitted || 0;
  const validated = stats.validated || 0;
  const completionRate = pct(completed, total);

  const stages = [
    { label: 'Recommendations uploaded', count: uploaded },
    { label: 'Submissions by departments', count: submitted },
    { label: 'Validated by auditors', count: validated },
  ];

  return (
    <Navbar activePage="reports">
      <div className="jh-page">

        <header className="jh-page-header">
          <div className="jh-header-left">
            <img src="/Logo.jpeg" alt="RRA" className="jh-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="jh-page-title">Implementation Progress Summary</h1>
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
            <p>Loading progress summary…</p>
          </div>
        ) : (
          <>
            <div className="jh-content-grid">

              <div className="jh-col-main">
                <div className="jh-stat-cards">
                  <StatCard
                    label="Total Recommendations"
                    value={total}
                    sub={`${completionRate}% completion rate`}
                    color="#2563eb" bg="#eff6ff"
                    icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>}
                  />
                  <StatCard
                    label="Completed"
                    value={completed}
                    sub="Fully implemented"
                    color="#10b981" bg="#ecfdf5"
                    icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="20 6 9 17 4 12"/></svg>}
                  />
                  <StatCard
                    label="In Progress"
                    value={inProgress}
                    sub="Partially implemented"
                    color="#f97316" bg="#fff7ed"
                    icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>}
                  />
                  <StatCard
                    label="Overdue"
                    value={overdue}
                    sub="Past deadline"
                    color="#ef4444" bg="#fef2f2"
                    icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>}
                  />
                  <StatCard
                    label="Pending Review"
                    value={pending}
                    sub="Awaiting implementation"
                    color="#64748b" bg="#f1f5f9"
                    icon={<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>}
                  />
                </div>

                <div className="jh-table-card">
                  <div className="jh-chart-head">
                    <div>
                      <h3 className="jh-chart-title">Workflow Progress</h3>
                      <p className="jh-chart-sub">Recommendations by pipeline stage (uploaded → submitted → validated)</p>
                    </div>
                    <span className="jh-live-badge">● Live</span>
                  </div>
                  <div className="jh-table-scroll table-scrollbar-safe">
                    <table className="jh-table">
                      <thead>
                        <tr>
                          <th>Stage</th>
                          <th className="jh-td-num">Count</th>
                          <th className="jh-td-num">Total</th>
                          <th>Progress</th>
                        </tr>
                      </thead>
                      <tbody>
                        {stages.map((s) => (
                          <tr key={s.label}>
                            <td className="jh-td-dept">{s.label}</td>
                            <td className="jh-td-num jh-td-bold">{s.count}</td>
                            <td className="jh-td-num">{total}</td>
                            <td>
                              <div className="jh-rate-wrap">
                                <div className="jh-rate-bar">
                                  <div className="jh-rate-fill" style={{ width: `${pct(s.count, total)}%` }}/>
                                </div>
                                <span className="jh-rate-pct">{pct(s.count, total)}%</span>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                      <tfoot>
                        <tr>
                          <td className="jh-td-dept"><strong>Completion</strong></td>
                          <td className="jh-td-num jh-td-bold"><strong>{completed}</strong></td>
                          <td className="jh-td-num"><strong>{total}</strong></td>
                          <td>
                            <div className="jh-rate-wrap">
                              <div className="jh-rate-bar">
                                <div className="jh-rate-fill" style={{ width: `${completionRate}%` }}/>
                              </div>
                              <span className="jh-rate-pct">{completionRate}%</span>
                            </div>
                          </td>
                        </tr>
                      </tfoot>
                    </table>
                  </div>
                </div>
              </div>

              <div className="jh-col-side">
                <div className="jh-side-card">
                  <h3 className="jh-side-title">Summary at a glance</h3>
                  <p className="jh-side-sub">Implementation distribution by status</p>
                  <div className="jh-donut-inner">
                    <div className="jh-donut-legend">
                      <div className="jh-legend-row">
                        <span className="jh-legend-dot" style={{ background: '#10b981' }}/>
                        <span className="jh-legend-lbl">Completed</span>
                        <span className="jh-legend-pct">{pct(completed, total)}%</span>
                      </div>
                      <div className="jh-legend-row">
                        <span className="jh-legend-dot" style={{ background: '#f97316' }}/>
                        <span className="jh-legend-lbl">In progress</span>
                        <span className="jh-legend-pct">{pct(inProgress, total)}%</span>
                      </div>
                      <div className="jh-legend-row">
                        <span className="jh-legend-dot" style={{ background: '#ef4444' }}/>
                        <span className="jh-legend-lbl">Overdue</span>
                        <span className="jh-legend-pct">{pct(overdue, total)}%</span>
                      </div>
                      <div className="jh-legend-row">
                        <span className="jh-legend-dot" style={{ background: '#f59e0b' }}/>
                        <span className="jh-legend-lbl">Pending</span>
                        <span className="jh-legend-pct">{pct(pending, total)}%</span>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="jh-side-card">
                  <h3 className="jh-side-title">Need the full detail?</h3>
                  <p className="jh-side-sub">Export the current summary or browse every recommendation</p>
                  <button
                    className="btn-export btn-excel"
                    style={{ width: '100%', justifyContent: 'center', marginBottom: '0.5rem' }}
                    onClick={() => handleExport('excel')}
                    disabled={!!exporting}
                  >
                    {exporting === 'excel' ? 'Exporting…' : 'Export Summary (Excel)'}
                  </button>
                  <button
                    className="btn-export btn-pdf"
                    style={{ width: '100%', justifyContent: 'center', marginBottom: '0.5rem' }}
                    onClick={() => handleExport('pdf')}
                    disabled={!!exporting}
                  >
                    {exporting === 'pdf' ? 'Exporting…' : 'Export Summary (PDF)'}
                  </button>
                  <button
                    className="jh-btn-ghost"
                    style={{ width: '100%', justifyContent: 'center' }}
                    onClick={() => navigate('/reports')}
                  >
                    View all recommendations
                  </button>
                </div>
              </div>
            </div>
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

export default ProgressSummary;
