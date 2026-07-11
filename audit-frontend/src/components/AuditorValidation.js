import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { auditRecommendationService, departmentResponseService, userManagementService } from '../services/api';
import EvidenceUpload from './EvidenceUpload';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import { isAuditor, getUserRole, trackForRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import './DirectorReview.css';

function valPageBtn(disabled, active = false) {
  return {
    padding: '0.35rem 0.65rem', borderRadius: '6px', fontSize: '0.82rem', cursor: disabled ? 'default' : 'pointer',
    border: `1px solid ${active ? 'var(--color-primary)' : 'var(--color-border)'}`,
    background: active ? 'var(--color-primary)' : disabled ? 'var(--color-surface-alt)' : 'var(--color-surface)',
    color: active ? '#fff' : disabled ? 'var(--color-text-muted)' : 'var(--color-text)',
    fontWeight: active ? 700 : 400,
  };
}

const IMPL_OPTIONS = [
  { value: 'FULLY_IMPLEMENTED', label: 'Fully Implemented', color: 'var(--success)', desc: 'Evidence confirms the recommendation is fully implemented.' },
  { value: 'PARTIALLY_IMPLEMENTED', label: 'Partially Implemented', color: 'var(--warning)', desc: 'Some actions done; further work remains.' },
  { value: 'IN_PROGRESS', label: 'In Progress', color: 'var(--info)', desc: 'Implementation has started but is not complete.' },
  { value: 'NOT_IMPLEMENTED', label: 'Not Implemented', color: 'var(--danger)', desc: 'No adequate implementation/evidence provided.' },
  { value: 'NOT_APPLICABLE', label: 'Not Applicable', color: 'var(--brand-400)', desc: 'The recommendation no longer applies.' },
  { value: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA Management Control', color: 'var(--neutral-status)', desc: 'Outside the authority of RRA management.' },
];

const AuditorValidation = () => {
  const navigate = useNavigate();
  const [recs, setRecs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState(null);
  const [response, setResponse] = useState(null);
  const [responseLoading, setResponseLoading] = useState(false);
  const [implStatus, setImplStatus] = useState('');
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [userEmail, setUserEmail] = useState('');
  const [userRole, setUserRole] = useState(null);
  const { toasts, showToast, removeToast } = useToast();
  const [valPage, setValPage] = useState(1);
  const VAL_PAGE_SIZE = 10;
  const [sortField, setSortField] = useState('id');
  const [sortDir, setSortDir]   = useState('desc');

  const handleSort = (field) => {
    setSortDir(d => sortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'desc');
    setSortField(field);
    setValPage(1);
  };

  const SortIcon = ({ field }) => {
    if (sortField !== field) return <span style={{ marginLeft: 4, opacity: 0.35 }}>↕</span>;
    return <span style={{ marginLeft: 4, color: 'var(--color-primary)' }}>{sortDir === 'asc' ? '↑' : '↓'}</span>;
  };

  const sortedRecs = useMemo(() => {
    const dir = sortDir === 'asc' ? 1 : -1;
    return [...recs].sort((a, b) => {
      switch (sortField) {
        case 'findingTitle': return dir * (a.findingTitle || '').localeCompare(b.findingTitle || '');
        case 'recommendationType': return dir * (a.recommendationType || '').localeCompare(b.recommendationType || '');
        case 'responsibleDepartment': return dir * (a.responsibleDepartment || '').localeCompare(b.responsibleDepartment || '');
        case 'deadline': return dir * ((a.deadline || '') < (b.deadline || '') ? -1 : (a.deadline || '') > (b.deadline || '') ? 1 : 0);
        default: return dir * ((b.id || 0) - (a.id || 0)) * -1;
      }
    });
  }, [recs, sortField, sortDir]);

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

  const fetchRecs = async () => {
    try {
      setLoading(true);
      setError('');
      const data = await auditRecommendationService.getAllRecommendations();
      const filtered = (data || [])
        .filter((r) =>
          r.workflowStatus === 'SUBMITTED_FOR_VALIDATION' ||
          (r.workflowStatus === 'RETURNED_TO_AUDITOR' && r.dispatchedAt != null)
        )
        .sort((a, b) => (b.id || 0) - (a.id || 0));
      setRecs(filtered);
      setValPage(1);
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

  const submit = async (approved) => {
    if (!response || !response.id) {
      showToast({ type: 'error', message: 'No department response found', subMessage: 'The department has not submitted a response yet.' });
      return;
    }
    if (!implStatus) {
      showToast({ type: 'warning', message: 'Select an implementation status', subMessage: 'Choose your assessment before validating.' });
      return;
    }
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Comment required', subMessage: 'Add a short note explaining your decision.' });
      return;
    }
    try {
      setSubmitting(true);
      await departmentResponseService.validate(response.id, approved, implStatus, comment);
      showToast({
        type: 'success',
        message: approved ? 'Approved — sent to director' : 'Returned to department',
        subMessage: approved ? 'The responsible director will give final validation.' : 'The department can revise and resubmit.',
      });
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
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Comment required', subMessage: 'Explain what the department needs to fix.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.updateWorkflowStatus(selected.id, {
        workflowStatus: 'RETURNED_BY_AUDITOR',
        comment,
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

  const isReturnedByDirector = selected?.workflowStatus === 'RETURNED_TO_AUDITOR' && selected?.dispatchedAt != null;

  const trackLabel = trackForRole(userRole) === 'QMS' ? 'QMS' : 'Internal Audit';

  if (!userRole) {
    return <div className="director-review-container"><div className="director-loading">Loading...</div></div>;
  }

  // Detail view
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

          <section className="director-section status-selection">
            <h2>{isReturnedByDirector ? 'Re-validate — Returned by Director' : 'Your Validation (1st level)'}</h2>
            <p style={{ color: 'var(--color-text-secondary)', marginBottom: '1.5rem' }}>
              {isReturnedByDirector
                ? 'Re-assess the implementation status and add a comment, then re-submit to the director for final validation.'
                : 'Assess the implementation based on the response and evidence, then approve (sends to the director for final validation) or return to the department.'}
            </p>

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

            <div className="comment-field" style={{ marginTop: '1.5rem' }}>
              <label htmlFor="auditorComment">Comment <span style={{ color: 'var(--danger)' }}>*</span></label>
              <textarea id="auditorComment" value={comment} onChange={(e) => setComment(e.target.value)} className="comment-textarea" rows="4" placeholder={isReturnedByDirector ? 'Explain your updated assessment…' : 'Explain your assessment / what the department must fix…'} />
            </div>

            <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', marginTop: '0.5rem' }}>
              {isReturnedByDirector ? (
                <>
                  <button className="btn-submit" onClick={rePropose} disabled={submitting || !implStatus || !comment.trim()}>
                    {submitting ? 'Submitting…' : 'Re-submit to Director'}
                  </button>
                  <button
                    onClick={returnToDeptFromReturn}
                    disabled={submitting || !comment.trim()}
                    style={{ padding: '0.85rem 1.5rem', borderRadius: '8px', border: '2px solid var(--danger)', background: 'var(--color-surface)', color: 'var(--danger)', fontWeight: 700, cursor: 'pointer' }}
                  >
                    {submitting ? '…' : 'Return to Department'}
                  </button>
                </>
              ) : (
                <>
                  <button className="btn-submit" onClick={() => submit(true)} disabled={submitting || !implStatus || !comment.trim() || !response}>
                    {submitting ? 'Submitting…' : 'Approve & Send to Director'}
                  </button>
                  <button
                    onClick={() => submit(false)}
                    disabled={submitting || !comment.trim() || !response}
                    style={{ padding: '0.85rem 1.5rem', borderRadius: '8px', border: '2px solid var(--danger)', background: 'var(--color-surface)', color: 'var(--danger)', fontWeight: 700, cursor: 'pointer' }}
                  >
                    {submitting ? '…' : 'Return to Department'}
                  </button>
                </>
              )}
            </div>
          </section>
        </main>
      </div>
    );
  }

  // Queue view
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
        <div className="director-summary-cards" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(250px, 1fr))', gap: '1.5rem', marginBottom: '2rem' }}>
          <div className="director-summary-card" style={{ borderLeft: '5px solid var(--warning)', background: 'var(--color-surface)', padding: '1.5rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--warning)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.5rem' }}>Awaiting Your Validation</div>
            <div className="summary-value" style={{ color: 'var(--warning)', fontSize: '2.5rem', fontWeight: 700, lineHeight: 1 }}>{recs.length}</div>
          </div>
        </div>

        {loading && <div className="director-loading">Loading…</div>}
        {error && <div className="director-error">{error}</div>}

        {!loading && !error && (
          <section className="director-section">
            <h2 style={{ marginBottom: '1.5rem' }}>Department responses awaiting validation</h2>
            {recs.length === 0 ? (
              <div style={{ textAlign: 'center', padding: '4rem 2rem', background: 'var(--color-surface-alt)', borderRadius: '12px', border: '2px dashed var(--color-border-strong)' }}>
                <div style={{ fontSize: '1.1rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '0.5rem' }}>Nothing to validate right now</div>
                <div style={{ fontSize: '0.9rem', color: 'var(--color-text-muted)' }}>Recommendations appear here after a department submits its response.</div>
              </div>
            ) : (
              <div className="recommendations-table" style={{ overflowX: 'auto', borderRadius: '12px', border: '2px solid var(--color-border)' }}>
                <table>
                  <thead>
                    <tr>
                      <th style={{ cursor: 'pointer', userSelect: 'none', whiteSpace: 'nowrap' }} onClick={() => handleSort('id')}>ID <SortIcon field="id"/></th>
                      <th style={{ cursor: 'pointer', userSelect: 'none', whiteSpace: 'nowrap' }} onClick={() => handleSort('findingTitle')}>Finding Title <SortIcon field="findingTitle"/></th>
                      <th style={{ cursor: 'pointer', userSelect: 'none', whiteSpace: 'nowrap' }} onClick={() => handleSort('recommendationType')}>Type <SortIcon field="recommendationType"/></th>
                      <th style={{ cursor: 'pointer', userSelect: 'none', whiteSpace: 'nowrap' }} onClick={() => handleSort('responsibleDepartment')}>Department <SortIcon field="responsibleDepartment"/></th>
                      <th style={{ cursor: 'pointer', userSelect: 'none', whiteSpace: 'nowrap' }} onClick={() => handleSort('deadline')}>Deadline <SortIcon field="deadline"/></th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sortedRecs.slice((valPage - 1) * VAL_PAGE_SIZE, valPage * VAL_PAGE_SIZE).map((rec) => (
                      <tr key={rec.id}>
                        <td>{rec.recommendationNumber}</td>
                        <td>{rec.findingTitle}</td>
                        <td>{rec.recommendationType}</td>
                        <td>{rec.responsibleDepartment}</td>
                        <td>{rec.deadline ? new Date(rec.deadline).toLocaleDateString() : 'N/A'}</td>
                        <td>
                          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.4rem', alignItems: 'flex-start' }}>
                            {rec.workflowStatus === 'RETURNED_TO_AUDITOR' && (
                              <span style={{ fontSize: '0.7rem', fontWeight: 700, color: 'var(--warning-ink)', background: 'var(--warning-bg)', border: '1px solid var(--warning-border)', borderRadius: '20px', padding: '2px 8px', whiteSpace: 'nowrap' }}>
                                Returned by Director
                              </span>
                            )}
                            <button className="btn-review" onClick={() => openRec(rec)}>Review &amp; Validate</button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {(() => {
                  const tp = Math.max(1, Math.ceil(sortedRecs.length / VAL_PAGE_SIZE));
                  const pages = tp <= 7
                    ? Array.from({ length: tp }, (_, i) => i + 1)
                    : valPage <= 4
                      ? [...Array.from({ length: 5 }, (_, i) => i + 1), '…', tp]
                      : valPage >= tp - 3
                        ? [1, '…', ...Array.from({ length: 5 }, (_, i) => tp - 4 + i)]
                        : [1, '…', valPage - 1, valPage, valPage + 1, '…', tp];
                  return (
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem', padding: '0.75rem 1rem', borderTop: '1px solid var(--color-border)', flexWrap: 'wrap' }}>
                      {tp > 1 && (
                        <>
                          <button onClick={() => setValPage(1)} disabled={valPage === 1} style={valPageBtn(valPage === 1)}>«</button>
                          <button onClick={() => setValPage(p => p - 1)} disabled={valPage === 1} style={valPageBtn(valPage === 1)}>‹</button>
                          {pages.map((p, i) => p === '…'
                            ? <span key={`e${i}`} style={{ padding: '0 4px', color: 'var(--color-text-muted)' }}>…</span>
                            : <button key={p} onClick={() => setValPage(p)} style={valPageBtn(false, p === valPage)}>{p}</button>
                          )}
                          <button onClick={() => setValPage(p => p + 1)} disabled={valPage === tp} style={valPageBtn(valPage === tp)}>›</button>
                          <button onClick={() => setValPage(tp)} disabled={valPage === tp} style={valPageBtn(valPage === tp)}>»</button>
                        </>
                      )}
                      <span style={{ marginLeft: tp > 1 ? '0.5rem' : 0, fontSize: '0.82rem', color: 'var(--color-text-muted)' }}>
                        {sortedRecs.length} item{sortedRecs.length !== 1 ? 's' : ''}{tp > 1 ? ` · page ${valPage}/${tp}` : ''}
                      </span>
                    </div>
                  );
                })()}
              </div>
            )}
          </section>
        )}
      </main>
    </div>
    </Navbar>
  );
};

export default AuditorValidation;
