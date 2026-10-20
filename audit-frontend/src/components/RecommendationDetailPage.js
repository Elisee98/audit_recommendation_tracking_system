import React, { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { auditRecommendationService, evidenceService } from '../services/api';
import { getUserRole, isAuditee, isAuditor, isManagementRole, isRecommendationDispatched } from '../utils/roleUtils';
import { ALL_DEPARTMENTS } from '../utils/departments';
import { fmtDate } from '../utils/dates';
import { formatResponsibleStaff } from '../utils/format';
import Toast, { useToast } from './Toast';
import ReassignModal from './ReassignModal';
import './DirectorReview.css';

// Format enum strings like FULLY_IMPLEMENTED -> Fully Implemented
const fmt = (str) =>
  str ? String(str).replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()) : '—';

const Row = ({ label, value }) => (
  <div className="info-item">
    <label>{label}:</label>
    <span style={{ color: 'var(--color-text)' }}>{value || '—'}</span>
  </div>
);

const WideRow = ({ label, value }) => (
  <div className="info-item full-width" style={{ marginTop: '0.75rem' }}>
    <label>{label}:</label>
    <p style={{ whiteSpace: 'pre-wrap', color: 'var(--color-text)' }}>{value || '—'}</p>
  </div>
);

const STATUS_COLORS = {
  FULLY_IMPLEMENTED: { bg: 'var(--success-bg)', fg: 'var(--success-ink)' },
  PARTIALLY_IMPLEMENTED: { bg: 'var(--warning-bg)', fg: 'var(--warning-ink)' },
  IN_PROGRESS: { bg: 'var(--info-bg)', fg: 'var(--info-ink)' },
  NOT_IMPLEMENTED: { bg: 'var(--danger-bg)', fg: 'var(--danger-ink)' },
  PENDING: { bg: 'var(--warning-bg)', fg: 'var(--warning-ink)' },
  NOT_APPLICABLE: { bg: 'var(--neutral-status-bg)', fg: 'var(--neutral-status-ink)' },
  BEYOND_RRA_MANAGEMENT_CONTROL: { bg: 'var(--neutral-status-bg)', fg: 'var(--neutral-status-ink)' },
};

const Pill = ({ value }) => {
  if (!value) return <span style={{ color: 'var(--color-text)' }}>—</span>;
  const c = STATUS_COLORS[value] || { bg: 'var(--neutral-status-bg)', fg: 'var(--neutral-status-ink)' };
  return (
    <span style={{ display: 'inline-block', padding: '0.35rem 0.9rem', borderRadius: '20px', background: c.bg, color: c.fg, fontWeight: 600, fontSize: '0.9rem' }}>
      {fmt(value)}
    </span>
  );
};

const RecommendationDetailPage = () => {
  const navigate = useNavigate();
  const { id } = useParams();
  const userRole = getUserRole();
  const [rec, setRec] = useState(null);
  const [attachments, setAttachments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [hiddenPreDispatch, setHiddenPreDispatch] = useState(false);
  const [reassignRec, setReassignRec] = useState(null);
  const { toasts, showToast, removeToast } = useToast();

  const loadRec = async () => {
    try {
      setLoading(true);
      setError('');
      setHiddenPreDispatch(false);
      const data = await auditRecommendationService.getRecommendationById(id);
      // Auditees must not see recommendations before they are officially dispatched.
      if (isAuditee(userRole) && !isRecommendationDispatched(data)) {
        setHiddenPreDispatch(true);
        setRec(null);
        return;
      }
      setRec(data);
      // Data-only visibility fix: creation-time uploads live in supporting_files,
      // department evidence lives in evidence. Merge both so review never shows
      // "No attachments" when files were already uploaded at create.
      try {
        const [ev, supporting] = await Promise.all([
          evidenceService.getEvidence(id).catch(() => []),
          evidenceService.getSupportingFiles(id).catch(() => []),
        ]);
        const norm = (list, source) => (Array.isArray(list) ? list : []).map((f) => ({ ...f, source: f.source || source }));
        setAttachments([...norm(ev, 'evidence'), ...norm(supporting, 'supporting-file')]);
      } catch {
        setAttachments([]);
      }
    } catch (e) {
      // Backend now returns 403 for pre-dispatch access by auditees; show a friendly notice instead.
      if (isAuditee(userRole)) {
        setHiddenPreDispatch(true);
      } else {
        setError(e.message || 'Failed to load recommendation details.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadRec();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, userRole]);

  const canEdit = isAuditor(userRole) && rec && rec.implementationStatus !== 'FULLY_IMPLEMENTED';
  const canReassign = (isAuditor(userRole) || isManagementRole(userRole)) && rec &&
    rec.workflowStatus === 'VALIDATED_BY_DIRECTOR' &&
    rec.validationStatus !== 'BEYOND_RRA_MANAGEMENT_CONTROL';

  return (
    <div className="director-review-container">
      <header className="director-header">
        <div className="header-content">
          <img
            src="/Logo.jpeg"
            alt="RRA Logo"
            className="header-logo"
            onClick={() => navigate('/home')}
            style={{ cursor: 'pointer' }}
            title="Home"
          />
          <div className="header-title">
            <h1>Recommendation Details</h1>
            <p>
              {rec?.recommendationNumber || ''}
              {rec?.responsibleDepartment ? ` — ${rec.responsibleDepartment}` : ''}
            </p>
          </div>
          <div style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap' }}>
            {canReassign && (
              <button
                className="btn-secondary"
                onClick={() => setReassignRec(rec)}
                title="Send a linked copy of this recommendation to another department"
              >
                ↗ Reassign
              </button>
            )}
            {canEdit && (
              <button
                className="btn-secondary"
                onClick={() => navigate(`/audit-entry/${rec.id}`)}
                title="Edit this recommendation"
              >
                ✎ Edit
              </button>
            )}
            <button className="btn-back" onClick={() => navigate(-1)}>← Back</button>
          </div>
        </div>
      </header>

      <main className="director-main">
        {loading && <div className="director-loading">Loading…</div>}
        {error && <div className="director-error">{error}</div>}

        {!loading && !error && hiddenPreDispatch && (
          <section className="director-section">
            <h2>Not Available</h2>
            <p style={{ color: 'var(--color-text-muted)', lineHeight: 1.7 }}>
              This recommendation has not yet been dispatched to your department. It will become
              visible here once the audit team officially dispatches it.
            </p>
          </section>
        )}

        {!loading && !error && !hiddenPreDispatch && rec && (
          <>
            {rec.findingTitle && (
              <section className="director-section">
                <h2>{rec.findingTitle}</h2>
                <div className="info-grid">
                  <Row label="Finding ID" value={rec.recommendationNumber} />
                  <Row label="Department" value={rec.responsibleDepartment} />
                </div>
              </section>
            )}

            {rec.validationStatus && (
              <section className="director-section">
                <h2>Director's Decision</h2>
                <div className="info-grid">
                  <div className="info-item">
                    <label>Decision:</label>
                    <span><Pill value={rec.validationStatus} /></span>
                  </div>
                  <Row label="Validated By" value={rec.validatedByName} />
                  <Row label="Date" value={fmtDate(rec.validatedAt)} />
                </div>
                {rec.directorComment && <WideRow label="Action Plan / Comment" value={rec.directorComment} />}
              </section>
            )}

            <section className="director-section">
              <h2>Audit Information</h2>
              <div className="info-grid">
                <Row label="Finding ID" value={rec.recommendationNumber} />
                <Row label="Recommendation Type" value={fmt(rec.recommendationType)} />
                <Row label="Audit Type" value={rec.auditType} />
                <Row label="Created" value={fmtDate(rec.createdAt)} />
                <Row label="Submission Date" value={fmtDate(rec.submittedAt)} />
                <Row label="Initial Impl. Deadline" value={fmtDate(rec.initialDeadline)} />
                <Row label="Deadline" value={fmtDate(rec.deadline)} />
                <Row label="Actual Implementation" value={fmtDate(rec.actualImplementationDate)} />
              </div>
              <WideRow label="Report Title" value={rec.reportTitle} />
              <WideRow label="Report Scope" value={rec.reportScope} />
              <WideRow label="Audit Team" value={rec.auditTeam} />
              <WideRow label="Auditor Follow-up" value={rec.auditorFollowUp} />
            </section>

            <section className="director-section">
              <h2>Finding &amp; Recommendation</h2>
              <WideRow label="Audit Finding" value={rec.findingTitle} />
              <WideRow label="Description" value={rec.findingDescription || rec.description} />
              <WideRow label="Recommendation" value={rec.recommendation} />
              <WideRow label="Recommendation Detail" value={rec.recommendationDetail} />
              <div className="info-grid">
                <Row label="Category" value={rec.category} />
              </div>
            </section>

            {(rec.correctiveActions || (rec.activities && rec.activities.length > 0)) && (
              <section className="director-section">
                <h2>Corrective Actions</h2>
                {rec.correctiveActions && <WideRow label="Corrective Actions" value={rec.correctiveActions} />}
                {rec.activities && rec.activities.length > 0 && (
                  <div className="info-item full-width" style={{ marginTop: '0.75rem' }}>
                    <label>Activity List:</label>
                    <ol style={{ color: 'var(--color-text)', paddingLeft: '1.5rem', lineHeight: 1.7 }}>
                      {rec.activities.map((a, i) => (
                        <li key={i}>{a}</li>
                      ))}
                    </ol>
                  </div>
                )}
              </section>
            )}

            <section className="director-section">
              <h2>Responsibility &amp; Timeline</h2>
              <div className="info-grid">
                <Row label="Responsible Department" value={rec.responsibleDepartment} />
                <Row label="Responsible Auditor" value={formatResponsibleStaff(rec.responsibleStaff)} />
                <Row label="Focal Person" value={rec.assignedFocalPerson || rec.assignedImplementingStaff || '—'} />
              </div>
              <WideRow label="Implementation Timeline" value={rec.implementationTimeline} />
            </section>

            <section className="director-section">
              <h2>Implementation Status</h2>
              <div className="info-item">
                <label>Status:</label>
                <span><Pill value={rec.implementationStatus} /></span>
              </div>
              {rec.implementationStatusJustification && (
                <WideRow label="Justification" value={rec.implementationStatusJustification} />
              )}
            </section>

            <section className="director-section">
              <h2>Attachments</h2>
              {attachments.length === 0 ? (
                <p style={{ color: 'var(--color-text-muted)' }}>No attachments uploaded for this recommendation.</p>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                  {attachments.map((att) => (
                    <div
                      key={att.id}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: '1rem',
                        background: 'var(--color-surface)',
                        border: '1px solid var(--color-border)',
                        borderRadius: '10px',
                        padding: '0.85rem 1rem',
                        flexWrap: 'wrap',
                      }}
                    >
                      <span
                        style={{
                          display: 'inline-flex',
                          width: 40,
                          height: 40,
                          borderRadius: 8,
                          background: 'var(--brand-50)',
                          alignItems: 'center',
                          justifyContent: 'center',
                          flexShrink: 0,
                        }}
                      >
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="var(--color-primary)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                          <polyline points="14 2 14 8 20 8"></polyline>
                        </svg>
                      </span>
                      <div style={{ flex: 1, minWidth: '180px' }}>
                        <div style={{ fontWeight: 600, color: 'var(--color-text)' }}>{att.fileName}</div>
                        {att.description && (
                          <div style={{ fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>{att.description}</div>
                        )}
                      </div>
                      <button
                        onClick={() => (att.source === 'supporting-file'
                          ? evidenceService.openSupportingFile(att.id, att.fileName)
                          : evidenceService.openFile(att.id, att.fileName))}
                        style={{ padding: '0.5rem 1.1rem', borderRadius: '8px', border: 'none', background: 'var(--color-primary)', color: 'var(--color-on-primary)', fontWeight: 600, fontSize: '0.85rem', cursor: 'pointer' }}
                      >
                        View
                      </button>
                      <button
                        onClick={() => (att.source === 'supporting-file'
                          ? evidenceService.downloadSupportingFile(att.id, att.fileName)
                          : evidenceService.downloadFile(att.id, att.fileName))}
                        style={{ padding: '0.5rem 1.1rem', borderRadius: '8px', border: '1px solid var(--color-border-strong)', background: 'var(--color-surface)', color: 'var(--color-primary)', fontWeight: 600, fontSize: '0.85rem', cursor: 'pointer' }}
                      >
                        Download
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </section>

            <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: '2rem' }}>
              <button className="btn-back" onClick={() => navigate(-1)}>← Back</button>
            </div>
          </>
        )}
      </main>

      <Toast toasts={toasts} remove={removeToast} />
      <ReassignModal
        rec={reassignRec}
        departments={ALL_DEPARTMENTS}
        showToast={showToast}
        onClose={() => setReassignRec(null)}
        onReassigned={() => loadRec()}
      />
    </div>
  );
};

export default RecommendationDetailPage;
