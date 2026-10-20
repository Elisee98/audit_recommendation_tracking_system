


import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { auditRecommendationService, departmentResponseService } from '../services/api';
import EvidenceUpload from './EvidenceUpload';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import ReassignModal from './ReassignModal';
import { isAuditor, getUserRole, trackForRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import ActionMenu from './ActionMenu';
import { actionIcons } from './actionIcons';
import { IMPL_OPTIONS, implLabel, implOption } from '../utils/implementationStatus';
import './DirectorReview.css';

const isQmsRec = (rec) => {
  const t = (rec.recommendationType || '').toUpperCase();
  return t.startsWith('QMS');
};

function valPageBtn(disabled, active = false) {
  return {
    padding: '0.35rem 0.65rem', borderRadius: '6px', fontSize: '0.82rem', cursor: disabled ? 'default' : 'pointer',
    border: `1px solid ${active ? 'var(--color-primary)' : 'var(--color-border)'}`,
    background: active ? 'var(--color-primary)' : disabled ? 'var(--color-surface-alt)' : 'var(--color-surface)',
    color: active ? '#fff' : disabled ? 'var(--color-text-muted)' : 'var(--color-text)',
    fontWeight: active ? 700 : 400,
  };
}

// Implementation-status vocabulary is shared with the department's own
// assessment picker so both statements stay comparable.
// Returning evidence is an explicit auditor decision, not an automatic result of a verdict.
const NEEDS_MORE_EVIDENCE = new Set();

const HISTORY_STATUSES = new Set([
  'PROPOSED_TO_DIRECTOR',
  'RETURNED_TO_AUDITOR',
  'VALIDATED_BY_DIRECTOR',
  'RETURNED_BY_AUDITOR',
]);

const STATUS_LABEL = {
  PROPOSED_TO_DIRECTOR:   { label: 'Sent to Director',      color: 'var(--info)',    bg: 'var(--info-bg)'    },
  VALIDATED_BY_DIRECTOR:  { label: 'Validated by Director', color: 'var(--success)', bg: 'var(--success-bg)' },
  RETURNED_TO_AUDITOR:    { label: 'Returned by Director',  color: 'var(--warning)', bg: 'var(--warning-bg)' },
  RETURNED_BY_AUDITOR:    { label: 'Returned to Dept',      color: 'var(--danger)',  bg: 'var(--danger-bg)'  },
};

const AuditorValidation = () => {
const navigate = useNavigate();
const [searchParams] = useSearchParams();
const preselectId = searchParams.get('id');
const [recs, setRecs] = useState([]);
  const [historyRecs, setHistoryRecs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState(null);
  const [response, setResponse] = useState(null);
  const [responseLoading, setResponseLoading] = useState(false);
  const [implStatus, setImplStatus] = useState('');
  const [comment, setComment] = useState('');
  const [returnReason, setReturnReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [userEmail, setUserEmail] = useState('');
  const [userRole, setUserRole] = useState(null);
  const { toasts, showToast, removeToast } = useToast();
  const [showReassignForm, setShowReassignForm] = useState(false);
  const [reassignDepartment, setReassignDepartment] = useState('');
  const [reassignReason, setReassignReason] = useState('');
  const [reassignRec, setReassignRec] = useState(null);

  // Pending queue
  const [valPage, setValPage] = useState(1);
  const VAL_PAGE_SIZE = 5;
  const [sortField, setSortField] = useState('id');
  const [sortDir, setSortDir] = useState('desc');

  // History tab
  const [activeTab, setActiveTab] = useState('pending');
  const [histPage, setHistPage] = useState(1);
  const HIST_PAGE_SIZE = 5;
  const [histSortField, setHistSortField] = useState('id');
  const [histSortDir, setHistSortDir] = useState('desc');
  const [histSearch, setHistSearch] = useState('');

  const handleSort = (field) => {
    setSortDir(d => sortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'desc');
    setSortField(field);
    setValPage(1);
  };

  const handleHistSort = (field) => {
    setHistSortDir(d => histSortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'desc');
    setHistSortField(field);
    setHistPage(1);
  };

  const SortIcon = ({ field, current, dir }) => {
    if (current !== field) return <span style={{ marginLeft: 4, opacity: 0.4, fontSize: '0.75rem' }}>↕</span>;
    return <span style={{ marginLeft: 4, color: 'var(--color-primary)', fontSize: '0.75rem' }}>{dir === 'asc' ? '↑' : '↓'}</span>;
  };

  const sortedRecs = useMemo(() => {
    const dir = sortDir === 'asc' ? 1 : -1;
    return [...recs].sort((a, b) => {
      switch (sortField) {
        case 'findingTitle': return dir * (a.findingTitle || '').localeCompare(b.findingTitle || '');
        case 'recommendationType': return dir * (a.recommendationType || '').localeCompare(b.recommendationType || '');
        case 'responsibleDepartment': return dir * (a.responsibleDepartment || '').localeCompare(b.responsibleDepartment || '');
        case 'deadline': return dir * ((a.deadline || '') < (b.deadline || '') ? -1 : (a.deadline || '') > (b.deadline || '') ? 1 : 0);
        default: return dir * ((a.id || 0) - (b.id || 0));
      }
    });
  }, [recs, sortField, sortDir]);

  const filteredHistory = useMemo(() => {
    const q = histSearch.toLowerCase();
    if (!q) return historyRecs;
    return historyRecs.filter(r =>
        (r.findingTitle || '').toLowerCase().includes(q) ||
        (r.responsibleDepartment || '').toLowerCase().includes(q) ||
        (r.recommendationNumber || '').toLowerCase().includes(q)
    );
  }, [historyRecs, histSearch]);

  const sortedHistory = useMemo(() => {
    const dir = histSortDir === 'asc' ? 1 : -1;
    return [...filteredHistory].sort((a, b) => {
      switch (histSortField) {
        case 'findingTitle': return dir * (a.findingTitle || '').localeCompare(b.findingTitle || '');
        case 'responsibleDepartment': return dir * (a.responsibleDepartment || '').localeCompare(b.responsibleDepartment || '');
        case 'workflowStatus': return dir * (a.workflowStatus || '').localeCompare(b.workflowStatus || '');
        case 'deadline': return dir * ((a.deadline || '') < (b.deadline || '') ? -1 : (a.deadline || '') > (b.deadline || '') ? 1 : 0);
        default: return dir * ((a.id || 0) - (b.id || 0));
      }
    });
  }, [filteredHistory, histSortField, histSortDir]);

  useEffect(() => {
    const role = getUserRole();
    setUserRole(role);
    setUserEmail(localStorage.getItem('userEmail') || '');
    if (!role || !isAuditor(role)) {
      navigate('/home');
      return;
    }
    fetchRecs();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Deep link from the "submitted for validation" bell notification.
  // ?id=<recommendationId> opens that item straight away, so the auditor lands
  // on the department response and its evidence instead of an empty queue.
  // Keyed on the loaded list so it fires once the recommendations arrive.
  useEffect(() => {
    if (!preselectId || selected || !Array.isArray(recs) || recs.length === 0) return;
    const match = recs.find((r) => String(r.id) === String(preselectId));
    if (match) openRec(match);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [preselectId, recs]);

  const fetchRecs = async () => {
    try {
      setLoading(true);
      setError('');
      const role = getUserRole();
      const qmsTrack = trackForRole(role) === 'QMS';
      const data = await auditRecommendationService.getAllRecommendations();
      const trackMatch = (r) => qmsTrack ? isQmsRec(r) : !isQmsRec(r);
      const pending = (data || [])
          .filter((r) =>
                  trackMatch(r) && (
                      r.workflowStatus === 'SUBMITTED_FOR_VALIDATION' ||
                      r.workflowStatus === 'AUDITOR_VALIDATED' ||
                      (r.workflowStatus === 'RETURNED_TO_AUDITOR' && r.dispatchedAt != null)
                  )
          )
          .sort((a, b) => (b.id || 0) - (a.id || 0));
      const history = (data || [])
          .filter((r) =>
              trackMatch(r) &&
              HISTORY_STATUSES.has(r.workflowStatus) &&
              r.workflowStatus !== 'RETURNED_TO_AUDITOR'
          )
          .sort((a, b) => (b.id || 0) - (a.id || 0));
      setRecs(pending);
      setHistoryRecs(history);
      setValPage(1);
      setHistPage(1);
    } catch (e) {
      setError(e.message || 'Failed to load recommendations');
    } finally {
      setLoading(false);
    }
  };

  const openRec = async (rec) => {
    setSelected(rec);
    setImplStatus(rec.implementationStatus && rec.implementationStatus !== 'PENDING' ? rec.implementationStatus : '');
    setComment('');
    setReturnReason('');
    setShowReassignForm(false);
    setReassignDepartment('');
    setReassignReason('');
    setResponse(null);
    setResponseLoading(true);
    try {
      const r = await departmentResponseService.getByRecommendation(rec.id);
      setResponse(r);
    } catch {
      setResponse(null);
    } finally {
      setResponseLoading(false);
    }
  };

  // Approve & send to director
  const submitApprove = async () => {
    if (!response?.id) {
      showToast({ type: 'error', message: 'No department response found', subMessage: 'The department has not submitted a response yet.' });
      return;
    }
    if (!implStatus) {
      showToast({ type: 'warning', message: 'Select an implementation status', subMessage: 'Choose your assessment before approving.' });
      return;
    }
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Assessment comment required', subMessage: 'Add a comment explaining your approval for the director.' });
      return;
    }
    try {
      setSubmitting(true);
      await departmentResponseService.validate(response.id, true, implStatus, comment);
      const needsEvidence = NEEDS_MORE_EVIDENCE.has(implStatus);
      showToast({
        type: 'success',
        message: needsEvidence ? 'Returned to department for more evidence' : 'Validation recorded',
        subMessage: needsEvidence
            ? 'The evidence was sent back so the department can add more and resubmit — it will be re-validated after resubmission.'
            : 'Your verdict was recorded. The responsible director will now give the final validation (director wins).',
      });
      setSelected(null);
      fetchRecs();
    } catch (e) {
      showToast({ type: 'error', message: 'Validation failed', subMessage: e.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  // Return to department with a reason
  const handleReturn = async () => {
    if (!response?.id) {
      showToast({ type: 'error', message: 'No department response found', subMessage: 'The department has not submitted a response yet.' });
      return;
    }
    if (!returnReason.trim()) {
      showToast({ type: 'warning', message: 'Return reason required', subMessage: 'Explain what the department needs to fix before resubmitting.' });
      return;
    }
    try {
      setSubmitting(true);
      await departmentResponseService.validate(response.id, false, implStatus || '', returnReason);
      showToast({ type: 'success', message: 'Returned to department', subMessage: 'The department can revise and resubmit.' });
      setSelected(null);
      fetchRecs();
    } catch (e) {
      showToast({ type: 'error', message: 'Validation failed', subMessage: e.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const rePropose = async () => {
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Comment required', subMessage: 'Add a note explaining the re-submission.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.updateWorkflowStatus(selected.id, {
        workflowStatus: 'PROPOSED_TO_DIRECTOR',
        comment,
        validationAuditor: userEmail,
      }, userEmail);
      showToast({ type: 'success', message: 'Re-submitted to Director', subMessage: 'The director will give final validation.' });
      setSelected(null);
      fetchRecs();
    } catch (e) {
      showToast({ type: 'error', message: 'Failed to re-submit', subMessage: e.message });
    } finally {
      setSubmitting(false);
    }
  };

  const returnToDeptFromReturn = async () => {
    if (!returnReason.trim()) {
      showToast({ type: 'warning', message: 'Return reason required', subMessage: 'Explain what the department needs to fix.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.updateWorkflowStatus(selected.id, {
        workflowStatus: 'RETURNED_BY_AUDITOR',
        comment: returnReason,
      });
      showToast({ type: 'success', message: 'Returned to Department', subMessage: 'The department can revise and resubmit their evidence.' });
      setSelected(null);
      fetchRecs();
    } catch (e) {
      showToast({ type: 'error', message: 'Failed to return to department', subMessage: e.message });
    } finally {
      setSubmitting(false);
    }
  };

  const handleReassign = async () => {
    const target = reassignRec || selected;
    if (!target) return;
    if (!reassignDepartment) {
      showToast({ type: 'warning', message: 'Department required', subMessage: 'Please choose a target department for the reassignment.' });
      return;
    }
    if (reassignDepartment === target.responsibleDepartment) {
      showToast({ type: 'warning', message: 'Same department', subMessage: 'Choose a department different from the current one.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.reassignRecommendation(target.id, reassignDepartment, reassignReason);
      showToast({ type: 'success', message: 'Reassigned', subMessage: `${target.recommendationNumber} was cloned to ${reassignDepartment}. The new department can now respond.` });
      setSelected(null);
      setReassignRec(null);
      setReassignDepartment('');
      setReassignReason('');
      fetchRecs();
    } catch (e) {
      showToast({ type: 'error', message: 'Reassignment failed', subMessage: e.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const openReassignDialog = (rec) => {
    setReassignRec(rec);
    setReassignDepartment('');
    setReassignReason('');
  };

  const closeReassignDialog = () => {
    if (submitting) return;
    setReassignRec(null);
    setReassignDepartment('');
    setReassignReason('');
  };

  const isReturnedByDirector = selected?.workflowStatus === 'RETURNED_TO_AUDITOR' && selected?.dispatchedAt != null;
  const needsEvidence = NEEDS_MORE_EVIDENCE.has(implStatus);

  const trackLabel = trackForRole(userRole) === 'QMS' ? 'QMS' : 'Internal Audit';

  const recDepartments = [...new Set([...recs, ...historyRecs].map((r) => r.responsibleDepartment).filter(Boolean))].sort();

  if (!userRole) {
    return <div className="director-review-container"><div className="director-loading">Loading...</div></div>;
  }

  // ── Detail view ──────────────────────────────────────────────────────────────
  if (selected) {
    return (
        <div className="director-review-container">
          <Toast toasts={toasts} remove={removeToast} />
          <header className="director-header">
            <div className="header-content">
              <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
              <div className="header-title">
                <h1>Auditor Validation</h1>
                <p>Rwanda Revenue Authority — {trackLabel} Auditor</p>
              </div>
              <div style={{ display: 'flex', gap: '1rem', alignItems: 'center' }}>
                <NotificationBell userEmail={userEmail} />
                <button className="btn-back" onClick={() => setSelected(null)}>← Back to Queue</button>
              </div>
            </div>
          </header>

          <main className="director-main">
            {isReturnedByDirector && (
                <section style={{ background: 'var(--warning-bg)', border: '1px solid var(--warning-border)', borderLeft: '4px solid var(--warning)', borderRadius: '10px', padding: '1rem 1.25rem', marginBottom: '1.25rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginBottom: '0.4rem' }}>
                    <span style={{ fontSize: '1.1rem' }}>⚠</span>
                    <strong style={{ color: 'var(--warning-ink)', fontSize: '0.95rem' }}>Returned by Director — Re-validation Required</strong>
                  </div>
                  <p style={{ color: 'var(--warning-ink)', margin: 0, fontSize: '0.88rem' }}>
                    The director has reviewed and returned this recommendation. Please re-assess the evidence and re-submit to the director.
                  </p>
                  {selected.directorComment && (
                      <div style={{ marginTop: '0.75rem', padding: '0.7rem 1rem', background: 'var(--color-surface)', borderRadius: '7px', borderLeft: '3px solid var(--warning)' }}>
                        <span style={{ fontSize: '0.72rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.05em', color: 'var(--warning-ink)' }}>Director's Comment</span>
                        <p style={{ margin: '0.3rem 0 0', color: 'var(--color-text)', fontSize: '0.88rem' }}>{selected.directorComment}</p>
                      </div>
                  )}
                </section>
            )}

            <section className="director-section">
              <h2>Finding</h2>
              <div className="info-grid">
                <div className="info-item"><label>Recommendation No.:</label><span>{selected.recommendationNumber}</span></div>
                <div className="info-item"><label>Type:</label><span>{selected.recommendationType}</span></div>
                <div className="info-item"><label>Department:</label><span>{selected.responsibleDepartment}</span></div>
                <div className="info-item"><label>Deadline:</label><span>{selected.deadline ? new Date(selected.deadline).toLocaleDateString() : 'N/A'}</span></div>
              </div>
              <div className="info-item full-width" style={{ marginTop: '1rem' }}><label>Finding Title:</label><p>{selected.findingTitle}</p></div>
              <div className="info-item full-width" style={{ marginTop: '1rem' }}><label>Recommendation:</label><p>{selected.recommendation}</p></div>
            </section>

            <section className="director-section">
              <h2>Department Response</h2>
              {responseLoading ? (
                  <p style={{ color: 'var(--color-text-muted)' }}>Loading department response…</p>
              ) : response ? (
                  <div className="info-grid">
                    <div className="info-item full-width">
                      <label>Department Implementation Assessment:</label>
                      <p>
                        <span style={{ color: (implOption(response.departmentClaimedStatus) || {}).color || 'var(--color-text-muted)', fontWeight: 600 }}>
                          {implLabel(response.departmentClaimedStatus)}
                        </span>
                        {response.departmentClaimedStatusAt ? (
                          <span style={{ color: 'var(--color-text-muted)', marginLeft: '0.5rem' }}>
                            — stated by {response.departmentClaimedStatusByName || response.departmentClaimedStatusBy}
                          </span>
                        ) : null}
                      </p>
                    </div>
                    {response.departmentClaimedStatusJustification ? (
                      <div className="info-item full-width">
                        <label>Department Justification:</label>
                        <p>{response.departmentClaimedStatusJustification}</p>
                      </div>
                    ) : null}
                    <div className="info-item full-width"><label>Implementation Activities:</label><p>{response.implementationActivities || '—'}</p></div>
                    <div className="info-item"><label>Person Who Carried Out:</label><span>{response.personCarriedOut || '—'}</span></div>
                    <div className="info-item"><label>Submitted By:</label><span>{response.submittedByName || response.submittedByEmail || '—'}</span></div>
                    <div className="info-item full-width"><label>Description:</label><p>{response.description || '—'}</p></div>
                    <div className="info-item full-width"><label>Department Comment:</label><p>{response.comment || '—'}</p></div>
                  </div>
              ) : (
                  <div className="dep-evidence-banner" style={{ background: 'var(--warning-bg)', borderColor: 'var(--warning-border)', color: 'var(--warning-ink)', padding: '1rem 1.25rem', borderRadius: '8px' }}>
                    No formal department response is recorded for this recommendation, so there is nothing to validate yet.
                    Ask the department to open this recommendation in <strong>Reports → Submit Evidence</strong> and submit their
                    response. (Standalone evidence uploaded from the "Submit Evidence" page notifies you but does not create a
                    response to validate.)
                  </div>
              )}
            </section>

            <section className="director-section">
              <EvidenceUpload recommendationId={selected.id} readOnly={true} onUploadSuccess={() => {}} />
            </section>

            {/* Parallel validation: director's verdict + auditor re-validation notice */}
            {selected.workflowStatus === 'AUDITOR_VALIDATED' && !response?.directorVerdict && (
                <section style={{ background: 'var(--brand-50)', border: '1px solid var(--color-border)', borderLeft: '4px solid var(--brand-400)', borderRadius: '10px', padding: '1rem 1.25rem', marginBottom: '1.25rem' }}>
                  <strong style={{ color: 'var(--color-heading)', fontSize: '0.95rem' }}>Your verdict has been recorded</strong>
                  <p style={{ margin: '0.3rem 0 0', color: 'var(--color-text-secondary)', fontSize: '0.88rem' }}>
                    This recommendation is in parallel validation: the responsible director has been notified and will give the
                    <strong> final validation</strong> (director's verdict wins). You can update your verdict here until the director decides.
                  </p>
                </section>
            )}
            {response?.directorVerdict && (
                <section style={{ background: 'var(--success-bg)', border: '1px solid var(--success-border)', borderLeft: '4px solid var(--success)', borderRadius: '10px', padding: '1rem 1.25rem', marginBottom: '1.25rem' }}>
                  <strong style={{ color: 'var(--success-ink)', fontSize: '0.95rem' }}>
                    Director's final verdict: {response.directorVerdict.replace(/_/g, ' ')}
                  </strong>
                  {response.directorComment && (
                      <p style={{ margin: '0.3rem 0 0', color: 'var(--color-text-secondary)', fontSize: '0.88rem' }}>
                        <strong>Comment:</strong> {response.directorComment}
                      </p>
                  )}
                </section>
            )}

            {/* ── Action Section ─────────────────────────────────────────────── */}
            {selected.workflowStatus === 'VALIDATED_BY_DIRECTOR' ? (
                <section className="director-section status-selection">
                  <h2>Director-Validated Recommendation</h2>
                  <p style={{ color: 'var(--color-text-secondary)', marginBottom: '1.5rem' }}>
                    This recommendation has been finally validated by the director. The current department keeps its
                    closed record. If another department also needs to implement this recommendation, you can create
                    a linked copy for them — they will be notified and can respond and submit evidence right away.
                  </p>
                  <button
                      className="btn-secondary"
                      onClick={() => setShowReassignForm((v) => !v)}
                      disabled={submitting}
                      hidden={selected.validationStatus === 'BEYOND_RRA_MANAGEMENT_CONTROL'}
                  >
                    {showReassignForm ? 'Cancel Reassignment' : '↗ Reassign to Another Department'}
                  </button>

                  {showReassignForm && (
                      <div hidden={selected.validationStatus === 'BEYOND_RRA_MANAGEMENT_CONTROL'} style={{ padding: '1.25rem', background: 'color-mix(in srgb, var(--info) 8%, var(--color-surface))', borderRadius: '10px', border: '2px solid var(--info)', marginTop: '1rem' }}>
                        <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
                          Target Department <span style={{ color: 'var(--danger)' }}>*</span>
                        </label>
                        <select
                            value={reassignDepartment}
                            onChange={(e) => setReassignDepartment(e.target.value)}
                            style={{
                              width: '100%', padding: '0.6rem 0.85rem', borderRadius: '8px',
                              border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                              color: 'var(--color-text)', background: 'var(--color-surface)', boxSizing: 'border-box',
                            }}
                        >
                          <option value="">— Select department —</option>
                          {recDepartments
                              .filter((d) => d !== selected.responsibleDepartment)
                              .map((d) => (
                                  <option key={d} value={d}>{d}</option>
                              ))}
                        </select>

                        <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', marginTop: '1rem', color: 'var(--color-text)' }}>
                          Reason (optional)
                        </label>
                        <textarea
                            value={reassignReason}
                            onChange={(e) => setReassignReason(e.target.value)}
                            rows={3}
                            placeholder="Explain why this recommendation is being reassigned..."
                            style={{
                              width: '100%', padding: '0.6rem 0.85rem', borderRadius: '8px',
                              border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                              color: 'var(--color-text)', background: 'var(--color-surface)', resize: 'vertical',
                              boxSizing: 'border-box',
                            }}
                        />

                        <button
                            className="btn-submit"
                            onClick={handleReassign}
                            disabled={submitting || !reassignDepartment}
                            style={{ marginTop: '1rem' }}
                        >
                          {submitting ? 'Reassigning...' : 'Confirm Reassignment'}
                        </button>
                      </div>
                  )}
                </section>
            ) : (
                <section className="director-section status-selection">
                  <h2>{isReturnedByDirector ? 'Re-validate — Returned by Director' : 'Your Validation'}</h2>
                  <p style={{ color: 'var(--color-text-secondary)', marginBottom: '1.5rem' }}>
                    {isReturnedByDirector
                        ? 'Re-assess the implementation status. Use "Re-submit to Director" to approve or "Return to Department" to send it back.'
                        : needsEvidence
                            ? 'Record your verdict. The department can add more evidence and resubmit until the recommendation is fully implemented, and the director gives the final validation.'
                            : 'Record your verdict based on the response and evidence. The responsible director will give the final validation (director wins).'}
                  </p>

                  {/* Implementation status */}
                  <div className="validation-options">
                    {IMPL_OPTIONS.map((opt) => (
                        <label
                            key={opt.value}
                            className={`validation-option ${implStatus === opt.value ? 'selected' : ''}`}
                            style={{ borderColor: implStatus === opt.value ? opt.color : 'var(--color-border-strong)' }}
                        >
                          <input type="radio" name="implStatus" value={opt.value} checked={implStatus === opt.value} onChange={(e) => setImplStatus(e.target.value)} />
                          <div className="option-content">
                            <span className="option-label" style={{ color: opt.color }}>{opt.label}</span>
                            <span className="option-desc">{opt.desc}</span>
                          </div>
                        </label>
                    ))}
                  </div>

                  {/* ── Approve block ── */}
                  <div style={{ marginTop: '1.5rem', padding: '1.25rem', borderRadius: 10, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)' }}>
                    <div style={{ fontSize: '0.8rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.05em', color: 'var(--color-text-muted)', marginBottom: '0.75rem' }}>
                      {isReturnedByDirector ? 'Re-submit to Director' : 'Record Your Validation'}
                    </div>
                    <div className="comment-field">
                      <label htmlFor="auditorComment">
                        Assessment comment <span style={{ color: 'var(--danger)' }}>*</span>
                      </label>
                      <textarea
                          id="auditorComment"
                          value={comment}
                          onChange={(e) => setComment(e.target.value)}
                          className="comment-textarea"
                          rows="3"
                          placeholder={isReturnedByDirector ? 'Explain your updated assessment for the director…' : needsEvidence ? 'Explain what further evidence the department must provide…' : 'Summarise your assessment. The director will see this before giving the final validation…'}
                      />
                    </div>
                    <button
                        className="btn-submit"
                        onClick={isReturnedByDirector ? rePropose : submitApprove}
                        disabled={submitting || !implStatus || !comment.trim()}
                        style={{ marginTop: '0.5rem' }}
                    >
                      {submitting ? 'Submitting…' : isReturnedByDirector ? 'Re-submit to Director' : 'Validate & Send to Director'}
                    </button>
                  </div>

                  {/* ── Return to Department block ── */}
                  <div style={{ marginTop: '1rem', padding: '1.25rem', borderRadius: 10, border: '1.5px solid var(--danger)', background: 'var(--danger-bg)' }}>
                    <div style={{ fontSize: '0.8rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.05em', color: 'var(--danger)', marginBottom: '0.4rem' }}>
                      Return to Department
                    </div>
                    <p style={{ margin: '0 0 0.75rem', fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>
                      The reason you enter here will be shown to the department so they know exactly what to fix before resubmitting.
                    </p>
                    <div className="comment-field" style={{ marginTop: 0 }}>
                      <label htmlFor="returnReason">
                        Reason for returning <span style={{ color: 'var(--danger)' }}>*</span>
                      </label>
                      <textarea
                          id="returnReason"
                          value={returnReason}
                          onChange={(e) => setReturnReason(e.target.value)}
                          className="comment-textarea"
                          rows="3"
                          placeholder="Describe what is missing, incorrect, or insufficient in the department's evidence…"
                      />
                    </div>
                    <button
                        onClick={isReturnedByDirector ? returnToDeptFromReturn : handleReturn}
                        disabled={submitting || !returnReason.trim() || !response}
                        style={{ marginTop: '0.5rem', padding: '0.85rem 1.5rem', borderRadius: '8px', border: '2px solid var(--danger)', background: 'var(--color-surface)', color: 'var(--danger)', fontWeight: 700, cursor: submitting || !returnReason.trim() || !response ? 'default' : 'pointer', opacity: submitting || !returnReason.trim() || !response ? 0.6 : 1 }}
                    >
                      {submitting ? '…' : 'Return to Department'}
                    </button>
                  </div>
                </section>
            )}
          </main>
        </div>
    );
  }

  // ── Queue / History view ─────────────────────────────────────────────────────
  return (
      <Navbar activePage="validation">
        <div className="director-review-container">
          <Toast toasts={toasts} remove={removeToast} />
          <header className="director-header">
            <div className="header-content">
              <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
              <div className="header-title">
                <h1>Auditor Validation Queue</h1>
                <p>Rwanda Revenue Authority — {trackLabel} Auditor</p>
              </div>
              <div style={{ display: 'flex', gap: '1rem', alignItems: 'center' }}>
                <NotificationBell userEmail={userEmail} />
                <button className="btn-back" onClick={() => navigate('/home')}>← Home</button>
              </div>
            </div>
          </header>

          <main className="director-main">
            {/* Stats */}
            <div className="director-summary-cards" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '1.25rem', marginBottom: '2rem' }}>
              <div className="director-summary-card" style={{ borderLeft: '5px solid var(--warning)', background: 'var(--color-surface)', padding: '1.25rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
                <div style={{ fontSize: '0.72rem', fontWeight: 600, color: 'var(--warning)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.4rem' }}>Awaiting Validation</div>
                <div style={{ color: 'var(--warning)', fontSize: '2.2rem', fontWeight: 700, lineHeight: 1 }}>{recs.length}</div>
              </div>
              <div className="director-summary-card" style={{ borderLeft: '5px solid var(--color-primary)', background: 'var(--color-surface)', padding: '1.25rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
                <div style={{ fontSize: '0.72rem', fontWeight: 600, color: 'var(--color-primary)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.4rem' }}>Validated (history)</div>
                <div style={{ color: 'var(--color-primary)', fontSize: '2.2rem', fontWeight: 700, lineHeight: 1 }}>{historyRecs.length}</div>
              </div>
            </div>

            {loading && <div className="director-loading">Loading…</div>}
            {error && <div className="director-error">{error}</div>}

            {!loading && !error && (
                <>
                  {/* Tabs */}
                  <div style={{ display: 'flex', gap: 0, borderBottom: '2px solid var(--color-border)', marginBottom: '1.5rem' }}>
                    {[
                      { key: 'pending', label: `Pending (${recs.length})` },
                      { key: 'history', label: `History (${historyRecs.length})` },
                    ].map(tab => (
                        <button
                            key={tab.key}
                            onClick={() => setActiveTab(tab.key)}
                            style={{
                              padding: '0.6rem 1.25rem',
                              border: 'none',
                              borderBottom: activeTab === tab.key ? '2px solid var(--color-primary)' : '2px solid transparent',
                              marginBottom: -2,
                              background: 'transparent',
                              color: activeTab === tab.key ? 'var(--color-primary)' : 'var(--color-text-muted)',
                              fontWeight: activeTab === tab.key ? 700 : 400,
                              fontSize: '0.92rem',
                              cursor: 'pointer',
                              transition: 'color 0.15s',
                            }}
                        >
                          {tab.label}
                        </button>
                    ))}
                  </div>

                  {/* ── Pending tab ── */}
                  {activeTab === 'pending' && (
                      <section className="director-section">
                        <h2 style={{ marginBottom: '1.25rem' }}>Department responses awaiting your validation</h2>
                        {recs.length === 0 ? (
                            <div style={{ textAlign: 'center', padding: '4rem 2rem', background: 'var(--color-surface-alt)', borderRadius: '12px', border: '2px dashed var(--color-border-strong)' }}>
                              <div style={{ fontSize: '1.1rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '0.5rem' }}>Nothing to validate right now</div>
                              <div style={{ fontSize: '0.9rem', color: 'var(--color-text-muted)' }}>Recommendations appear here after a department submits its response.</div>
                            </div>
                        ) : (
                            <QueueTable
                                rows={sortedRecs}
                                page={valPage}
                                pageSize={VAL_PAGE_SIZE}
                                setPage={setValPage}
                                sortField={sortField}
                                sortDir={sortDir}
                                onSort={handleSort}
                                SortIcon={SortIcon}
                                onReview={openRec}
                                showStatus={false}
                            />
                        )}
                      </section>
                  )}

                  {/* ── History tab ── */}
                  {activeTab === 'history' && (
                      <section className="director-section">
                        <h2 style={{ marginBottom: '1rem' }}>Validated recommendations (history)</h2>
                        <div style={{ marginBottom: '1rem' }}>
                          <input
                              type="text"
                              placeholder="Search by finding title, department, or rec number…"
                              value={histSearch}
                              onChange={(e) => { setHistSearch(e.target.value); setHistPage(1); }}
                              style={{ width: '100%', padding: '0.55rem 0.85rem', borderRadius: 8, border: '1.5px solid var(--color-border)', background: 'var(--color-surface)', color: 'var(--color-text)', fontSize: '0.9rem', outline: 'none', boxSizing: 'border-box' }}
                          />
                        </div>
                        {sortedHistory.length === 0 ? (
                            <div style={{ textAlign: 'center', padding: '3rem 2rem', background: 'var(--color-surface-alt)', borderRadius: '12px', border: '2px dashed var(--color-border-strong)' }}>
                              <div style={{ fontSize: '1rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '0.4rem' }}>
                                {histSearch ? 'No results match your search' : 'No validated recommendations yet'}
                              </div>
                            </div>
                        ) : (
                            <QueueTable
                                rows={sortedHistory}
                                page={histPage}
                                pageSize={HIST_PAGE_SIZE}
                                setPage={setHistPage}
                                sortField={histSortField}
                                sortDir={histSortDir}
                                onSort={handleHistSort}
                                SortIcon={SortIcon}
                                onReview={openRec}
                                onReassign={openReassignDialog}
                                showStatus={true}
                            />
                        )}
                      </section>
                  )}
                </>
            )}
          </main>
        </div>

        <ReassignModal
            rec={reassignRec}
            departments={recDepartments}
            showToast={showToast}
            onClose={closeReassignDialog}
            onReassigned={() => {
              setSelected(null);
              fetchRecs();
            }}
        />
      </Navbar>
  );
};

// Shared table used for both pending queue and history
const QueueTable = ({ rows, page, pageSize, setPage, sortField, sortDir, onSort, SortIcon, onReview, onReassign, showStatus }) => {
  const totalPages = Math.max(1, Math.ceil(rows.length / pageSize));
  const pageRows = rows.slice((page - 1) * pageSize, page * pageSize);

  const thStyle = (field) => ({
    padding: '0.625rem 1rem',
    textAlign: 'left',
    fontWeight: 600,
    fontSize: '0.6875rem',
    textTransform: 'uppercase',
    letterSpacing: '0.06em',
    color: 'var(--color-text-secondary)',
    whiteSpace: 'nowrap',
    borderBottom: '1px solid var(--color-border-strong, #cbd5e1)',
    cursor: 'pointer',
    userSelect: 'none',
  });

  const pages = totalPages <= 7
      ? Array.from({ length: totalPages }, (_, i) => i + 1)
      : page <= 4
          ? [...Array.from({ length: 5 }, (_, i) => i + 1), '…', totalPages]
          : page >= totalPages - 3
              ? [1, '…', ...Array.from({ length: 5 }, (_, i) => totalPages - 4 + i)]
              : [1, '…', page - 1, page, page + 1, '…', totalPages];

  return (
      <>
        <div className="recommendations-table table-scrollbar-safe" style={{ overflowX: 'auto', borderRadius: '14px', border: '1px solid var(--color-border)' }}>
          <table>
            <thead>
            <tr>
              <th style={thStyle('id')} onClick={() => onSort('id')}>
                ID <SortIcon field="id" current={sortField} dir={sortDir} />
              </th>
              <th style={thStyle('findingTitle')} onClick={() => onSort('findingTitle')}>
                Finding Title <SortIcon field="findingTitle" current={sortField} dir={sortDir} />
              </th>
              <th style={thStyle('recommendationType')} onClick={() => onSort('recommendationType')}>
                Type <SortIcon field="recommendationType" current={sortField} dir={sortDir} />
              </th>
              <th style={thStyle('responsibleDepartment')} onClick={() => onSort('responsibleDepartment')}>
                Department <SortIcon field="responsibleDepartment" current={sortField} dir={sortDir} />
              </th>
              <th style={thStyle('deadline')} onClick={() => onSort('deadline')}>
                Deadline <SortIcon field="deadline" current={sortField} dir={sortDir} />
              </th>
              {showStatus && (
                  <th style={thStyle('workflowStatus')} onClick={() => onSort('workflowStatus')}>
                    Status <SortIcon field="workflowStatus" current={sortField} dir={sortDir} />
                  </th>
              )}
              <th style={{ padding: '0.625rem 1rem', textAlign: 'left', fontWeight: 600, fontSize: '0.6875rem', textTransform: 'uppercase', letterSpacing: '0.06em', color: 'var(--color-text-secondary)', borderBottom: '1px solid var(--color-border-strong, #cbd5e1)' }}>
                Action
              </th>
            </tr>
            </thead>
            <tbody>
            {pageRows.map((rec) => {
              const st = STATUS_LABEL[rec.workflowStatus] || {};
              return (
                  <tr key={rec.id}>
                    <td>{rec.recommendationNumber}</td>
                    <td>{rec.findingTitle}</td>
                    <td>{rec.recommendationType}</td>
                    <td>{rec.responsibleDepartment}</td>
                    <td>{rec.deadline ? new Date(rec.deadline).toLocaleDateString() : 'N/A'}</td>
                    {showStatus && (
                        <td>
                      <span style={{ display: 'inline-block', padding: '0.18rem 0.6rem', borderRadius: 20, fontSize: '0.76rem', fontWeight: 700, background: st.bg || 'var(--color-surface-alt)', color: st.color || 'var(--color-text-muted)', whiteSpace: 'nowrap' }}>
                        {st.label || rec.workflowStatus}
                      </span>
                        </td>
                    )}
                    <td>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', alignItems: 'center' }}>
                        {rec.workflowStatus === 'RETURNED_TO_AUDITOR' && (
                            <span style={{ fontSize: '0.7rem', fontWeight: 700, color: 'var(--warning-ink)', background: 'var(--warning-bg)', border: '1px solid var(--warning-border)', borderRadius: '20px', padding: '2px 8px', whiteSpace: 'nowrap' }}>
                          Returned by Director
                        </span>
                        )}
                        <ActionMenu actions={(() => {
                          const acts = [];
                          if (onReview) {
                            acts.push({
                              key: 'review',
                              label: showStatus ? 'View' : 'Review & Validate',
                              icon: showStatus ? actionIcons.view : actionIcons.approve,
                              onClick: () => onReview(rec),
                            });
                          } else {
                            acts.push({
                              key: 'view',
                              label: 'View',
                              icon: actionIcons.view,
                              onClick: () => {},
                            });
                          }
                          if (onReassign && rec.workflowStatus === 'VALIDATED_BY_DIRECTOR' && rec.validationStatus !== 'BEYOND_RRA_MANAGEMENT_CONTROL') {
                            acts.push({
                              key: 'reassign',
                              label: 'Reassign',
                              icon: actionIcons.reassign,
                              divider: true,
                              danger: true,
                              onClick: () => onReassign(rec),
                            });
                          }
                          return acts;
                        })()} />
                      </div>
                    </td>
                  </tr>
              );
            })}
            </tbody>
          </table>

          {/* Pagination */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem', padding: '0.75rem 1rem', borderTop: '1px solid var(--color-border)', flexWrap: 'wrap' }}>
            <button onClick={() => setPage(1)} disabled={page === 1} style={valPageBtn(page === 1)}>«</button>
            <button onClick={() => setPage(p => p - 1)} disabled={page === 1} style={valPageBtn(page === 1)}>‹</button>
            {pages.map((p, i) => p === '…'
                ? <span key={`e${i}`} style={{ padding: '0 4px', color: 'var(--color-text-muted)' }}>…</span>
                : <button key={p} onClick={() => setPage(p)} style={valPageBtn(false, p === page)}>{p}</button>
            )}
            <button onClick={() => setPage(p => p + 1)} disabled={page === totalPages} style={valPageBtn(page === totalPages)}>›</button>
            <button onClick={() => setPage(totalPages)} disabled={page === totalPages} style={valPageBtn(page === totalPages)}>»</button>
            <span style={{ marginLeft: '0.5rem', fontSize: '0.82rem', color: 'var(--color-text-muted)' }}>
            {rows.length} item{rows.length !== 1 ? 's' : ''} · page {page}/{totalPages}
          </span>
          </div>
        </div>
      </>
  );
};

export default AuditorValidation;