import React, { useState, useEffect, useCallback } from 'react';
import { auditRecommendationService, evidenceService, departmentResponseService } from '../services/api';
import { IMPL_OPTIONS, requiresJustification } from '../utils/implementationStatus';
import './DepartmentResponseModal.css';

/** Derive which audit team to show based on recommendationType */
function trackFromType(type) {
  if (!type) return 'IA';
  const t = String(type).toUpperCase();
  if (t.startsWith('QMS')) return 'QMS';
  return 'IA';
}

const TRACK_META = {
  IA:  { label: 'Internal Audit Team',  desc: 'IA / EA / OAG recommendations' },
  QMS: { label: 'QMS Auditor Team',     desc: 'QMS / ISO recommendations' },
};

const MAX_FILE_BYTES = 25 * 1024 * 1024;
const formatBytes = (bytes) => {
  if (!bytes && bytes !== 0) return '';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
};

const DepartmentResponseModal = ({ recommendationId, onClose, onSuccess, showToast }) => {
  const [formData, setFormData] = useState({
    implementationActivities: '',
    personCarriedOut: '',
    description: '',
    comment: '',
    departmentClaimedStatus: '',
    departmentClaimedStatusJustification: '',
  });
  const [attachments, setAttachments] = useState([]);
  const [attachmentDescription, setAttachmentDescription] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submissionTrack, setSubmissionTrack] = useState('IA');
  const [dragging, setDragging] = useState(false);
  const [touchedSubmit, setTouchedSubmit] = useState(false);

  useEffect(() => {
    loadExistingResponse();
    loadRecommendationTrack();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [recommendationId]);

  const loadRecommendationTrack = async () => {
    try {
      const rec = await auditRecommendationService.getRecommendationById(recommendationId);
      if (rec && rec.recommendationType) {
        setSubmissionTrack(trackFromType(rec.recommendationType));
      }
    } catch (err) {
      // silently ignore — default track stays 'IA'
    }
  };

  const loadExistingResponse = useCallback(async () => {
    try {
      const data = await departmentResponseService.getByRecommendation(recommendationId);
      if (data) {
        setFormData({
          implementationActivities: data.implementationActivities || '',
          personCarriedOut: data.personCarriedOut || '',
          description: data.description || '',
          comment: data.comment || '',
          departmentClaimedStatus: data.departmentClaimedStatus || '',
          departmentClaimedStatusJustification: data.departmentClaimedStatusJustification || '',
        });
      }
    } catch (err) {
      console.error('Error loading existing response:', err);
    }
  }, [recommendationId]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({ ...prev, [name]: value }));
    if (touchedSubmit) {
      setFieldErrors(prev => (prev[name] ? { ...prev, [name]: undefined } : prev));
    }
  };

  const applyFiles = (fileList) => {
    const incoming = Array.from(fileList || []);
    if (incoming.length === 0) return;
    const valid = [];
    let rejected = false;
    incoming.forEach((file) => {
      if (file.size > MAX_FILE_BYTES) { rejected = true; return; }
      valid.push(file);
    });
    setAttachments((prev) => [...prev, ...valid]);
    if (rejected) {
      setFieldErrors(prev => ({ ...prev, attachment: 'Each file must be 25 MB or smaller.' }));
    } else {
      setFieldErrors(prev => ({ ...prev, attachment: undefined }));
    }
  };

  const handleFileChange = (e) => {
    applyFiles(e.target.files);
    e.target.value = '';
  };

  const onDrop = (e) => {
    e.preventDefault();
    setDragging(false);
    applyFiles(e.dataTransfer.files);
  };

  const removeAttachment = (index) => {
    setAttachments((prev) => prev.filter((_, i) => i !== index));
  };

  /** Client-side rules for submitting. Draft saving deliberately stays permissive. */
  const validateForSubmit = () => {
    const errs = {};
    if (!formData.implementationActivities.trim()) {
      errs.implementationActivities = 'Describe the activities you carried out.';
    }
    if (!formData.personCarriedOut.trim()) {
      errs.personCarriedOut = 'Name the person or team who carried out the work.';
    }
    if (!formData.description.trim()) {
      errs.description = 'Describe the evidence you are submitting.';
    }
    if (!formData.departmentClaimedStatus) {
      errs.departmentClaimedStatus = 'Choose the assessment that best matches your progress.';
    }
    if (requiresJustification(formData.departmentClaimedStatus)
      && !formData.departmentClaimedStatusJustification.trim()) {
      errs.departmentClaimedStatusJustification = 'Explain what has been done and what remains.';
    }
    if (attachments.length === 0) {
      errs.attachment = 'Attach at least one evidence file.';
    }
    if (attachments.length > 0 && !attachmentDescription.trim()) {
      errs.attachmentDescription = 'Describe what the attached file shows.';
    }
    return errs;
  };

  const completedCount = [
    formData.implementationActivities.trim(),
    formData.personCarriedOut.trim(),
    formData.description.trim(),
    formData.comment.trim(),
    formData.departmentClaimedStatus,
    requiresJustification(formData.departmentClaimedStatus)
      ? formData.departmentClaimedStatusJustification.trim()
      : true,
    attachments.length > 0,
    attachments.length > 0 ? attachmentDescription.trim() : true,
  ].filter(Boolean).length;
  const totalCount = 8;
  const progressPct = Math.round((completedCount / totalCount) * 100);
  const allComplete = completedCount === totalCount;

  const handleSaveDraft = async () => {
    setLoading(true);
    setError('');
    try {
      await departmentResponseService.saveResponse(recommendationId, formData);
      if (showToast) showToast({ type: 'success', message: 'Draft saved successfully!' });
      loadExistingResponse();
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setTouchedSubmit(true);
    const errs = validateForSubmit();
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) {
      setError('Please complete the highlighted fields before submitting.');
      const firstKey = Object.keys(errs)[0];
      const el = document.getElementById(firstKey);
      if (el && el.focus) el.focus();
      return;
    }

    setLoading(true);
    setError('');
    try {
      await departmentResponseService.saveResponse(recommendationId, formData);

      if (attachments.length > 0) {
        await evidenceService.uploadEvidenceMultiple(recommendationId, attachments, attachmentDescription.trim());
      }

      await departmentResponseService.submitToAuditor(recommendationId);

      if (showToast) showToast({ type: 'success', message: 'Response submitted successfully to Internal Auditor!' });
      if (onSuccess) onSuccess();
      onClose();
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const err = (key) => (touchedSubmit ? fieldErrors[key] : undefined);

  return (
    <div className="drm-backdrop" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="drm-panel" role="dialog" aria-modal="true" aria-labelledby="drm-title">
        <div className="drm-header">
          <div>
            <h2 id="drm-title">Submit Department Response</h2>
            <p className="drm-header-sub">
              Tell Internal Audit what was done, how far it has progressed, and attach the proof.
            </p>
          </div>
          <button type="button" className="drm-close-btn" onClick={onClose} aria-label="Close">✕</button>
        </div>

        <div className="drm-progress" aria-hidden="true">
          <div className="drm-progress-bar">
            <span style={{ width: `${progressPct}%` }} />
          </div>
          <span className="drm-progress-text">
            {allComplete ? 'Ready to submit' : `${completedCount} of ${totalCount} completed`}
          </span>
        </div>

        <form onSubmit={handleSubmit} className="drm-form" noValidate>
          {error && (
            <div className="drm-error" role="alert">
              <span aria-hidden="true">⚠</span>
              <span>{error}</span>
            </div>
          )}

          {/* ── 1. Routing ── */}
          <section className="drm-section">
            <h3 className="drm-section-title"><span className="drm-step">1</span> Where this is going</h3>
            <div className="drm-track-options" role="radiogroup" aria-label="Submit to">
              {Object.entries(TRACK_META).map(([key, meta]) => (
                <label key={key} className={`drm-track-option${submissionTrack === key ? ' selected' : ''}`}>
                  <input
                    type="radio"
                    name="drm-track"
                    value={key}
                    checked={submissionTrack === key}
                    onChange={() => setSubmissionTrack(key)}
                  />
                  <span>
                    <strong>{meta.label}</strong>
                    <span className="drm-track-desc"> — {meta.desc}</span>
                  </span>
                </label>
              ))}
            </div>
          </section>

          {/* ── 2. What was done ── */}
          <section className="drm-section">
            <h3 className="drm-section-title"><span className="drm-step">2</span> What your department did</h3>

            <div className={`drm-field${err('implementationActivities') ? ' has-error' : ''}`}>
              <label htmlFor="implementationActivities">Implementation activities <span className="required">*</span></label>
              <textarea
                id="implementationActivities"
                name="implementationActivities"
                value={formData.implementationActivities}
                onChange={handleChange}
                rows="4"
                placeholder="e.g. Reconciled payroll records for Q1–Q3 and corrected 42 mismatched entries"
                aria-invalid={!!err('implementationActivities')}
              />
              {err('implementationActivities') && <span className="drm-field-error">{err('implementationActivities')}</span>}
            </div>

            <div className={`drm-field${err('personCarriedOut') ? ' has-error' : ''}`}>
              <label htmlFor="personCarriedOut">Person or team who carried it out <span className="required">*</span></label>
              <input
                type="text"
                id="personCarriedOut"
                name="personCarriedOut"
                value={formData.personCarriedOut}
                onChange={handleChange}
                placeholder="e.g. HR Operations Team"
                aria-invalid={!!err('personCarriedOut')}
              />
              {err('personCarriedOut') && <span className="drm-field-error">{err('personCarriedOut')}</span>}
            </div>

            <div className={`drm-field${err('description') ? ' has-error' : ''}`}>
              <label htmlFor="description">Detail description <span className="required">*</span></label>
              <textarea
                id="description"
                name="description"
                value={formData.description}
                onChange={handleChange}
                rows="3"
                placeholder="Summarise the evidence and how it demonstrates the recommendation was addressed"
                aria-invalid={!!err('description')}
              />
              {err('description') && <span className="drm-field-error">{err('description')}</span>}
            </div>

            <div className={`drm-field${err('comment') ? ' has-error' : ''}`}>
              <label htmlFor="comment">Comment for Internal Audit <span className="drm-optional">optional</span></label>
              <textarea
                id="comment"
                name="comment"
                value={formData.comment}
                onChange={handleChange}
                rows="2"
                placeholder="Anything the auditor should know, or any outstanding obstacles"
                aria-invalid={!!err('comment')}
              />
              {err('comment') && <span className="drm-field-error">{err('comment')}</span>}
            </div>
          </section>

          {/* ── 3. Assessment ── */}
          <section className="drm-section">
            <h3 className="drm-section-title"><span className="drm-step">3</span> Department Implementation Assessment</h3>
            <p className="drm-section-hint">
              Your own view of progress. Internal Audit will record their independent verdict after reviewing your evidence.
            </p>

            <div
              className={`drm-choice-grid${err('departmentClaimedStatus') ? ' has-error' : ''}`}
              role="radiogroup"
              aria-label="Department Implementation Assessment"
              aria-invalid={!!err('departmentClaimedStatus')}
            >
              {IMPL_OPTIONS.map((opt) => (
                <label
                  key={opt.value}
                  className={`drm-choice${formData.departmentClaimedStatus === opt.value ? ' selected' : ''}`}
                >
                  <input
                    type="radio"
                    name="departmentClaimedStatus"
                    value={opt.value}
                    checked={formData.departmentClaimedStatus === opt.value}
                    onChange={handleChange}
                  />
                  <span className="drm-choice-dot" style={{ background: opt.color }} aria-hidden="true" />
                  <span className="drm-choice-body">
                    <strong>{opt.label}</strong>
                    <span className="drm-choice-desc">{opt.desc}</span>
                  </span>
                </label>
              ))}
            </div>
            {err('departmentClaimedStatus') && <span className="drm-field-error">{err('departmentClaimedStatus')}</span>}

            <div className={`drm-field${err('departmentClaimedStatusJustification') ? ' has-error' : ''}`}>
              <label htmlFor="departmentClaimedStatusJustification">
                Justification / work carried out
                {requiresJustification(formData.departmentClaimedStatus)
                  ? <span className="required">*</span> : <span className="drm-optional">optional</span>}
              </label>
              <textarea
                id="departmentClaimedStatusJustification"
                name="departmentClaimedStatusJustification"
                value={formData.departmentClaimedStatusJustification}
                onChange={handleChange}
                rows="3"
                placeholder="e.g. 3 of 5 payroll controls remediated. The remaining 2 await board approval in November."
                required={requiresJustification(formData.departmentClaimedStatus)}
                aria-invalid={!!err('departmentClaimedStatusJustification')}
              />
              <small>
                {requiresJustification(formData.departmentClaimedStatus)
                  ? 'Required because your assessment is not Fully Implemented — explain what is done and what remains.'
                  : 'Not required for Fully Implemented, but it helps the auditor.'}
              </small>
              {err('departmentClaimedStatusJustification')
                && <span className="drm-field-error">{err('departmentClaimedStatusJustification')}</span>}
            </div>
          </section>

          {/* ── 4. Evidence ── */}
          <section className="drm-section">
            <h3 className="drm-section-title"><span className="drm-step">4</span> Supporting evidence</h3>
            <p className="drm-section-hint">
              Auditors are notified as soon as you submit. Accepted: PDF, DOC, DOCX, JPG, PNG — up to 25 MB.
            </p>

            <div className={`drm-field${err('attachment') ? ' has-error' : ''}`}>
              <label htmlFor="attachment">Evidence attachment <span className="required">*</span></label>
              <div
                className={`drm-dropzone${dragging ? ' dragging' : ''}`}
                onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
                onDragLeave={() => setDragging(false)}
                onDrop={onDrop}
              >
                <input
                  type="file"
                  id="attachment"
                  multiple
                  onChange={handleFileChange}
                  accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
                />
                <span className="drm-dropzone-hint">
                  <strong>Drop files here</strong> or click to browse — you can attach more than one
                </span>
              </div>
              {attachments.length > 0 && (
                <div className="drm-filelist">
                  {attachments.map((file, index) => (
                    <div className="drm-filecard" key={`${file.name}-${index}`}>
                      <span className="drm-fileicon" aria-hidden="true">📄</span>
                      <span className="drm-filemeta">
                        <span className="drm-filename" title={file.name}>{file.name}</span>
                        <span className="drm-filesize">{formatBytes(file.size)}</span>
                      </span>
                      <button
                        type="button"
                        className="drm-fileclear"
                        onClick={() => removeAttachment(index)}
                        aria-label={`Remove ${file.name}`}
                      >
                        ✕
                      </button>
                    </div>
                  ))}
                </div>
              )}
              {err('attachment') && <span className="drm-field-error">{err('attachment')}</span>}
            </div>

            <div className={`drm-field${err('attachmentDescription') ? ' has-error' : ''}`}>
              <label htmlFor="attachmentDescription">What does the file show? <span className="required">*</span></label>
              <input
                type="text"
                id="attachmentDescription"
                value={attachmentDescription}
                onChange={(e) => {
                  setAttachmentDescription(e.target.value);
                  if (touchedSubmit) {
                    setFieldErrors(prev => ({ ...prev, attachmentDescription: undefined }));
                  }
                }}
                placeholder="e.g. Payroll reconciliation report, pages 1–4"
                aria-invalid={!!err('attachmentDescription')}
              />
              {err('attachmentDescription') && <span className="drm-field-error">{err('attachmentDescription')}</span>}
            </div>
          </section>

          <div className="drm-actions">
            <span className="drm-actions-hint">
              {allComplete ? 'All required details captured.' : 'You can save a draft and finish later.'}
            </span>
            <div className="drm-actions-buttons">
              <button type="button" className="btn-secondary" onClick={onClose} disabled={loading}>
                Cancel
              </button>
              <button type="button" className="btn-draft" onClick={handleSaveDraft} disabled={loading}>
                {loading ? 'Saving…' : 'Save draft'}
              </button>
              <button type="submit" className="btn-primary" disabled={loading}>
                {loading ? 'Submitting…' : 'Submit to auditor'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};

export default DepartmentResponseModal;
