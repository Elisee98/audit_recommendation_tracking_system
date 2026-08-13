import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import { statusColor } from '../styles/statusTokens';
import { getUserRole, getUserDepartment, getUserEmail, canSubmitDepartmentEvidence } from '../utils/roleUtils';
import { useDepartmentContext } from '../utils/departmentContext';
import Toast, { useToast } from './Toast';
import './Dashboard.css';
import './Action.css';

function pct(num, total) {
  return total === 0 ? 0 : Math.round((num / total) * 100);
}

const STATUS_ITEMS = [
  { key: 'fullyImplemented',     label: 'Fully Implemented',    short: 'Fully'   },
  { key: 'partiallyImplemented', label: 'Partially Implemented', short: 'Partial' },
  { key: 'notImplemented',       label: 'Not Implemented',       short: 'Not Impl.' },
  { key: 'beyondControl',        label: 'Beyond RRA Control',    short: 'Beyond'  },
  { key: 'notApplicable',        label: 'Not Applicable',        short: 'N/A'     },
];

function buildDeptStats(list) {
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

function buildOverallFromList(list) {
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

const Action = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [allRecs, setAllRecs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [matrixPage, setMatrixPage] = useState(1);
  const [selectedDept, selectDept, clearDept] = useDepartmentContext();
  const MATRIX_PAGE_SIZE = 5;

  const [userEmail] = useState(() => localStorage.getItem('userEmail') || '');
  const userRole    = getUserRole();
  const userDept    = getUserDepartment();
  const isDeptStaff = canSubmitDepartmentEvidence(userRole);

  useEffect(() => {
    (async () => {
      try {
        setLoading(true);
        const recs = await auditRecommendationService.getAllRecommendations();
        setAllRecs(Array.isArray(recs) ? recs : []);
      } catch {
        showToast({ type: 'error', message: 'Failed to load implementation status matrix' });
      } finally {
        setLoading(false);
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const byDept = useMemo(() => buildDeptStats(allRecs), [allRecs]);
  const overall = useMemo(() => buildOverallFromList(allRecs), [allRecs]);
  const allDeptsSorted = useMemo(
    () => Object.entries(byDept).sort((a, b) => b[1].total - a[1].total),
    [byDept],
  );
  const mTotalPages = Math.max(1, Math.ceil(allDeptsSorted.length / MATRIX_PAGE_SIZE));
  const pagedDepts  = allDeptsSorted.slice((matrixPage - 1) * MATRIX_PAGE_SIZE, matrixPage * MATRIX_PAGE_SIZE);

  useEffect(() => {
    if (matrixPage > mTotalPages) setMatrixPage(1);
  }, [matrixPage, mTotalPages]);

  /* View all recommendations for the clicked department. */
  const handleDepartmentClick = (departmentId) => {
    selectDept(departmentId);
    navigate(`/reports?status=ALL&department=${encodeURIComponent(departmentId)}`);
  };

  return (
    <Navbar activePage="reports">
      <div className="jh-page action-page">

        <header className="jh-page-header">
          <div className="jh-header-left">
            <img src="/Logo.jpeg" alt="RRA" className="jh-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="jh-page-title">Action</h1>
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
            <p>Loading implementation status matrix…</p>
          </div>
        ) : (
          <>
            {allDeptsSorted.length === 0 ? (
              <p className="jh-no-data">No recommendation data yet.</p>
            ) : (
              <div className="jh-overview-matrix">
                <div className="jh-table-card">
                  <div className="jh-chart-head">
                    <div>
                      <h3 className="jh-chart-title">Implementation Status Matrix</h3>
                      <p className="jh-chart-sub">Detailed breakdown by department</p>
                    </div>
                    {selectedDept && (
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
                    )}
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
                            onClick={() => handleDepartmentClick(dept)}
                            title={isActiveDept ? `${dept} — selected report context` : `Click to view ${dept} recommendations`}
                            style={{
                              cursor: 'pointer',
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
                          onClick={() => clearDept()}
                          title={selectedDept ? 'Clear context — All Departments' : undefined}
                          style={selectedDept ? { cursor: 'pointer' } : undefined}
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

export default Action;
