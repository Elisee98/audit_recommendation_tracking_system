import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { evidenceService, auditRecommendationService, departmentResponseService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserDepartment, getUserRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import '../styles/statusBadges.css';
import './DepartmentEvidencePage.css';

// ── Audit monitoring buckets / colour matrix (Green/Yellow/Red/Purple/Blue/Grey) ──
const CLOSED_STATUSES = new Set(['FULLY_IMPLEMENTED', 'NOT_APPLICABLE', 'BEYOND_RRA_MANAGEMENT_CONTROL']);
const OPEN_WORKFLOW_STATUSES = new Set(['ASSIGNED_TO_FOCAL_PERSON', 'RETURNED_BY_AUDITOR', 'RETURNED_TO_FOCAL_PERSON']);
const INCOMPLETE_IMPL_STATUSES = new Set(['PARTIALLY_IMPLEMENTED', 'IN_PROGRESS', 'NOT_IMPLEMENTED']);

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

// Submission for validation / Open (after dispatch) / Closed.
const bucketOf = (r) => {
  if (CLOSED_STATUSES.has(resolveStatus(r))) return 'closed';
  if (r.workflowStatus === 'SUBMITTED_FOR_VALIDATION' || r.workflowStatus === 'RETURNED_TO_AUDITOR') return 'validation';
  return 'open';
};

// Departments may submit evidence while the rec is awaiting their response, or while it is
// still not fully implemented (auditee can keep adding evidence until FULLY_IMPLEMENTED).
const canSubmitEvidence = (r) => {
  if (OPEN_WORKFLOW_STATUSES.has(r.workflowStatus)) return true;
  return INCOMPLETE_IMPL_STATUSES.has(resolveStatus(r)) && r.workflowStatus !== 'SUBMITTED_FOR_VALIDATION';
};

const BUCKETS = [
  { key: 'all', label: 'All recommendations' },
  { key: 'validation', label: 'Submission for validation', short: 'In validation' },
  { key: 'open', label: 'Open (after dispatch)', short: 'Open' },
  { key: 'closed', label: 'Closed', short: 'Closed' },
];

const BLANK_FORM = {
  implementationActivities: '',
  personCarriedOut: '',
  detailDescription: '',
  comment: '',
};

const DepartmentEvidencePage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const editParam = searchParams.get('edit');

  const userDepartment = getUserDepartment() || '';
  const userRole = getUserRole();
  const [userEmail, setUserEmail] = useState('');

  // Audit monitoring state.
  const [recs, setRecs] = useState([]);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [bucket, setBucket] = useState('all');
  const [drawerOpen, setDrawerOpen] = useState(false);

  // Evidence response / standalone-edit state.
  const [selectedRecId, setSelectedRecId] = useState('');
  const [formData, setFormData] = useState(BLANK_FORM);
  const [file, setFile] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [loadingEditEvidence, setLoadingEditEvidence] = useState(false);
  const [editingLinked, setEditingLinked] = useState(false);
  const [existingFileName, setExistingFileName] = useState(null);

  const editingId = editParam && !Number.isNaN(Number(editParam)) ? Number(editParam) : null;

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
    if (!editingId) fetchDeptRecs();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [editingId, userDepartment]);

  // ── Legacy edit of a previously-sent standalone evidence item ──
  useEffect(() => {
    if (!editingId || !userDepartment) {
      setEditingLinked(false);
      setExistingFileName(null);
      setLoadingEditEvidence(false);
      return;
    }
    let cancelled = false;
    (async () => {
      setLoadingEditEvidence(true);
      setError('');
      try {
        const ev = await evidenceService.getStandaloneEvidenceById(editingId);
        if (cancelled) return;
        setFormData({
          implementationActivities: ev.implementationActivities || '',
          personCarriedOut: ev.personCarriedOut || '',
          detailDescription: ev.description || '',
          comment: ev.comment || '',
        });
        setEditingLinked(!!ev.auditRecommendationId);
        setExistingFileName(ev.fileName || null);
        setFile(null);
      } catch (e) {
        if (!cancelled) {
          setError(e?.message || 'Could not load evidence to edit');
          setSearchParams({});
        }
      } finally {
        if (!cancelled) setLoadingEditEvidence(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [editingId, userDepartment, setSearchParams]);

  const exitEditMode = () => {
    setSearchParams({});
    setFormData(BLANK_FORM);
    setFile(null);
    setEditingLinked(false);
    setExistingFileName(null);
    setError('');
  };

  const openResponse = (rec) => {
    setError('');
    setSuccess('');
    setSelectedRecId(String(rec.id));
    setFormData(BLANK_FORM);
    setFile(null);
    setDrawerOpen(true);
  };

  const closeDrawer = () => {
    setDrawerOpen(false);
    setSelectedRecId('');
    setFormData(BLANK_FORM);
    setFile(null);
    setError('');
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setError('');
    setSuccess('');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    if (!userDepartment) {
      setError('Your account has no department assigned.');
      return;
    }

    // ── Legacy edit mode: editing a previously-sent standalone evidence item ──
    if (editingId && editingLinked) {
      setSubmitting(true);
      try {
        await evidenceService.updateStandaloneDepartmentEvidence(
          editingId,
          null,
          '',
          '',
          formData.detailDescription.trim(),
          formData.comment.trim() || ''
        );
        setSuccess('Your updates were saved. Description and comment can be changed after an auditor links this evidence; other fields stay on record.');
        exitEditMode();
      } catch (err) {
        setError(err.message || 'Update failed');
      } finally {
        setSubmitting(false);
      }
      return;
    }

    if (editingId) {
      if (!formData.implementationActivities.trim()) {
        setError('Implementation activities are required');
        return;
      }
      if (!formData.personCarriedOut.trim()) {
        setError('Person who carried out the finding is required');
        return;
      }
      const hasDescription = Boolean(formData.detailDescription.trim());
      const hasNewFile = Boolean(file);
      const hasExistingFile = Boolean(existingFileName);
      if (!hasDescription && !hasNewFile && !hasExistingFile) {
        setError('Provide a detail description and/or an evidence file (at least one is required).');
        return;
      }
      setSubmitting(true);
      try {
        await evidenceService.updateStandaloneDepartmentEvidence(
          editingId,
          hasNewFile ? file : null,
          formData.implementationActivities.trim(),
          formData.personCarriedOut.trim(),
          hasDescription ? formData.detailDescription.trim() : '',
          formData.comment.trim() || undefined
        );
        setSuccess('Evidence updated successfully.');
        exitEditMode();
      } catch (err) {
        setError(err.message || 'Update failed');
      } finally {
        setSubmitting(false);
      }
      return;
    }

    // ── Drawer mode: submit a FORMAL, VALIDATABLE response for the selected recommendation ──
    if (!selectedRecId) {
      setError('Select the recommendation you are responding to.');
      return;
    }
    if (!formData.implementationActivities.trim()) {
      setError('Implementation activities are required');
      return;
    }
    if (!formData.personCarriedOut.trim()) {
      setError('Person who carried out the finding is required');
      return;
    }
    if (!formData.detailDescription.trim()) {
      setError('Detail description is required');
      return;
    }
    if (!formData.comment.trim()) {
      setError('A comment for the auditor is required');
      return;
    }
    if (!file) {
      setError('An evidence file is required');
      return;
    }

    const recId = Number(selectedRecId);
    setSubmitting(true);
    try {
      await departmentResponseService.saveResponse(recId, {
        implementationActivities: formData.implementationActivities.trim(),
        personCarriedOut: formData.personCarriedOut.trim(),
        description: formData.detailDescription.trim(),
        comment: formData.comment.trim(),
      });
      if (file) {
        await evidenceService.uploadEvidence(recId, file, formData.detailDescription.trim());
      }
      await departmentResponseService.submitToAuditor(recId);
      const rec = recs.find((r) => String(r.id) === String(recId));
      setSuccess(
        `Evidence submitted for ${rec ? rec.recommendationNumber : 'the recommendation'}. The auditor has been notified and will validate it, then forward it to the director.`
      );
      setFile(null);
      setSelectedRecId('');
      setFormData(BLANK_FORM);
      setDrawerOpen(false);
      fetchDeptRecs();
    } catch (err) {
      setError(err.message || 'Submission failed');
    } finally {
      setSubmitting(false);
    }
  };

  const noDepartmentMsg = !userDepartment ? (
    <div className="dep-evidence-banner dep-evidence-banner-error">
      Your account has no department assigned. Contact an administrator.
    </div>
  ) : null;

  const pageTitle = editingId ? (editingLinked ? 'Update sent evidence' : 'Edit pending evidence') : 'Audit Monitoring';

  // ── Monitoring data ──
  const counts = useMemo(() => {
    const c = { validation: 0, open: 0, closed: 0 };
    (recs || []).forEach((r) => {
      c[bucketOf(r)] += 1;
    });
    return c;
  }, [recs]);

  const visibleRecs = useMemo(() => {
    const list = bucket === 'all' ? recs : recs.filter((r) => bucketOf(r) === bucket);
    return [...list].sort((a, b) => (b.id || 0) - (a.id || 0));
  }, [recs, bucket]);

  const selRec = recs.find((r) => String(r.id) === String(selectedRecId));

  return (
    <Navbar activePage="department-evidence">
        {/* Compact header */}
        <header className="dep-ev-compact-header">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <img src="/Logo.jpeg" alt="RRA" style={{ height: '44px', width: 'auto', cursor: 'pointer', flexShrink: 0 }} onClick={() => navigate('/home')} title="Home" />
            <div className="dep-ev-compact-header-title">
              <h1>{pageTitle}</h1>
              <p>{userDepartment || 'Your department'} — {userRole}</p>
            </div>
          </div>
          <NotificationBell userEmail={userEmail} />
        </header>

      <main className="dep-evidence-main">
        {noDepartmentMsg}

        {success && !editingId && (
          <div className="dep-evidence-banner dep-evidence-banner-success">{success}</div>
        )}

        {editingId ? (
          // ── Legacy standalone-evidence edit form ──
          <>
            {loadingEditEvidence && (
              <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>Loading evidence…</p>
            )}
            {!loadingEditEvidence && (
              <form className="dep-evidence-form" onSubmit={handleSubmit}>
                {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}
                {success && <div className="dep-evidence-banner dep-evidence-banner-success">{success}</div>}

                {editingLinked && (
                  <div className="dep-evidence-banner" style={{ background: 'var(--info-bg)', borderColor: 'var(--info-border)', color: 'var(--info-ink)' }}>
                    This submission is <strong>linked to a recommendation</strong>. You can update the <strong>detail description</strong>{' '}
                    and <strong>comment</strong> only. Implementation activities, responsible person, and the file stay as recorded.
                  </div>
                )}

                <div className="dep-evidence-field">
                  <label htmlFor="implementationActivities">
                    Implementation activities {!editingLinked && <span className="dep-evidence-req">*</span>}
                  </label>
                  <textarea
                    id="implementationActivities"
                    name="implementationActivities"
                    rows={4}
                    value={formData.implementationActivities}
                    onChange={handleChange}
                    required={!editingLinked}
                    readOnly={editingLinked}
                    disabled={editingLinked}
                    style={editingLinked ? { background: 'var(--color-surface-alt)' } : undefined}
                    placeholder="Describe activities implemented or work done that this evidence supports"
                  />
                </div>

                <div className="dep-evidence-field">
                  <label htmlFor="personCarriedOut">
                    Person who carried out the finding {!editingLinked && <span className="dep-evidence-req">*</span>}
                  </label>
                  <input
                    id="personCarriedOut"
                    name="personCarriedOut"
                    type="text"
                    value={formData.personCarriedOut}
                    onChange={handleChange}
                    required={!editingLinked}
                    readOnly={editingLinked}
                    disabled={editingLinked}
                    style={editingLinked ? { background: 'var(--color-surface-alt)' } : undefined}
                    placeholder="Name or role of the person responsible"
                  />
                </div>

                <div className="dep-evidence-field">
                  <label htmlFor="detailDescription">Detail description {!editingLinked && <span className="dep-evidence-req">*</span>}</label>
                  <textarea
                    id="detailDescription"
                    name="detailDescription"
                    rows={5}
                    value={formData.detailDescription}
                    onChange={handleChange}
                    required={!editingLinked}
                    placeholder="Describe the evidence and how it supports your department’s work"
                  />
                </div>

                <div className="dep-evidence-field">
                  <label htmlFor="comment">Comment {editingLinked ? '(optional)' : <span className="dep-evidence-req">*</span>}</label>
                  <textarea
                    id="comment"
                    name="comment"
                    rows={3}
                    value={formData.comment}
                    onChange={handleChange}
                    required={!editingLinked}
                    placeholder="Notes for the auditor who will validate this response"
                  />
                </div>

                {existingFileName && !editingLinked && (
                  <p className="dep-evidence-hint" style={{ marginBottom: '0.5rem' }}>
                    <strong>Current file:</strong> {existingFileName}
                  </p>
                )}
                {editingLinked && existingFileName && (
                  <p className="dep-evidence-hint" style={{ marginBottom: '0.5rem' }}>
                    <strong>Attached file:</strong> {existingFileName} (cannot be changed after linking)
                  </p>
                )}
                {!editingLinked && (
                  <div className="dep-evidence-field">
                    <label htmlFor="evidenceFile">Evidence file</label>
                    <input
                      id="evidenceFile"
                      type="file"
                      onChange={(e) => {
                        setFile(e.target.files?.[0] || null);
                        setError('');
                      }}
                      accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
                    />
                    <p className="dep-evidence-hint">Optional — only choose a new file if you want to replace the current attachment.</p>
                  </div>
                )}

                <div className="dep-evidence-actions">
                  <button
                    type="button"
                    className="dep-evidence-btn-secondary"
                    onClick={() => {
                      setSuccess('');
                      exitEditMode();
                    }}
                    disabled={submitting}
                  >
                    Cancel edit
                  </button>
                  <button type="submit" className="dep-evidence-btn-primary" disabled={submitting || loadingEditEvidence}>
                    {submitting ? 'Saving…' : 'Save changes'}
                  </button>
                </div>
              </form>
            )}
          </>
        ) : (
          // ── Audit monitoring view ──
          <>
            {loadingRecs && (
              <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>
                Loading the recommendations for your department…
              </p>
            )}

            {!loadingRecs && recs.length === 0 && (
              <section className="dep-evidence-intro" style={{ textAlign: 'center' }}>
                <h2>No recommendations for your department yet</h2>
                <p className="dep-evidence-hint">
                  Once Internal Audit dispatches a recommendation to <strong>{userDepartment}</strong>, it will appear here
                  and you can submit implementation evidence.
                </p>
                <button type="button" className="dep-evidence-btn-secondary" onClick={() => navigate('/reports')}>
                  View recommendations in Reports
                </button>
              </section>
            )}

            {!loadingRecs && recs.length > 0 && (
              <>
                {/* Summary tiles */}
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
                        const canSubmit = canSubmitEvidence(r);
                        const isReturned = r.workflowStatus === 'RETURNED_BY_AUDITOR' || r.workflowStatus === 'RETURNED_TO_FOCAL_PERSON';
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
                              {r.workflowStatus === 'PROPOSED_TO_DIRECTOR' && (
                                <div className="am-stage-note">At director — you may still resubmit evidence</div>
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
                              {canSubmit && (
                                <button
                                  className={`am-btn ${isReturned ? 'am-btn-resubmit' : 'am-btn-submit'}`}
                                  onClick={() => openResponse(r)}
                                  title="Submit or resubmit implementation evidence"
                                >
                                  {isReturned ? 'Resubmit evidence' : 'Submit evidence'}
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
          </>
        )}

        {/* Evidence submission drawer */}
        {drawerOpen && selRec && (
          <div className="am-drawer" onClick={closeDrawer}>
            <div className="am-drawer-panel" onClick={(e) => e.stopPropagation()}>
              <div className="am-drawer-head">
                <div>
                  <h3 className="am-drawer-title">
                    {selRec.workflowStatus === 'RETURNED_BY_AUDITOR' || selRec.workflowStatus === 'RETURNED_TO_FOCAL_PERSON'
                      ? 'Resubmit evidence'
                      : 'Submit evidence'}
                  </h3>
                  <p className="am-drawer-sub">
                    {selRec.recommendationNumber} — {selRec.findingTitle || 'Untitled'}
                  </p>
                </div>
                <button type="button" className="am-drawer-close" onClick={closeDrawer} aria-label="Close">×</button>
              </div>

              <div className="am-drawer-body">
                <form className="dep-evidence-form" onSubmit={handleSubmit}>
                  {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}

                  {(() => {
                    const isReturned = selRec.workflowStatus === 'RETURNED_BY_AUDITOR' || selRec.workflowStatus === 'RETURNED_TO_FOCAL_PERSON';
                    if (!isReturned || !selRec.auditorReturnComment) return null;
                    return (
                      <div style={{ padding: '0.85rem 1rem', borderRadius: 8, background: 'var(--danger-bg)', border: '1.5px solid var(--danger)', borderLeft: '4px solid var(--danger)', marginBottom: '0.5rem' }}>
                        <div style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--danger)', textTransform: 'uppercase', letterSpacing: '0.04em', marginBottom: '0.35rem' }}>
                          Reason for return (from auditor)
                        </div>
                        <p style={{ margin: 0, color: 'var(--color-text)', fontSize: '0.9rem', whiteSpace: 'pre-wrap', lineHeight: 1.5 }}>{selRec.auditorReturnComment}</p>
                      </div>
                    );
                  })()}

                  <div className="dep-evidence-field">
                    <label htmlFor="implementationActivities">
                      Implementation activities <span className="dep-evidence-req">*</span>
                    </label>
                    <textarea
                      id="implementationActivities"
                      name="implementationActivities"
                      rows={4}
                      value={formData.implementationActivities}
                      onChange={handleChange}
                      required
                      placeholder="Describe activities implemented or work done that this evidence supports"
                    />
                  </div>

                  <div className="dep-evidence-field">
                    <label htmlFor="personCarriedOut">
                      Person who carried out the finding <span className="dep-evidence-req">*</span>
                    </label>
                    <input
                      id="personCarriedOut"
                      name="personCarriedOut"
                      type="text"
                      value={formData.personCarriedOut}
                      onChange={handleChange}
                      required
                      placeholder="Name or role of the person responsible"
                    />
                  </div>

                  <div className="dep-evidence-field">
                    <label htmlFor="detailDescription">
                      Detail description <span className="dep-evidence-req">*</span>
                    </label>
                    <textarea
                      id="detailDescription"
                      name="detailDescription"
                      rows={5}
                      value={formData.detailDescription}
                      onChange={handleChange}
                      required
                      placeholder="Describe the evidence and how it supports your department’s work"
                    />
                  </div>

                  <div className="dep-evidence-field">
                    <label htmlFor="comment">
                      Comment <span className="dep-evidence-req">*</span>
                    </label>
                    <textarea
                      id="comment"
                      name="comment"
                      rows={3}
                      value={formData.comment}
                      onChange={handleChange}
                      required
                      placeholder="Notes for the auditor who will validate this response"
                    />
                  </div>

                  <div className="dep-evidence-field">
                    <label htmlFor="evidenceFile">
                      Evidence file <span className="dep-evidence-req">*</span>
                    </label>
                    <input
                      id="evidenceFile"
                      type="file"
                      required
                      onChange={(e) => {
                        setFile(e.target.files?.[0] || null);
                        setError('');
                      }}
                      accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
                    />
                    <p className="dep-evidence-hint">PDF, Word, or image.</p>
                  </div>

                  <div className="dep-evidence-actions">
                    <button type="button" className="dep-evidence-btn-secondary" onClick={closeDrawer} disabled={submitting}>
                      Cancel
                    </button>
                    <button type="submit" className="dep-evidence-btn-primary" disabled={submitting}>
                      {submitting ? 'Submitting…' : 'Submit to auditor'}
                    </button>
                  </div>
                </form>
              </div>
            </div>
          </div>
        )}
      </main>

      <footer className="dep-evidence-footer">
        <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
      </footer>
    </Navbar>
  );
};

export default DepartmentEvidencePage;
