import React, { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { evidenceService, auditRecommendationService, departmentResponseService } from '../services/api';
import NotificationBell from './NotificationBell';
import { getUserDepartment, getUserRole, logout } from '../utils/roleUtils';
import Navbar from './Navbar';
import './DepartmentEvidencePage.css';

const DepartmentEvidencePage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const editParam = searchParams.get('edit');

  const userDepartment = getUserDepartment() || '';
  const userRole = getUserRole();
  const [userEmail, setUserEmail] = useState('');
  const [sidebarHidden, setSidebarHidden] = useState(false);
  // Recommendations dispatched to this department that are awaiting a response.
  const [assignedRecs, setAssignedRecs] = useState([]);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [selectedRecId, setSelectedRecId] = useState('');
  const [formData, setFormData] = useState({
    implementationActivities: '',
    personCarriedOut: '',
    detailDescription: '',
    comment: '',
  });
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

  // Load the recommendations dispatched to this department that still need a response.
  // Departments can submit evidence ONLY against such a recommendation.
  const fetchAssignedRecs = async () => {
    if (!userDepartment) return;
    setLoadingRecs(true);
    try {
      const all = await auditRecommendationService.getAllRecommendations();
      const mine = (all || []).filter(
        (r) =>
          r.workflowStatus === 'ASSIGNED_TO_FOCAL_PERSON' ||
          r.workflowStatus === 'RETURNED_BY_AUDITOR'
      );
      setAssignedRecs(mine);
    } catch (e) {
      setAssignedRecs([]);
    } finally {
      setLoadingRecs(false);
    }
  };

  useEffect(() => {
    if (!editingId) fetchAssignedRecs();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [editingId, userDepartment]);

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
    setFormData({
      implementationActivities: '',
      personCarriedOut: '',
      detailDescription: '',
      comment: '',
    });
    setFile(null);
    setEditingLinked(false);
    setExistingFileName(null);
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

    // ── Create mode: submit a FORMAL, VALIDATABLE response for a recommendation
    //    dispatched to this department. This is the only way a department sends evidence. ──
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
      const rec = assignedRecs.find((r) => String(r.id) === String(selectedRecId));
      setSuccess(
        `Evidence submitted for ${rec ? rec.recommendationNumber : 'the recommendation'}. The auditor has been notified and will validate it, then forward it to the director.`
      );
      setFile(null);
      setSelectedRecId('');
      setFormData({
        implementationActivities: '',
        personCarriedOut: '',
        detailDescription: '',
        comment: '',
      });
      fetchAssignedRecs();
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

  const pageTitle = editingId ? (editingLinked ? 'Update sent evidence' : 'Edit pending evidence') : 'Submit department evidence';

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
        <section className="dep-evidence-intro">
          <h2>How this works</h2>
          <ol>
            <li>
              {editingId ? (
                <>Update the <strong>detail description</strong> and <strong>comment</strong> for this evidence item.</>
              ) : (
                <>
                  Pick the <strong>recommendation that was dispatched to your department</strong>, then provide your{' '}
                  <strong>implementation activities</strong>, <strong>who carried out the work</strong>, a{' '}
                  <strong>detail description</strong>, a <strong>comment</strong>, and optionally an <strong>evidence file</strong>.
                </>
              )}
            </li>
            <li>
              On submit, your response goes to the <strong>responsible auditor</strong> for validation. They either{' '}
              <strong>forward it to the director</strong> for final validation or <strong>return it</strong> to you to revise.
            </li>
            <li>
              You can only submit evidence for recommendations that have been <strong>assigned to your department</strong>.
              Track status and history any time in <strong>Reports</strong>.
            </li>
          </ol>
        </section>

        {noDepartmentMsg}

        {userDepartment && loadingEditEvidence && editingId && (
          <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>
            Loading evidence…
          </p>
        )}

        {userDepartment && !editingId && loadingRecs && (
          <p className="dep-evidence-hint" style={{ marginBottom: '1rem' }}>
            Loading the recommendations assigned to your department…
          </p>
        )}

        {userDepartment && !editingId && !loadingRecs && assignedRecs.length === 0 && (
          <section className="dep-evidence-intro" style={{ textAlign: 'center' }}>
            <h2>No recommendations assigned yet</h2>
            <p className="dep-evidence-hint">
              Your department has no recommendations awaiting evidence right now. Once Internal Audit dispatches a
              recommendation to <strong>{userDepartment}</strong>, it will appear here for you to submit evidence.
            </p>
            <button type="button" className="dep-evidence-btn-secondary" onClick={() => navigate('/reports')}>
              View your recommendations in Reports
            </button>
          </section>
        )}

        {userDepartment && !loadingEditEvidence && (editingId || (!loadingRecs && assignedRecs.length > 0)) && (
          <form className="dep-evidence-form" onSubmit={handleSubmit}>
            {error && <div className="dep-evidence-banner dep-evidence-banner-error">{error}</div>}
            {success && <div className="dep-evidence-banner dep-evidence-banner-success">{success}</div>}

            {!editingId && (
              <div className="dep-evidence-field">
                <label htmlFor="responseRec">
                  Recommendation you are responding to <span className="dep-evidence-req">*</span>
                </label>
                <p className="dep-evidence-hint" style={{ marginTop: 0 }}>
                  Only recommendations Internal Audit has dispatched to your department appear here.
                </p>
                <select
                  id="responseRec"
                  value={selectedRecId}
                  onChange={(e) => { setSelectedRecId(e.target.value); setError(''); setSuccess(''); }}
                  required
                  style={{ width: '100%', padding: '0.65rem 0.85rem', borderRadius: '8px', border: '1px solid var(--color-border-strong)', background: 'var(--color-surface)', color: 'var(--color-text)', fontSize: '0.95rem' }}
                >
                  <option value="">— Select a recommendation —</option>
                  {assignedRecs.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.recommendationNumber} — {r.findingTitle || 'Untitled'}
                      {r.workflowStatus === 'RETURNED_BY_AUDITOR' ? ' (returned for revision)' : ''}
                    </option>
                  ))}
                </select>
              </div>
            )}

            {!editingId && !selectedRecId && (
              <div className="dep-evidence-banner" style={{ background: 'var(--color-surface-alt)', borderColor: 'var(--color-border)', color: 'var(--color-text-secondary)', textAlign: 'center' }}>
                Select a recommendation above to continue.
              </div>
            )}

            {editingId && editingLinked && (
              <div className="dep-evidence-banner" style={{ background: 'var(--info-bg)', borderColor: 'var(--info-border)', color: 'var(--info-ink)' }}>
                This submission is <strong>linked to a recommendation</strong>. You can update the <strong>detail description</strong>{' '}
                and <strong>comment</strong> only. Implementation activities, responsible person, and the file stay as recorded.
              </div>
            )}

            {(editingId || selectedRecId) && <>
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
              <label htmlFor="detailDescription">
                Detail description {!editingId && <span className="dep-evidence-req">*</span>}
              </label>
              <p className="dep-evidence-hint" style={{ marginTop: 0 }}>
                {!editingId && 'Describe the evidence and how it shows the recommendation was implemented.'}
                {editingId && !editingLinked && 'Required unless you attach a file below (you may provide both).'}
                {editingLinked && 'You can refine how this evidence is described for auditors.'}
              </p>
              <textarea
                id="detailDescription"
                name="detailDescription"
                rows={5}
                value={formData.detailDescription}
                onChange={handleChange}
                required={!editingId}
                placeholder="Describe the evidence and how it supports your department’s work"
              />
            </div>

            <div className="dep-evidence-field">
              <label htmlFor="comment">
                Comment {!editingId ? <span className="dep-evidence-req">*</span> : '(optional)'}
              </label>
              <textarea
                id="comment"
                name="comment"
                rows={3}
                value={formData.comment}
                onChange={handleChange}
                required={!editingId}
                placeholder="Notes for the auditor who will validate this response"
              />
            </div>

            <div className="dep-evidence-field">
              <label htmlFor="evidenceFile">
                Evidence file {!editingId && <span className="dep-evidence-req">*</span>}
              </label>
              {!editingId && (
                <p className="dep-evidence-hint" style={{ marginTop: 0 }}>
                  Attach a supporting document for the auditor (required).
                </p>
              )}
              {editingId && !editingLinked && (
                <p className="dep-evidence-hint" style={{ marginTop: 0 }}>
                  Required unless you entered a detail description above (you may provide both). When editing, choose a new file only
                  if you want to replace the current attachment.
                </p>
              )}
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
              <input
                id="evidenceFile"
                type="file"
                disabled={editingLinked}
                onChange={(e) => {
                  setFile(e.target.files?.[0] || null);
                  setError('');
                }}
                accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
              />
              {!editingLinked && <p className="dep-evidence-hint">PDF, Word, or image.</p>}
            </div>

            <div className="dep-evidence-actions">
              {editingId && (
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
              )}
              <button
                type="submit"
                className="dep-evidence-btn-primary"
                disabled={submitting || loadingEditEvidence}
              >
                {submitting
                  ? editingId
                    ? 'Saving…'
                    : 'Submitting…'
                  : editingId
                    ? 'Save changes'
                    : 'Submit to auditor'}
              </button>
            </div>
            </>}
          </form>
        )}

        {userDepartment && (
          <section className="dep-evidence-intro" style={{ marginTop: '2rem' }}>
            <h2>Sent evidence</h2>
            <p className="dep-evidence-hint" style={{ marginBottom: '0.75rem' }}>
              This list moved to its own page. Click below to view all sent evidence, edit pending items, or update notes on linked
              items.
            </p>
            <button
              type="button"
              className="dep-evidence-btn-secondary"
              onClick={() => navigate('/department/sent-evidence')}
            >
              Open Sent Evidence
            </button>
          </section>
        )}
      </main>

      <footer className="dep-evidence-footer">
        <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
      </footer>
    </Navbar>
  );
};

export default DepartmentEvidencePage;
