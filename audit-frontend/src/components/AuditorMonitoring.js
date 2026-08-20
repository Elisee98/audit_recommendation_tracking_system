import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { auditRecommendationService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserRole, getUserEmail, trackForRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import '../styles/statusBadges.css';
import './AuditorMonitoring.css';

// ── Auditor monitoring buckets ──
const SUBMISSION_WORKFLOW = new Set(['DRAFT', 'PENDING_DISPATCH']);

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
  DRAFT: 'New — being authored',
  PENDING_DISPATCH: 'Pending — not yet dispatched',
  ASSIGNED_TO_FOCAL_PERSON: 'Open — awaiting evidence',
  RETURNED_BY_AUDITOR: 'Returned — awaiting resubmit',
  RETURNED_TO_FOCAL_PERSON: 'Returned — awaiting resubmit',
  SUBMITTED_FOR_VALIDATION: 'In validation',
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

const isQmsRec = (rec) => (rec.recommendationType || '').toUpperCase().startsWith('QMS');

const bucketOf = (r) => {
  if (r.workflowStatus === 'VALIDATED_BY_DIRECTOR') return 'closed';
  if (SUBMISSION_WORKFLOW.has(r.workflowStatus)) return 'submission';
  return 'open';
};

const BUCKETS = [
  { key: 'all', label: 'All recommendations', short: 'All' },
  { key: 'submission', label: 'Under submission (drafts + pending dispatch)', short: 'Under submission' },
  { key: 'open', label: 'Open audit recommendations', short: 'Open' },
  { key: 'closed', label: 'Closed audit recommendations', short: 'Closed' },
];

const TRACKS = [
  { key: 'all', label: 'All tracks' },
  { key: 'AUDIT', label: 'Internal Audit' },
  { key: 'QMS', label: 'QMS' },
];

const AuditorMonitoring = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const viewParam = searchParams.get('view');

  const userRole = getUserRole();
  const userEmail = getUserEmail();
  const [userEmailState, setUserEmailState] = useState('');

  const [recs, setRecs] = useState([]);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [track, setTrack] = useState(() => trackForRole(userRole) || 'all');
  const [bucket, setBucket] = useState('submission');
  const [kebabOpen, setKebabOpen] = useState(false);

  useEffect(() => {
    setUserEmailState(userEmail || '');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (viewParam === 'submission' || viewParam === 'open' || viewParam === 'closed') {
      setBucket(viewParam);
    }
  }, [viewParam]);

  const fetchRecs = async () => {
    setLoadingRecs(true);
    try {
      const all = await auditRecommendationService.getAllRecommendations();
      setRecs(all || []);
    } catch (e) {
      setRecs([]);
    } finally {
      setLoadingRecs(false);
    }
  };

  useEffect(() => {
    fetchRecs();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const switchView = (key) => {
    setBucket(key);
    setKebabOpen(false);
    setSearchParams(key === 'submission' || key === 'open' || key === 'closed' ? { view: key } : {});
  };

  const trackFiltered = useMemo(() => {
    if (track === 'all') return recs;
    return recs.filter((r) => (track === 'QMS' ? isQmsRec(r) : !isQmsRec(r)));
  }, [recs, track]);

  const counts = useMemo(() => {
    const c = { submission: 0, open: 0, closed: 0 };
    trackFiltered.forEach((r) => {
      c[bucketOf(r)] += 1;
    });
    return c;
  }, [trackFiltered]);

  const visibleRecs = useMemo(() => {
    const list = bucket === 'all' ? trackFiltered : trackFiltered.filter((r) => bucketOf(r) === bucket);
    return [...list].sort((a, b) => (b.id || 0) - (a.id || 0));
  }, [trackFiltered, bucket]);

  return (
    <Navbar activePage="auditor-monitoring">
      <header className="am-header">
        <div className="am-header-inner">
          <div>
            <h1>Audit Monitoring</h1>
            <p>Internal Audit — {userRole ? userRole.replace(/_/g, ' ') : ''}</p>
          </div>
          <div className="am-header-right">
            <div className="am-kebab">
              <button
                type="button"
                className={`am-kebab-btn${kebabOpen ? ' open' : ''}`}
                onClick={() => setKebabOpen((v) => !v)}
                aria-label="Monitoring views"
                title="Go to a monitoring view"
              >
                <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor">
                  <circle cx="5" cy="12" r="1.7" /><circle cx="12" cy="12" r="1.7" /><circle cx="19" cy="12" r="1.7" />
                </svg>
              </button>
              {kebabOpen && (
                <>
                  <div className="am-kebab-backdrop" onClick={() => setKebabOpen(false)} />
                  <div className="am-kebab-menu">
                    <div className="am-kebab-heading">Go to</div>
                    <button
                      type="button"
                      className={`am-kebab-item${bucket === 'submission' ? ' active' : ''}`}
                      onClick={() => switchView('submission')}
                    >
                      Under submission
                    </button>
                    <button
                      type="button"
                      className={`am-kebab-item${bucket === 'open' ? ' active' : ''}`}
                      onClick={() => switchView('open')}
                    >
                      Open audit recommendations
                    </button>
                    <button
                      type="button"
                      className={`am-kebab-item${bucket === 'closed' ? ' active' : ''}`}
                      onClick={() => switchView('closed')}
                    >
                      Closed audit recommendations
                    </button>
                  </div>
                </>
              )}
            </div>
            <NotificationBell userEmail={userEmailState} />
          </div>
        </div>
      </header>

      <main className="am-main">
        {loadingRecs && (
          <p className="am-hint">Loading recommendations…</p>
        )}

        {!loadingRecs && recs.length === 0 && (
          <section className="am-empty">
            <h2>No recommendations found</h2>
            <p>There are no recommendations in the system yet.</p>
          </section>
        )}

        {!loadingRecs && recs.length > 0 && (
          <>
            {/* Track chips */}
            <div className="am-track-chips">
              {TRACKS.map((t) => (
                <button
                  key={t.key}
                  type="button"
                  className={`am-track-chip${track === t.key ? ' active' : ''}`}
                  onClick={() => setTrack(t.key)}
                >
                  {t.label}
                </button>
              ))}
            </div>

            {/* Summary tiles */}
            <div className="am-tiles">
              {BUCKETS.map((b) => (
                <button
                  key={b.key}
                  type="button"
                  className={`am-tile${bucket === b.key ? ' active' : ''}`}
                  onClick={() => switchView(b.key)}
                >
                  <span className="am-tile-label">{b.short}</span>
                  <span className="am-tile-count">{b.key === 'all' ? trackFiltered.length : counts[b.key]}</span>
                  <span className="am-tile-hint">{b.label}</span>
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
                    <th>Department</th>
                    <th>Stage</th>
                    <th>Status</th>
                    <th>Deadline</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {visibleRecs.map((r) => {
                    const statusKey = resolveStatus(r);
                    const meta = STATUS_META[statusKey] || STATUS_META.PENDING;
                    const isReturned = r.workflowStatus === 'RETURNED_BY_AUDITOR' || r.workflowStatus === 'RETURNED_TO_FOCAL_PERSON';
                    return (
                      <tr key={r.id}>
                        <td>
                          <span style={{ fontWeight: 700, color: 'var(--color-heading)' }}>{r.recommendationNumber}</span>
                        </td>
                        <td className="am-cell-finding" title={r.findingTitle || ''}>
                          {r.findingTitle || '—'}
                        </td>
                        <td className="am-cell-dept">
                          <span style={{ color: 'var(--color-text-secondary)' }}>{r.responsibleDepartment || '—'}</span>
                        </td>
                        <td>
                          <span className="am-stage-pill">{STAGE_LABELS[r.workflowStatus] || (r.workflowStatus || '').replace(/_/g, ' ')}</span>
                          {isReturned && r.auditorReturnComment && (
                            <div className="am-return-reason" title={r.auditorReturnComment}>
                              Reason: {r.auditorReturnComment}
                            </div>
                          )}
                        </td>
                        <td>
                          <span className={`am-badge ${meta.className}`}>{meta.label}</span>
                        </td>
                        <td style={{ color: 'var(--color-text-secondary)' }}>
                          {r.initialDeadline ? new Date(r.initialDeadline).toLocaleDateString() : '—'}
                        </td>
                        <td className="am-action-cell">
                            <button className="am-btn am-btn-view" onClick={() => navigate(`/recommendations/${r.id}`)}>
                              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                              View
                            </button>
                            {r.workflowStatus === 'DRAFT' && (
                              <button className="am-btn am-btn-primary" onClick={() => navigate(`/audit-entry/${r.id}`)}>
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                                Continue draft
                              </button>
                            )}
                            {r.workflowStatus === 'SUBMITTED_FOR_VALIDATION' && (
                              <button className="am-btn am-btn-primary" onClick={() => navigate('/audit/validation')}>
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                                Validate
                              </button>
                            )}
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

      <footer className="am-footer">
        <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
      </footer>
    </Navbar>
  );
};

export default AuditorMonitoring;
