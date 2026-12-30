import React, { useState, useEffect, useCallback } from 'react';
import { evidenceService } from '../services/api';
import './EvidenceUpload.css';

// Roles that upload as the auditor/director side. These files are shown as the "Appendix".
// Files uploaded by the auditee (DEPARTMENTAL_STAFF or unknown uploader) are shown as "Evidence of Implementation".
const AUDITOR_ROLES = new Set(['INTERNAL_AUDITOR', 'QMS_AUDITOR', 'DIRECTOR_IA', 'TEAM_LEADER_QMS']);

const isAuditorUpload = (evidence) => AUDITOR_ROLES.has(evidence.uploadedByRole);

const EvidenceUpload = ({ recommendationId, onUploadSuccess, readOnly = false }) => {
  const [files, setFiles] = useState([]);
  const [description, setDescription] = useState('');
  const [evidenceList, setEvidenceList] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadEvidence = useCallback(async () => {
    try {
      const evidence = await evidenceService.getEvidence(recommendationId);
      setEvidenceList(evidence);
    } catch {
      // Evidence list stays empty on failure
    }
  }, [recommendationId]);

  useEffect(() => {
    loadEvidence();
  }, [loadEvidence]);

  const handleFileChange = (e) => {
    setFiles(Array.from(e.target.files || []));
    setError('');
    setSuccess('');
  };

  const removeFile = (index) => {
    setFiles((prev) => prev.filter((_, i) => i !== index));
  };

  const handleUpload = async (e) => {
    e.preventDefault();
    if (files.length === 0) {
      setError('Please select at least one file');
      return;
    }

    setLoading(true);
    setError('');
    setSuccess('');

    try {
      await evidenceService.uploadEvidenceMultiple(recommendationId, files, description);
      setSuccess(`Evidence uploaded successfully${files.length > 1 ? ` (${files.length} files)` : ''}`);
      setFiles([]);
      setDescription('');
      document.getElementById('file-input').value = '';
      loadEvidence();
      if (onUploadSuccess) {
        onUploadSuccess();
      }
    } catch (err) {
      setError(err.message || 'Failed to upload evidence');
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (evidenceId) => {
    if (!window.confirm('Are you sure you want to delete this evidence?')) {
      return;
    }

    try {
      await evidenceService.deleteEvidence(evidenceId);
      loadEvidence();
      setSuccess('Evidence deleted successfully');
    } catch (err) {
      setError(err.message || 'Failed to delete evidence');
    }
  };

  const formatFileSize = (bytes) => {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return Math.round(bytes / Math.pow(k, i) * 100) / 100 + ' ' + sizes[i];
  };

  const getUserEmail = () => localStorage.getItem('userEmail');

  const auditeeEvidence = evidenceList.filter((e) => !isAuditorUpload(e));
  const auditorEvidence = evidenceList.filter((e) => isAuditorUpload(e));

  const renderEvidenceItem = (evidence) => (
    <div key={evidence.id} className="evidence-item">
      <div className="evidence-info">
        <div className="evidence-name">{evidence.fileName}</div>
        <div className="evidence-meta">
          <span>{formatFileSize(evidence.fileSize)}</span>
          <span>•</span>
          <span>{new Date(evidence.uploadedAt).toLocaleDateString()}</span>
          <span>•</span>
          <span>Uploaded by: {evidence.uploadedBy}</span>
        </div>
        {evidence.description && (
          <div className="evidence-description">{evidence.description}</div>
        )}
      </div>
      <div className="evidence-actions">
        <button
          onClick={() => evidenceService.openFile(evidence.id, evidence.fileName)}
          className="btn-view"
        >
          View
        </button>
        {!readOnly && evidence.uploadedBy === getUserEmail() && (
          <button
            onClick={() => handleDelete(evidence.id)}
            className="btn-delete"
          >
            Delete
          </button>
        )}
      </div>
    </div>
  );

  return (
    <div className="evidence-upload-container">
      {!readOnly && (
        <>
          <h3>Evidence of Implementation</h3>

          {error && <div className="alert alert-error">{error}</div>}
          {success && <div className="alert alert-success">{success}</div>}

          <form onSubmit={handleUpload} className="evidence-upload-form">
            <div className="form-group">
              <label htmlFor="file-input">Upload Files</label>
              <input
                id="file-input"
                type="file"
                multiple
                onChange={handleFileChange}
                className="file-input"
                disabled={loading}
              />
              {files.length > 0 && (
                <ul className="file-name">
                  {files.map((f, i) => (
                    <li key={`${f.name}-${i}`}>
                      <span>Selected: {f.name}</span>
                      <button type="button" onClick={() => removeFile(i)} aria-label={`Remove ${f.name}`}>✕</button>
                    </li>
                  ))}
                </ul>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="description">Description/Purpose of Document</label>
              <textarea
                id="description"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Describe the purpose of this document and what it demonstrates..."
                rows={3}
                disabled={loading}
              />
            </div>

            <button type="submit" className="btn-primary" disabled={loading || files.length === 0}>
              {loading ? 'Uploading...' : 'Upload Evidence'}
            </button>
          </form>
        </>
      )}

      {evidenceList.length === 0 && (
        <div className="evidence-list">
          <h4>Evidence of Implementation</h4>
          <div className="evidence-items">
            <div className="evidence-item">
              <div className="evidence-info">
                <div className="evidence-name">No evidence uploaded yet</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {auditorEvidence.length > 0 && (
        <div className="evidence-list">
          <h4>Appendix — Auditor Submission ({auditorEvidence.length})</h4>
          <div className="evidence-items">
            {auditorEvidence.map((evidence) => renderEvidenceItem(evidence))}
          </div>
        </div>
      )}

      {auditeeEvidence.length > 0 && (
        <div className="evidence-list">
          <h4>Evidence of Implementation ({auditeeEvidence.length})</h4>
          <div className="evidence-items">
            {auditeeEvidence.map((evidence) => renderEvidenceItem(evidence))}
          </div>
        </div>
      )}
    </div>
  );
};

export default EvidenceUpload;

