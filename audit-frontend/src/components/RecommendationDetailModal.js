import React, { useState, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { auditRecommendationService, evidenceService } from '../services/api';
import { statusColor } from '../styles/statusTokens';
import './RecommendationDetailModal.css';

// Helper: format enum strings like FULLY_IMPLEMENTED → Fully Implemented
const fmt = (str) =>
  str ? str.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()) : '—';

// Helper: format ISO dates
const fmtDate = (d) => {
  if (!d) return '—';
  const date = new Date(d);
  return isNaN(date) ? d : date.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
};

// Section wrapper
const Section = ({ title, icon, children }) => (
  <div className="rdm-section">
    <h3 className="rdm-section-title">
      <span className="rdm-section-icon">{icon}</span> {title}
    </h3>
    <div className="rdm-section-body">{children}</div>
  </div>
);

// Label/value pair
const Field = ({ label, value, wide }) => (
  <div className={`rdm-field${wide ? ' rdm-field--wide' : ''}`}>
    <span className="rdm-label">{label}</span>
    <span className="rdm-value">{value || '—'}</span>
  </div>
);

const RecommendationDetailModal = ({ recommendationId, onClose }) => {
  const [rec, setRec] = useState(null);
  const [attachments, setAttachments] = useState([]);
  const [attachmentsError, setAttachmentsError] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const load = async () => {
      try {
        setLoading(true);
        const data = await auditRecommendationService.getRecommendationById(recommendationId);
        setRec(data);

        try {
          const files = await evidenceService.getEvidence(recommendationId);
          setAttachments(files || []);
        } catch (attErr) {
          console.error('Failed to load attachments:', attErr);
          setAttachments([]);
          setAttachmentsError(attErr.message || 'Could not load attachments.');
        }
      } catch (err) {
        setError(err.message || 'Failed to load recommendation details.');
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [recommendationId]);

  // Close on backdrop click
  const handleBackdropClick = (e) => {
    if (e.target === e.currentTarget) onClose();
  };

  const modal = (
    <div className="rdm-backdrop" onClick={handleBackdropClick} role="dialog" aria-modal="true">
      <div className="rdm-panel">
        {/* ── Header ── */}
        <div className="rdm-header">
          <div className="rdm-header-left">
            <span className="rdm-chip">{rec?.recommendationNumber || '…'}</span>
            <div>
              <h2 className="rdm-title">{rec?.findingTitle || 'Recommendation Details'}</h2>
              <p className="rdm-subtitle">{rec?.responsibleDepartment || ''}</p>
            </div>
          </div>
          <button className="rdm-close-btn" onClick={onClose} aria-label="Close">✕</button>
        </div>

        {/* ── Body ── */}
        <div className="rdm-body">
          {loading && <div className="rdm-loading">Loading…</div>}
          {error  && <div className="rdm-error">{error}</div>}

          {!loading && !error && rec && (
            <>
              {/* ─── Director's Decision (always show if exists) ─── */}
              {rec.validationStatus && (
                <div className="rdm-director-decision">
                  <div className="rdm-director-badge" style={{ background: statusColor(rec.validationStatus) }}>
                    {fmt(rec.validationStatus)}
                  </div>
                  <div className="rdm-director-meta">
                    <span className="rdm-director-label">Director's Decision</span>
                    {rec.validatedByName && (
                      <span className="rdm-director-by">by {rec.validatedByName}</span>
                    )}
                    {rec.validatedAt && (
                      <span className="rdm-director-date">{fmtDate(rec.validatedAt)}</span>
                    )}
                  </div>
                  {rec.directorComment && (
                    <div className="rdm-director-comment-wrapper">
                      <span className="rdm-label">Action Plan</span>
                      <blockquote className="rdm-director-comment">
                        <span className="rdm-quote-icon">"</span>
                        {rec.directorComment}
                      </blockquote>
                    </div>
                  )}
                  {!rec.directorComment && (
                    <p className="rdm-no-comment">No comment was provided by the director.</p>
                  )}
                </div>
              )}

              {/* ─── Audit Information ─── */}
              <Section title="Audit Information" icon="📋">
                <Field label="Finding ID"            value={rec.recommendationNumber} />
                <Field label="Recommendation Type"   value={fmt(rec.recommendationType)} />
                <Field label="Audit Type"            value={rec.auditType} />
                <Field label="Created"               value={fmtDate(rec.createdAt)} />
                <Field label="Audit Engagement Title" value={rec.auditEngagementTitle} wide />
                <Field label="Report Title"          value={rec.reportTitle} wide />
                <Field label="Report Scope"          value={rec.reportScope} wide />
                <Field label="Audit Team"            value={rec.auditTeam} wide />
                <Field label="Auditor Follow-up"     value={rec.auditorFollowUp} wide />
                <Field label="Submission Date"       value={fmtDate(rec.submittedAt)} />
                <Field label="Initial Impl. Deadline" value={fmtDate(rec.initialDeadline)} />
                <Field label="Actual Implementation" value={fmtDate(rec.actualImplementationDate)} />
                <div className="rdm-field">
                  <span className="rdm-label">Deadline</span>
                  <span className="rdm-value">
                    {fmtDate(rec.deadline)}
                    {rec.deadline && !rec.actualImplementationDate &&
                     new Date(rec.deadline) < new Date() && (
                      <span style={{marginLeft: '8px', color: 'var(--danger)', fontWeight: '700', fontSize: '0.85rem'}}>
                        🚩 EXCEEDED
                      </span>
                    )}
                  </span>
                </div>
              </Section>

              {/* ─── Finding & Recommendation ─── */}
              <Section title="Finding & Recommendation" icon="🔍">
                <Field label="Audit Finding"         value={rec.findingTitle}                                      wide />
                <Field label="Description"           value={rec.findingDescription || rec.description}             wide />
                <Field label="Recommendation"        value={rec.recommendation}                                    wide />
                <Field label="Recommendation Detail" value={rec.recommendationDetail}                              wide />
                <Field label="Category"              value={rec.category} />
              </Section>

              {/* ─── Corrective Actions ─── */}
              {(rec.correctiveActions || (rec.activities && rec.activities.length > 0)) && (
                <Section title="Corrective Actions" icon="✅">
                  {rec.correctiveActions && (
                    <Field label="Corrective Actions" value={rec.correctiveActions} wide />
                  )}
                  {rec.activities && rec.activities.length > 0 && (
                    <div className="rdm-field rdm-field--wide">
                      <span className="rdm-label">Activity List</span>
                      <ol className="rdm-activity-list">
                        {rec.activities.map((a, i) => <li key={i}>{a}</li>)}
                      </ol>
                    </div>
                  )}
                </Section>
              )}

              {/* ─── Responsibility ─── */}
              <Section title="Responsibility & Timeline" icon="🏢">
                <Field label="Responsible Department"  value={rec.responsibleDepartment} />
                <Field label="Responsible Staff"       value={rec.responsibleStaff} />
                <Field label="Implementation Timeline" value={rec.implementationTimeline} wide />
              </Section>

              {/* ─── Implementation Status ─── */}
              <Section title="Implementation Status" icon="📊">
                <div className="rdm-field rdm-field--wide">
                  <span className="rdm-label">Status</span>
                  <span className={`rdm-impl-badge rdm-impl-${(rec.implementationStatus || '').toLowerCase()}`}>
                    {fmt(rec.implementationStatus) || 'Pending'}
                  </span>
                </div>
                {rec.implementationStatusJustification && (
                  <Field
                    label="Justification"
                    value={rec.implementationStatusJustification}
                    wide
                  />
                )}
              </Section>

              {/* ─── Attachments ─── */}
              {(attachments.length > 0 || attachmentsError) && (
                <Section title="Attachments" icon="📎">
                  {attachmentsError && (
                    <p className="rdm-att-error">⚠ {attachmentsError}</p>
                  )}
                  <div className="rdm-attachments">
                    {attachments.map((att) => (
                      <div key={att.id} className="rdm-attachment-item">
                        <span className="rdm-att-icon">📄</span>
                        <div className="rdm-att-info">
                          <span className="rdm-att-name">{att.fileName}</span>
                          {att.description && (
                            <span className="rdm-att-desc">{att.description}</span>
                          )}
                        </div>
                        <button
                          className="rdm-att-open-btn"
                          onClick={() => evidenceService.openFile(att.id)}
                          title="Open in new tab"
                        >
                          🔍 Open
                        </button>
                        <button
                          className="rdm-att-dl-btn"
                          onClick={() => evidenceService.downloadFile(att.id, att.fileName)}
                          title="Download file"
                        >
                          ⬇ Download
                        </button>
                      </div>
                    ))}
                  </div>
                </Section>
              )}
            </>
          )}
        </div>

        {/* ── Footer ── */}
        <div className="rdm-footer">
          <button className="rdm-footer-close" onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  );

  // Render via portal so the modal sits directly under <body>,
  // completely escaping any CSS variable cascade from the parent page.
  return createPortal(modal, document.body);
};

export default RecommendationDetailModal;

