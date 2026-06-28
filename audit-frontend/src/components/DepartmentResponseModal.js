import React, { useState, useEffect } from 'react';
import { auditRecommendationService, evidenceService, departmentResponseService } from '../services/api';
import './DepartmentResponseModal.css';

/** Derive which audit team to show based on recommendationType */
function trackFromType(type) {
  if (!type) return 'IA';
  const t = String(type).toUpperCase();
  if (t.startsWith('QMS')) return 'QMS';
  return 'IA';
}

const TRACK_META = {
  IA:  { label: 'Internal Audit Team',  desc: 'IA / EA recommendations' },
  QMS: { label: 'QMS Auditor Team',     desc: 'QMS / ISO recommendations' },
};

const DepartmentResponseModal = ({ recommendationId, onClose, onSuccess, showToast }) => {
  const [formData, setFormData] = useState({
    implementationActivities: '',
    personCarriedOut: '',
    description: '',
    comment: '',
  });
  const [attachment, setAttachment] = useState(null);
  const [attachmentDescription, setAttachmentDescription] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [existingResponse, setExistingResponse] = useState(null);
  const [submissionTrack, setSubmissionTrack] = useState('IA');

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

  const loadExistingResponse = async () => {
    try {
      const data = await departmentResponseService.getByRecommendation(recommendationId);
      if (data) {
        setExistingResponse(data);
        setFormData({
          implementationActivities: data.implementationActivities || '',
          personCarriedOut: data.personCarriedOut || '',
          description: data.description || '',
          comment: data.comment || '',
        });
      }
    } catch (err) {
      console.error('Error loading existing response:', err);
    }
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({ ...prev, [name]: value }));
  };

  const handleFileChange = (e) => {
    setAttachment(e.target.files[0]);
  };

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
    setLoading(true);
    setError('');

    try {
      // Validate required fields
      if (!formData.implementationActivities.trim()) {
        throw new Error('Implementation activities are required');
      }
      if (!formData.personCarriedOut.trim()) {
        throw new Error('Person who carried out the finding is required');
      }
      if (!formData.description.trim()) {
        throw new Error('Description is required');
      }
      if (!formData.comment.trim()) {
        throw new Error('Comment is required');
      }
      if (!attachment) {
        throw new Error('An evidence file is required');
      }
      if (!attachmentDescription || !attachmentDescription.trim()) {
        throw new Error('Detail description for the evidence file is required');
      }

      // Save or update response
      await departmentResponseService.saveResponse(recommendationId, formData);

      // Upload attachment if provided
      if (attachment) {
        await evidenceService.uploadEvidence(recommendationId, attachment, attachmentDescription.trim());
      }

      // Submit to auditor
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

  return (
    <div className="drm-backdrop" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="drm-panel">
        <div className="drm-header">
          <h2>Submit Department Response</h2>
          <button className="drm-close-btn" onClick={onClose}>✕</button>
        </div>

        <form onSubmit={handleSubmit} className="drm-form">
          {error && <div className="drm-error">{error}</div>}

          {/* ── Track selector ── */}
          <div className="drm-field drm-track-field">
            <label className="drm-track-label">Submit to <span className="required">*</span></label>
            <p className="drm-track-hint">Confirm which audit team this response is for.</p>
            <div className="drm-track-options">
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
          </div>

          <div className="drm-field">
            <label htmlFor="implementationActivities">Implementation activities <span className="required">*</span></label>
            <textarea
              id="implementationActivities"
              name="implementationActivities"
              value={formData.implementationActivities}
              onChange={handleChange}
              rows="4"
              placeholder="Describe the activities carried out"
            />
          </div>

          <div className="drm-field">
            <label htmlFor="personCarriedOut">Person who carried out <span className="required">*</span></label>
            <input
              type="text"
              id="personCarriedOut"
              name="personCarriedOut"
              value={formData.personCarriedOut}
              onChange={handleChange}
              placeholder="Name or role of the person responsible"
            />
          </div>

          <div className="drm-field">
            <label htmlFor="description">
              Detail description <span className="required">*</span>
            </label>
            <textarea
              id="description"
              name="description"
              value={formData.description}
              onChange={handleChange}
              rows="3"
              placeholder="Describe the evidence and implementation"
              required
            />
          </div>

          <div className="drm-field">
            <label htmlFor="comment">
              Comment <span className="required">*</span>
            </label>
            <textarea
              id="comment"
              name="comment"
              value={formData.comment}
              onChange={handleChange}
              rows="3"
              placeholder="Comments for Internal Audit (required)"
              required
            />
          </div>

          <div className="drm-field">
            <label htmlFor="attachment">
              Evidence attachment <span className="required">*</span>
            </label>
            <input
              type="file"
              id="attachment"
              onChange={handleFileChange}
              accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
            />
            <small>Required. Auditors are notified when you submit. PDF, DOC, DOCX, JPG, PNG.</small>
          </div>

          <div className="drm-field">
            <label htmlFor="attachmentDescription">
              Detail description for file <span className="required">*</span>
            </label>
            <input
              type="text"
              id="attachmentDescription"
              value={attachmentDescription}
              onChange={(e) => setAttachmentDescription(e.target.value)}
              placeholder="Required only when a file is selected"
            />
          </div>

          <div className="drm-actions">
            <button type="button" className="btn-secondary" onClick={onClose} disabled={loading}>
              Cancel
            </button>
            <button type="button" className="btn-draft" onClick={handleSaveDraft} disabled={loading}>
              {loading ? 'Saving...' : 'Save Draft'}
            </button>
            <button type="submit" className="btn-primary" disabled={loading}>
              {loading ? 'Submitting...' : 'Submit to Auditor'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default DepartmentResponseModal;
