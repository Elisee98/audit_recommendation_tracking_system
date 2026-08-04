import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserDepartment, getUserRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import '../styles/statusBadges.css';
import './DepartmentEvidencePage.css';

// ── Audit monitoring buckets / colour matrix (Green/Yellow/Red/Purple/Blue/Grey) ──
const CLOSED_STATUSES = new Set(['FULLY_IMPLEMENTED', 'NOT_APPLICABLE', 'BEYOND_RRA_MANAGEMENT_CONTROL']);

const STATUS_META = {
  FULLY_IMPLEMENTED: { label: 'Fully implemented', className: 'am-badge-green' },
  PARTIALLY_IMPLEMENTED: { label: 'Partially implemented', className: 'am-badge-yellow' },
  IN_PROGRESS: { label: 'In progress', className: 'am-badge-yellow' },
  NOT_IMPLEMENTED: { label: 'Not implemented', className: 'am-badge-red' },
  BEYOND_RRA_MANAGEMENT_CONTROL: { label: 'Beyond RRA control', className: 'am-badge-purple' },
  NOT_APPLICABLE: { label: 'Not applicable', className: 'am-badge-blue' },
  PENDING: { label: 'Pending review', className: 'am-badge-grey' },
};

const STAGE_LABELS = {
  DRAFT: 'Draft',
  PENDING_DISPATCH: 'Awaiting dispatch',
  ASSIGNED_TO_FOCAL_PERSON: 'Open — awaiting evidence',
  RETURNED_BY_AUDITOR: 'Returned — awaiting resubmit',
  RETURNED_TO_FOCAL_PERSON: 'Returned — awaiting resubmit',
  RETURNED_BY_DIRECTOR: 'Returned — awaiting resubmit',
  SUBMITTED_FOR_VALIDATION: 'In validation',
  AUDITOR_VALIDATED: 'In validation',
  RETURNED_TO_AUDITOR: 'Back at auditor',
  PROPOSED_TO_DIRECTOR: 'At director',
  VALIDATED_BY_DIRECTOR: 'Closed (final)',
  ASSIGNED_TO_STAFF: 'With implementing staff',
};

const LEGEND = [
  { key: 'FULLY_IMPLEMENTED', label: 'Fully implemented', className: 'am-badge-green' },
  { key: 'PARTIALLY_IMPLEMENTED', label: 'Partially implemented', className: 'am-badge-yellow' },
  { key: 'NOT_IMPLEMENTED', label: 'Not implemented', className: 'am-badge-red' },
  { key: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA control', className: 'am-badge-purple' },
  { key: 'NOT_APPLICABLE', label: 'Not applicable', className: 'am-badge-blue' },
  { key: 'PENDING', label: 'Pending review', className: 'am-badge-grey' },
];

// Status shown in the matrix: the validation verdict when one exists, otherwise the
// implementation status recorded on the recommendation, otherwise "pending".
const resolveStatus = (r) => r.validationStatus || r.implementationStatus || 'PENDING';

// Submission for validation / Open (after dispatch) / Closed.
const bucketOf = (r) => {
  if (CLOSED_STATUSES.has(resolveStatus(r))) return 'closed';
  if (r.workflowStatus === 'SUBMITTED_FOR_VALIDATION'
    || r.workflowStatus === 'AUDITOR_VALIDATED'
    || r.workflowStatus === 'RETURNED_BY_DIRECTOR'
    || r.workflowStatus === 'RETURNED_TO_AUDITOR') return 'validation';
  return 'open';
};

const BUCKETS = [
  { key: 'all', label: 'All recommendations' },
  { key: 'validation', label: 'Submission for validation', short: 'In validation' },
  { key: 'open', label: 'Open (after dispatch)', short: 'Open' },
  { key: 'closed', label: 'Closed', short: 'Closed' },
];

// Second row of filter tiles — by implementation/validation status.
const STATUS_FILTERS = [
  { key: 'FULLY_IMPLEMENTED', label: 'Fully implemented' },
  { key: 'PARTIALLY_IMPLEMENTED', label: 'Partially implemented' },
  { key: 'NOT_IMPLEMENTED', label: 'Not implemented' },
  { key: 'NOT_APPLICABLE', label: 'Not applicable' },
  { key: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA control' },
];

const DepartmentMonitoring = () => {
  const navigate = useNavigate();
  const userDepartment = getUserDepartment() || '';
  const userRole = getUserRole();
  const [userEmail, setUserEmail] = useState('');
  const [recs, setRecs] = useState([]);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [bucket, setBucket] = useState('all');
  const [statusFilter, setStatusFilter] = useState('ALL');

  useEffect(() => {
    setUserEmail(localStorage.getItem('userEmail') || '');
  }, []);

  const fetchDeptRecs = async () => {
    if (!userDepartment) return;
    setLoadingRecs(true);
    try {
      const all = await auditRecommendationService.getAllRecommendations();
      setRecs((all || []).filter((r) => r.responsibleDepartment === userDepartment));
    } catch (e) {
      setRecs([]);
    } finally {
      setLoadingRecs(false);
    }
  };

  useEffect(() => {
    fetchDeptRecs();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [userDepartment]);

  const counts = useMemo(() => {
    const c = { validation: 0, open: 0, closed: 0 };
    (recs || []).forEach((r) => {
      c[bucketOf(r)] += 1;
    });
    return c;
  }, [recs]);

  const statusCounts = useMemo(() => {
    const c = {};
    STATUS_FILTERS.forEach((f) => { c[f.key] = 0; });
    (recs || []).forEach((r) => {
      const k = resolveStatus(r);
      if (c[k] !== undefined) c[k] += 1;
    });
    return c;
  }, [recs]);

  const visibleRecs = useMemo(() => {
    let list = bucket === 'all' ? recs : recs.filter((r) => bucketOf(r) === bucket);
    if (statusFilter !== 'ALL') list = list.filter((r) => resolveStatus(r) === statusFilter);
    return [...list].sort((a, b) => (b.id || 0) - (a.id || 0));
  }, [recs, bucket, statusFilter]);

  return (
    <Navbar activePage="department-monitoring">
      <header className="dep-ev-compact-header">
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
          <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
          <div className="dep-ev-compact-header-title">
            <h1>Audit Monitoring</h1>
            <p>{userDepartment || 'Your department'} — {userRole}</p>
          </div>
        </div>
        <NotificationBell userEmail={userEmail} />
      </header>

      <main className="dep-evidence-main">
        {!userDepartment && (
          <div className="dep-evidence-banner dep-evidence-banner-error">
            Your account has no department assigned. Contact an administrator.
          </div>
        )}

        {loadingRecs && (
          <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>
            Loading the recommendations for your department…
          </p>
        )}

        {!loadingRecs && recs.length === 0 && (
          <section className="dep-evidence-intro" style={{ textAlign: 'center' }}>
            <h2>No recommendations for your department yet</h2>
            <p className="dep-evidence-hint">
              Once Internal Audit dispatches a recommendation to <strong>{userDepartment}</strong>, it will appear here.
            </p>
            <button type="button" className="dep-evidence-btn-secondary" onClick={() => navigate('/reports')}>
              View recommendations in Reports
            </button>
          </section>
        )}

        {!loadingRecs && recs.length > 0 && (
          <>
            {/* Row 1 — lifecycle buckets */}
            <div className="am-tiles">
              {BUCKETS.filter((b) => b.key !== 'all').map((b) => (
                <button
                  key={b.key}
                  type="button"
                  className={`am-tile${bucket === b.key ? ' active' : ''}`}
                  onClick={() => setBucket(bucket === b.key ? 'all' : b.key)}
                >
                  <span className="am-tile-label">{b.short}</span>
                  <span className="am-tile-count">{counts[b.key]}</span>
                  <span className="am-tile-hint">{b.label}</span>
                </button>
              ))}
              <button
                type="button"
                className={`am-tile${bucket === 'all' ? ' active' : ''}`}
                onClick={() => setBucket('all')}
              >
                <span className="am-tile-label">All</span>
                <span className="am-tile-count">{recs.length}</span>
                <span className="am-tile-hint">Everything assigned to your department</span>
              </button>
            </div>

            {/* Row 2 — implementation/validation status filters */}
            <div className="am-tiles am-tiles-secondary">
              <button
                type="button"
                className={`am-tile${statusFilter === 'ALL' ? ' active' : ''}`}
                onClick={() => setStatusFilter('ALL')}
              >
                <span className="am-tile-label">All statuses</span>
                <span className="am-tile-count">{recs.length}</span>
                <span className="am-tile-hint">No status filter</span>
              </button>
              {STATUS_FILTERS.map((f) => (
                <button
                  key={f.key}
                  type="button"
                  className={`am-tile${statusFilter === f.key ? ' active' : ''}`}
                  onClick={() => setStatusFilter(statusFilter === f.key ? 'ALL' : f.key)}
                >
                  <span className="am-tile-label">{f.label}</span>
                  <span className="am-tile-count">{statusCounts[f.key] || 0}</span>
                  <span className="am-tile-hint">Filter by status</span>
                </button>
              ))}
            </div>

            {/* Colour matrix legend */}
            <div className="am-legend">
              {LEGEND.map((l) => (
                <span key={l.key} className="am-legend-item">
                  <span className={`am-legend-dot ${l.className}`} />
                  {l.label}
                </span>
              ))}
            </div>

            {/* Status table */}
            <div className="am-table-wrap">
              <table className="am-table">
                <thead>
                  <tr>
                    <th>Rec #</th>
                    <th>Finding</th>
                    <th>Stage</th>
                    <th>Status</th>
                    <th>Deadline</th>
                    <th style={{ textAlign: 'right' }}>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {visibleRecs.map((r) => {
                    const statusKey = resolveStatus(r);
                    const meta = STATUS_META[statusKey] || STATUS_META.PENDING;
                    const isReturned = r.workflowStatus === 'RETURNED_BY_AUDITOR'
                      || r.workflowStatus === 'RETURNED_TO_FOCAL_PERSON'
                      || r.workflowStatus === 'RETURNED_BY_DIRECTOR';
                    return (
                      <tr key={r.id}>
                        <td>
                          <span style={{ fontWeight: 700, color: 'var(--color-heading)', whiteSpace: 'nowrap' }}>{r.recommendationNumber}</span>
                        </td>
                        <td style={{ maxWidth: '280px' }}>
                          <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={r.findingTitle || ''}>
                            {r.findingTitle || '—'}
                          </div>
                        </td>
                        <td>
                          <span className="am-stage-pill">{STAGE_LABELS[r.workflowStatus] || (r.workflowStatus || '').replace(/_/g, ' ')}</span>
                          {(r.workflowStatus === 'SUBMITTED_FOR_VALIDATION' || r.workflowStatus === 'AUDITOR_VALIDATED') && (
                            <div className="am-stage-note">Awaiting validation by auditor and director</div>
                          )}
                          {r.workflowStatus === 'RETURNED_BY_DIRECTOR' && (
                            <div className="am-stage-note">Returned by the director — resubmit to continue</div>
                          )}
                          {isReturned && r.auditorReturnComment && (
                            <div className="am-return-reason" title={r.auditorReturnComment}>
                              Reason: {r.auditorReturnComment}
                            </div>
                          )}
                        </td>
                        <td>
                          <span className={`am-badge ${meta.className}`}>{meta.label}</span>
                        </td>
                        <td style={{ whiteSpace: 'nowrap', color: 'var(--color-text-secondary)' }}>
                          {r.initialDeadline ? new Date(r.initialDeadline).toLocaleDateString() : '—'}
                        </td>
                        <td style={{ textAlign: 'right', whiteSpace: 'nowrap' }}>
                          <button className="am-btn am-btn-view" onClick={() => navigate(`/recommendations/${r.id}`)}>
                            View
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              {visibleRecs.length === 0 && (
                <div className="am-table-empty">
                  No recommendations in this category right now.
                </div>
              )}
            </div>
          </>
        )}
      </main>

      <footer className="dep-evidence-footer">
        <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
      </footer>
    </Navbar>
  );
};

export default DepartmentMonitoring;
