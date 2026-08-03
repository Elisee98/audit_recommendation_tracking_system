import React, { useState, useEffect } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { auditRecommendationService, evidenceService, dashboardService } from '../services/api';
import EvidenceUpload from './EvidenceUpload';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import { isManagementRole, getDirectorTitle, getUserRole, trackForRole } from '../utils/roleUtils';
import Navbar from './Navbar';
import './DirectorReview.css';

// Statuses the director should see/act on in the queue. Anything awaiting the
// auditor's first validation stays hidden until the auditor forwards it.
const DIRECTOR_QUEUE_STATUSES = new Set([
  'PENDING_DISPATCH',
  'PROPOSED_TO_DIRECTOR',
  'RETURNED_TO_AUDITOR',
  'VALIDATED_BY_DIRECTOR',
]);

const DirectorReview = () => {
  const navigate = useNavigate();
  const { id } = useParams();
  const [searchParams] = useSearchParams();
  // When arriving via the "Dispatch" entry point (?view=dispatch), open straight
  // onto the dispatch queue so directors/QMS leaders see exactly what to dispatch.
  const arrivedForDispatch = searchParams.get('view') === 'dispatch';
  const [recommendations, setRecommendations] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [selectedRec, setSelectedRec] = useState(null);
  const [selectedStatus, setSelectedStatus] = useState('');
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [userRole, setUserRole] = useState(null);
  const [userEmail, setUserEmail] = useState('');
  const [directorTitle, setDirectorTitle] = useState('');
  const { toasts, showToast, removeToast } = useToast();
  const [filterStatus, setFilterStatus] = useState(arrivedForDispatch ? 'DISPATCH' : 'ALL');
  const [filterDepartment, setFilterDepartment] = useState('ALL');
  const [dispatchDepartment, setDispatchDepartment] = useState('');
  const [returnReason, setReturnReason] = useState('');
  const [showReturnForm, setShowReturnForm] = useState(false);
  const [sortField, setSortField] = useState('uploadedAt');
  const [sortDir, setSortDir] = useState('desc');
  const [page, setPage] = useState(1);
  const [searchQuery, setSearchQuery] = useState('');
  const PAGE_SIZE = 5;

  useEffect(() => {
    const role = getUserRole();
    const email = localStorage.getItem('userEmail');
    setUserRole(role);
    setUserEmail(email || '');
    setDirectorTitle(getDirectorTitle(role));

    // Only directors/QMS team leaders/commissioners can access this page
    if (!role || !isManagementRole(role)) {
      navigate('/home');
      return;
    }

    if (id) {
      fetchSingleRecommendation(id);
    } else {
      fetchRecommendations();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const fetchSingleRecommendation = async (recId) => {
    try {
      setLoading(true);
      const data = await auditRecommendationService.getRecommendationById(recId);
      setSelectedRec(data);
      setSelectedStatus(data.validationStatus || '');
    } catch (err) {
      setError(err.message || 'Failed to load recommendation');
    } finally {
      setLoading(false);
    }
  };

  const fetchRecommendations = async () => {
    try {
      setLoading(true);
      setError('');
      const role = getUserRole();
      const qmsTrack = trackForRole(role) === 'QMS';
      const data = await auditRecommendationService.getAllRecommendations();
      // Directors only see their own track's recommendations
      const filtered = (data || []).filter((r) => {
        const t = (r.recommendationType || '').toUpperCase();
        return qmsTrack ? t.startsWith('QMS') : !t.startsWith('QMS');
      });
      setRecommendations(filtered);
    } catch (err) {
      setError(err.message || 'Failed to load recommendations');
    } finally {
      setLoading(false);
    }
  };

  const handleReviewClick = async (rec) => {
    setSelectedRec(rec);
    setSelectedStatus(rec.validationStatus || '');
    setComment('');
    setDispatchDepartment(rec.responsibleDepartment || '');
    setReturnReason('');
    setShowReturnForm(false);
  };

  const handleReturnToAuditor = async (rec) => {
    if (!returnReason.trim()) {
      showToast({ type: 'warning', message: 'Reason required', subMessage: 'Please provide a reason for returning this recommendation.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.updateWorkflowStatus(rec.id, {
        workflowStatus: 'RETURNED_TO_AUDITOR',
        comment: returnReason,
      });
      showToast({ type: 'success', message: 'Returned to auditor', subMessage: `${rec.recommendationNumber} has been returned for revision.` });
      setSelectedRec(null);
      setShowReturnForm(false);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Return failed', subMessage: err.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleDispatch = async (rec) => {
    if (!rec.responsibleDepartment) {
      showToast({ type: 'error', message: 'No department set', subMessage: 'The auditor must set a responsible department before dispatch.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.dispatchToDepartment(rec.id);
      showToast({ type: 'success', message: 'Dispatched to department', subMessage: `${rec.recommendationNumber} is now with ${rec.responsibleDepartment}.` });
      setSelectedRec(null);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Dispatch failed', subMessage: err.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusUpdate = async () => {
    if (!selectedStatus) {
      showToast({ type: 'warning', message: 'No status selected', subMessage: 'Please choose a validation status before submitting.' });
      return;
    }
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Comment required', subMessage: 'Please add a comment explaining your validation decision.' });
      return;
    }

    try {
      setSubmitting(true);
      await auditRecommendationService.updateWorkflowStatus(selectedRec.id, {
        workflowStatus: 'VALIDATED_BY_DIRECTOR',
        validationStatus: selectedStatus,
        comment: comment,
      });
      showToast({ type: 'success', message: 'Validation submitted', subMessage: 'The audit team has been notified of your decision.' });
      setSelectedRec(null);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Validation failed', subMessage: err.message || 'Please try again or contact support.' });
    } finally {
      setSubmitting(false);
    }
  };

  const departments = [...new Set(recommendations.map((r) => r.responsibleDepartment).filter(Boolean))].sort();

  const ALL_DEPARTMENTS = [
    'Commissioner General Office (CG Office)',
    'Domestic Taxes Department (DTD)',
    'Customs Services Department (CSD)',
    'Finance Department (FIND)',
    'Information Technology & Digital Transformation Department (ITDTD)',
    'Legal Services and Board Affairs Department (LSBAD)',
    'Strategy and Risk Analysis Department (SRAD)',
    'Internal audit and Integrity Department (IAID)',
    'Administration and Logistics Division (ALD)',
    'Human Resource (HR)',
    'Strategic Intelligence and Investigation Division (SIID)',
    'Taxpayer Service and Communication Division (TPS)',
    'Taxpayer Audit Division (TAD)',
    'Provincial and Decentralized Revenue Division (PDRD)',
    'Debt Management Division (DMD)',
    'Registration, filing and Payment Division (RFPD)',
    'Tax Control and Operational Support Division (TCOSD)',
    'Customs Operations Divisions (COD)',
    'Customs Operations Support Division (COSD)',
    'Single Project Implementation Unit (SPIU)',
    'Compliance Risk Analysis and Data Analytics Division (CRADAD)',
    'Planning, Research and Statistics Division (PRSD)',
    'Revenue Accounting Division (RAD)',
  ];

  const getFilteredSorted = () => {
    let list = [...recommendations];

    // Search filter
    if (searchQuery.trim()) {
      const query = searchQuery.toLowerCase();
      list = list.filter((r) =>
        r.recommendationNumber?.toLowerCase().includes(query) ||
        r.findingTitle?.toLowerCase().includes(query) ||
        r.recommendation?.toLowerCase().includes(query) ||
        r.responsibleDepartment?.toLowerCase().includes(query) ||
        r.auditType?.toLowerCase().includes(query)
      );
    }

    // Status filter
    if (filterStatus === 'ALL') list = list.filter((r) => DIRECTOR_QUEUE_STATUSES.has(r.workflowStatus));
    else if (filterStatus === 'DISPATCH') list = list.filter((r) => r.workflowStatus === 'PENDING_DISPATCH');
    else if (filterStatus === 'PENDING') list = list.filter((r) => r.workflowStatus === 'PROPOSED_TO_DIRECTOR');
    else if (filterStatus === 'RETURNED') list = list.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR');
    else if (filterStatus === 'VALIDATED') list = list.filter((r) => !!r.validationStatus);

    // Department filter
    if (filterDepartment !== 'ALL') list = list.filter((r) => r.responsibleDepartment === filterDepartment);

    // Sort
    list.sort((a, b) => {
      let av = a[sortField] || '';
      let bv = b[sortField] || '';
      if (sortField === 'deadline' || sortField === 'uploadedAt' || sortField === 'submittedAt' || sortField === 'validatedAt') {
        av = av ? new Date(av).getTime() : 0;
        bv = bv ? new Date(bv).getTime() : 0;
        return sortDir === 'asc' ? av - bv : bv - av;
      }
      av = av.toString().toLowerCase();
      bv = bv.toString().toLowerCase();
      if (av < bv) return sortDir === 'asc' ? -1 : 1;
      if (av > bv) return sortDir === 'asc' ? 1 : -1;
      return 0;
    });

    return list;
  };

  const filteredSorted = getFilteredSorted();
  const totalPages = Math.max(1, Math.ceil(filteredSorted.length / PAGE_SIZE));
  const pagedRecommendations = filteredSorted.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);

  const handleSort = (field) => {
    if (sortField === field) setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'));
    else { setSortField(field); setSortDir('asc'); }
    setPage(1);
  };

  const SortIcon = ({ field }) => {
    if (sortField !== field) return <span style={{ color: 'var(--color-text-muted)', marginLeft: 4 }}>↕</span>;
    return <span style={{ color: 'var(--color-primary)', marginLeft: 4 }}>{sortDir === 'asc' ? '↑' : '↓'}</span>;
  };

  const pendingCount = recommendations.filter((r) => !r.validationStatus).length;
  const pendingDispatchCount = recommendations.filter((r) => r.workflowStatus === 'PENDING_DISPATCH').length;
  const awaitingValidationCount = recommendations.filter((r) => r.workflowStatus === 'PROPOSED_TO_DIRECTOR').length;
  const returnedCount = recommendations.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR').length;

  const getFileIcon = (fileType) => {
    if (!fileType) return '📎';
    if (fileType.startsWith('image/')) return '🖼️';
    if (fileType === 'application/pdf') return '📄';
    if (fileType.includes('word') || fileType.includes('document')) return '📝';
    if (fileType.includes('excel') || fileType.includes('spreadsheet')) return '📊';
    if (fileType.includes('zip') || fileType.includes('rar')) return '🗜️';
    return '📎';
  };

  const formatFileSize = (bytes) => {
    if (!bytes) return '';
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  };

  const getStatusLabel = (status) => {
    const map = {
      FULLY_IMPLEMENTED: 'Fully Implemented',
      PARTIALLY_IMPLEMENTED: 'Partially Implemented',
      NOT_APPLICABLE: 'Not Applicable',
      BEYOND_RRA_MANAGEMENT_CONTROL: 'Beyond RRA Management Control',
    };
    return map[status] || status?.replace(/_/g, ' ');
  };

  // Loading state before role is determined
  if (!userRole) {
    return <div className="director-review-container"><div className="director-loading">Loading...</div></div>;
  }

  // Detail view for a single recommendation
  if (selectedRec) {
    return (
      <div className="director-review-container">
        <Toast toasts={toasts} remove={removeToast} />
        <header className="director-header">
          <div className="header-content">
            <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
            <div className="header-title">
              <h1>Director Validation</h1>
              <p>Rwanda Revenue Authority — {directorTitle}</p>
            </div>
            <div style={{ display: 'flex', gap: '1rem', alignItems: 'center' }}>
              <NotificationBell userEmail={userEmail} />
              <button className="btn-back" onClick={() => setSelectedRec(null)}>← Back to List</button>
            </div>
          </div>
        </header>

        <main className="director-main">
          <section className="director-section">
            <h2>Audit Information</h2>
            <div className="info-grid">
              <div className="info-item">
                <label>Recommendation No.:</label>
                <span>{selectedRec.recommendationNumber}</span>
              </div>
              <div className="info-item">
                <label>Audit Type:</label>
                <span>{selectedRec.auditType}</span>
              </div>
              <div className="info-item">
                <label>Audit Team:</label>
                <span>{selectedRec.auditTeam}</span>
              </div>
              <div className="info-item">
                <label>Report Title:</label>
                <span>{selectedRec.reportTitle}</span>
              </div>
            </div>
          </section>

          <section className="director-section">
            <h2>Finding Details</h2>
            <div className="info-item full-width">
              <label>Finding Title:</label>
              <p>{selectedRec.findingTitle}</p>
            </div>
            <div className="info-item full-width" style={{ marginTop: '1rem' }}>
              <label>Finding Description:</label>
              <p>{selectedRec.findingDescription || selectedRec.description}</p>
            </div>
            <div className="info-item full-width" style={{ marginTop: '1rem' }}>
              <label>Recommendation:</label>
              <p>{selectedRec.recommendation}</p>
            </div>
          </section>

          <section className="director-section">
            <h2>Implementation Details</h2>
            <div className="info-grid">
              <div className="info-item">
                <label>Responsible Department:</label>
                <span>{selectedRec.responsibleDepartment}</span>
              </div>
              <div className="info-item">
                <label>Deadline:</label>
                <span>{selectedRec.deadline ? new Date(selectedRec.deadline).toLocaleDateString() : 'N/A'}</span>
              </div>
              <div className="info-item">
                <label>Current Implementation Status:</label>
                <span className={`status-badge status-${selectedRec.implementationStatus?.toLowerCase()}`}>
                  {selectedRec.implementationStatus?.replace(/_/g, ' ')}
                </span>
              </div>
            </div>
            {selectedRec.correctiveActions && (
              <div className="info-item full-width" style={{ marginTop: '1rem' }}>
                <label>Corrective Actions:</label>
                <p>{selectedRec.correctiveActions}</p>
              </div>
            )}
          </section>

          {/* Attachments & Evidence Section (Read-only for Directors) */}
          <section className="director-section">
            <EvidenceUpload
              recommendationId={selectedRec.id}
              readOnly={true}
              onUploadSuccess={() => {
                console.log('Evidence refreshed');
              }}
            />
          </section>

          {selectedRec.workflowStatus === 'PENDING_DISPATCH' ? (
            <section className="director-section status-selection">
              <h2>Dispatch to Department</h2>
              <p style={{ color: 'var(--color-text-secondary)', marginBottom: '1.25rem' }}>
                Confirm the responsible department and dispatch the recommendation. The department cannot see it until you dispatch.
              </p>
              <div style={{ marginBottom: '1.25rem' }}>
                <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
                  Responsible Department
                </label>
                <div style={{
                  padding: '0.65rem 0.9rem', borderRadius: '8px',
                  border: '2px solid var(--color-primary)',
                  fontSize: '0.9rem', color: 'var(--color-text)', background: 'var(--color-surface-alt)',
                  fontWeight: 600,
                }}>
                  {selectedRec.responsibleDepartment || '— Not set —'}
                </div>
                <p style={{ margin: '0.35rem 0 0', fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                  Department is set by the auditor and cannot be changed during dispatch.
                </p>
              </div>

              <div style={{ display: 'flex', gap: '1rem', alignItems: 'center', marginBottom: '1.5rem' }}>
                <button
                  className="btn-submit"
                  onClick={() => handleDispatch(selectedRec)}
                  disabled={submitting || !selectedRec.responsibleDepartment}
                >
                  {submitting ? 'Dispatching...' : `Dispatch to ${selectedRec.responsibleDepartment || '…'}`}
                </button>
                <button
                  onClick={() => setShowReturnForm((v) => !v)}
                  disabled={submitting}
                  style={{
                    padding: '0.65rem 1.4rem', borderRadius: '8px',
                    border: '2px solid var(--warning)',
                    background: showReturnForm ? 'var(--warning)' : 'transparent',
                    color: showReturnForm ? '#fff' : 'var(--warning)',
                    cursor: 'pointer', fontWeight: 600, fontSize: '0.9rem', transition: 'all 0.2s',
                  }}
                >
                  ↩ Return to Auditor
                </button>
              </div>

              {showReturnForm && (
                <div style={{ padding: '1.25rem', background: 'color-mix(in srgb, var(--warning) 8%, var(--color-surface))', borderRadius: '10px', border: '2px solid var(--warning)', marginTop: '0.5rem' }}>
                  <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.5rem', color: 'var(--color-text)' }}>
                    Reason for returning <span style={{ color: 'var(--danger)' }}>*</span>
                  </label>
                  <textarea
                    value={returnReason}
                    onChange={(e) => setReturnReason(e.target.value)}
                    rows={3}
                    placeholder="Explain what needs to be corrected before dispatch..."
                    style={{
                      width: '100%', padding: '0.6rem 0.85rem', borderRadius: '8px',
                      border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                      color: 'var(--color-text)', background: 'var(--color-surface)', resize: 'vertical',
                      boxSizing: 'border-box',
                    }}
                  />
                  <button
                    onClick={() => handleReturnToAuditor(selectedRec)}
                    disabled={submitting || !returnReason.trim()}
                    style={{
                      marginTop: '0.75rem', padding: '0.6rem 1.4rem', borderRadius: '8px',
                      border: 'none', background: 'var(--warning)', color: '#fff',
                      cursor: 'pointer', fontWeight: 700, fontSize: '0.9rem',
                    }}
                  >
                    {submitting ? 'Returning...' : 'Confirm Return to Auditor'}
                  </button>
                </div>
              )}
            </section>
          ) : selectedRec.workflowStatus === 'PROPOSED_TO_DIRECTOR' ? (
          <section className="director-section status-selection">
            <h2>Director / Team Leader QMS Validation</h2>
            <p style={{ color: 'var(--color-text-secondary)', marginBottom: '1.5rem' }}>
              Validate the implementation status of this audit recommendation:
            </p>

            <div className="validation-options">
              {[
                { value: 'FULLY_IMPLEMENTED', label: 'Fully Implemented', color: 'var(--success)', desc: 'All corrective actions completed and evidence confirmed.' },
                { value: 'PARTIALLY_IMPLEMENTED', label: 'Partially Implemented', color: 'var(--warning)', desc: 'Some corrective actions completed; further work remains.' },
                { value: 'NOT_APPLICABLE', label: 'Not Applicable', color: 'var(--brand-400)', desc: 'The recommendation no longer applies.' },
                { value: 'BEYOND_RRA_MANAGEMENT_CONTROL', label: 'Beyond RRA Management Control', color: 'var(--danger)', desc: 'Implementation is outside the authority of RRA management.' },
              ].map((opt) => (
                <label
                  key={opt.value}
                  className={`validation-option ${selectedStatus === opt.value ? 'selected' : ''}`}
                  style={{ borderColor: selectedStatus === opt.value ? opt.color : 'var(--color-border-strong)' }}
                >
                  <input
                    type="radio"
                    name="validationStatus"
                    value={opt.value}
                    checked={selectedStatus === opt.value}
                    onChange={(e) => setSelectedStatus(e.target.value)}
                  />
                  <div className="option-content">
                    <span className="option-label" style={{ color: opt.color }}>{opt.label}</span>
                    <span className="option-desc">{opt.desc}</span>
                  </div>
                </label>
              ))}
            </div>

            <div className="comment-field" style={{ marginTop: '1.5rem' }}>
              <label htmlFor="directorComment">Comment / Justification <span style={{ color: 'var(--danger)' }}>*</span></label>
              <textarea
                id="directorComment"
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                className="comment-textarea"
                rows="4"
                placeholder="Provide your justification for this validation status..."
              />
            </div>

            <div style={{ display: 'flex', gap: '1rem', alignItems: 'flex-start', flexWrap: 'wrap', marginTop: '1rem' }}>
              <button
                className="btn-submit"
                onClick={handleStatusUpdate}
                disabled={submitting || !selectedStatus || !comment.trim()}
                style={{ flex: 'none' }}
              >
                {submitting ? 'Submitting...' : 'Submit Validation'}
              </button>
              <button
                onClick={() => setShowReturnForm((v) => !v)}
                disabled={submitting}
                style={{
                  padding: '0.65rem 1.4rem', borderRadius: '8px',
                  border: '2px solid var(--warning)',
                  background: showReturnForm ? 'var(--warning)' : 'transparent',
                  color: showReturnForm ? '#fff' : 'var(--warning)',
                  cursor: 'pointer', fontWeight: 600, fontSize: '0.9rem', transition: 'all 0.2s',
                }}
              >
                ↩ Return to Auditor
              </button>
            </div>

            {showReturnForm && (
              <div style={{ padding: '1.25rem', background: 'color-mix(in srgb, var(--warning) 8%, var(--color-surface))', borderRadius: '10px', border: '2px solid var(--warning)', marginTop: '1rem' }}>
                <p style={{ margin: '0 0 0.75rem', fontSize: '0.88rem', color: 'var(--color-text-secondary)' }}>
                  The recommendation will be returned to the auditor. Use the comment box above as your return reason, or add a separate note below.
                </p>
                <textarea
                  value={returnReason}
                  onChange={(e) => setReturnReason(e.target.value)}
                  rows={3}
                  placeholder="Explain what needs to be revised before final validation..."
                  style={{
                    width: '100%', padding: '0.6rem 0.85rem', borderRadius: '8px',
                    border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                    color: 'var(--color-text)', background: 'var(--color-surface)', resize: 'vertical',
                    boxSizing: 'border-box',
                  }}
                />
                <button
                  onClick={() => handleReturnToAuditor(selectedRec)}
                  disabled={submitting || !returnReason.trim()}
                  style={{
                    marginTop: '0.75rem', padding: '0.6rem 1.4rem', borderRadius: '8px',
                    border: 'none', background: 'var(--warning)', color: '#fff',
                    cursor: 'pointer', fontWeight: 700, fontSize: '0.9rem',
                  }}
                >
                  {submitting ? 'Returning...' : 'Confirm Return to Auditor'}
                </button>
              </div>
            )}
          </section>
          ) : (
            <section className="director-section status-selection">
              <h2>Final Validation</h2>
              <p style={{ color: 'var(--color-text-secondary)' }}>
                This recommendation is at stage <strong>{(selectedRec.workflowStatus || '').replace(/_/g, ' ')}</strong>
                {selectedRec.workflowStatus === 'VALIDATED_BY_DIRECTOR'
                  ? ' — it has been finally validated.'
                  : ' and is not awaiting your action yet (it is with the department or auditor).'}
              </p>
            </section>
          )}
        </main>
      </div>
    );
  }

  // List view
  return (
    <Navbar activePage="director-review">
    <div className="director-review-container">
      <Toast toasts={toasts} remove={removeToast} />
      <header className="director-header">
        <div className="header-content">
          <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
          <div className="header-title">
            <h1>Audit Recommendation Tracking System (ARTS)</h1>
            <p>Rwanda Revenue Authority — {directorTitle}</p>
          </div>
          <div style={{ display: 'flex', gap: '1rem', alignItems: 'center' }}>
            <NotificationBell userEmail={userEmail} />
            <button className="btn-back" onClick={() => navigate('/home')}>← Home</button>
          </div>
        </div>
      </header>

      <main className="director-main">
        {/* Summary Cards */}
        <div className="director-summary-cards" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(250px, 1fr))', gap: '1.5rem', marginBottom: '2rem' }}>
          <div
            className="director-summary-card"
            onClick={() => { setFilterStatus('DISPATCH'); setPage(1); }}
            title="Show recommendations awaiting dispatch"
            style={{ borderLeft: '5px solid var(--color-primary)', background: filterStatus === 'DISPATCH' ? 'var(--brand-50)' : 'var(--color-surface)', padding: '1.5rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)', cursor: 'pointer', outline: filterStatus === 'DISPATCH' ? '2px solid var(--color-primary)' : 'none' }}
          >
            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-primary)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.5rem' }}>Pending Dispatch</div>
            <div className="summary-value" style={{ color: 'var(--color-primary)', fontSize: '2.5rem', fontWeight: 700, lineHeight: 1 }}>{pendingDispatchCount}</div>
            <div style={{ fontSize: '0.72rem', color: 'var(--color-text-muted)', marginTop: '0.35rem', fontWeight: 600 }}>Click to dispatch →</div>
          </div>
          <div className="director-summary-card" style={{ borderLeft: '5px solid var(--warning)', background: 'var(--color-surface)', padding: '1.5rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--warning)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.5rem' }}>Awaiting Final Validation</div>
            <div className="summary-value" style={{ color: 'var(--warning)', fontSize: '2.5rem', fontWeight: 700, lineHeight: 1 }}>{awaitingValidationCount}</div>
          </div>
          <div className="director-summary-card" style={{ borderLeft: '5px solid var(--success)', background: 'var(--color-surface)', padding: '1.5rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--success)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.5rem' }}>Validated</div>
            <div className="summary-value" style={{ color: 'var(--success)', fontSize: '2.5rem', fontWeight: 700, lineHeight: 1 }}>{recommendations.length - pendingCount}</div>
          </div>
          <div className="director-summary-card" style={{ borderLeft: '5px solid var(--color-primary)', background: 'var(--color-surface)', padding: '1.5rem', borderRadius: '12px', boxShadow: '0 2px 8px rgba(0,0,0,0.08)' }}>
            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-heading)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.5rem' }}>Total</div>
            <div className="summary-value" style={{ color: 'var(--color-primary)', fontSize: '2.5rem', fontWeight: 700, lineHeight: 1 }}>{recommendations.length}</div>
          </div>
        </div>

        {loading && <div className="director-loading">Loading recommendations...</div>}
        {error && <div className="director-error">{error}</div>}

        {!loading && !error && (
          <section className="director-section">
            <h2 style={{ marginBottom: '0.5rem' }}>
              {filterStatus === 'DISPATCH' ? 'Dispatch to Departments'
                : filterStatus === 'PENDING' ? 'Awaiting Final Validation'
                : filterStatus === 'VALIDATED' ? 'Validated Recommendations'
                : 'All Audit Recommendations'}
            </h2>
            {filterStatus === 'DISPATCH' && (
              <p style={{ margin: '0 0 1.5rem', color: 'var(--color-text-secondary)', fontSize: '0.9rem' }}>
                These recommendations were submitted by auditors and are waiting for you to dispatch them to the
                responsible department. Click <strong>Dispatch</strong>, confirm the department, and the department
                will then see the recommendation and can submit evidence.
              </p>
            )}

            {/* Search Bar */}
            <div style={{ marginBottom: '1rem' }}>
              <input
                type="text"
                placeholder="Search by ID, title, department, or audit type..."
                value={searchQuery}
                onChange={(e) => { setSearchQuery(e.target.value); setPage(1); }}
                style={{
                  width: '100%',
                  padding: '0.65rem 1.2rem',
                  borderRadius: '10px',
                  border: '2px solid var(--color-border)',
                  fontSize: '0.9rem',
                  transition: 'all 0.2s',
                }}
                onFocus={(e) => { e.target.style.borderColor = 'var(--color-primary)'; e.target.style.boxShadow = '0 0 0 3px rgba(25,118,210,0.1)'; }}
                onBlur={(e) => { e.target.style.borderColor = 'var(--color-border)'; e.target.style.boxShadow = 'none'; }}
              />
            </div>

            {/* Filters Row */}
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '1rem', alignItems: 'center', marginBottom: '1.5rem', padding: '1rem', background: 'var(--color-surface-alt)', borderRadius: '10px' }}>
              {/* Status filter */}
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.4rem' }}>
                <label style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.5px' }}>Status</label>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  {[
                    { key: 'ALL',             label: 'All' },
                    { key: 'DISPATCH',        label: `Pending Dispatch (${pendingDispatchCount})` },
                    { key: 'PENDING',         label: `Awaiting Validation (${awaitingValidationCount})` },
                    { key: 'RETURNED',        label: `Returned (${returnedCount})` },
                    { key: 'VALIDATED',       label: 'Validated' },
                  ].map(({ key, label }) => (
                    <button
                      key={key}
                      onClick={() => { setFilterStatus(key); setPage(1); }}
                      style={{
                        padding: '0.4rem 1rem',
                        borderRadius: '8px',
                        border: '2px solid',
                        borderColor: filterStatus === key ? 'var(--color-primary)' : 'var(--color-border-strong)',
                        background: filterStatus === key ? 'var(--color-primary)' : 'var(--color-surface)',
                        color: filterStatus === key ? 'var(--color-on-primary)' : 'var(--color-text-secondary)',
                        cursor: 'pointer',
                        fontWeight: 600,
                        fontSize: '0.82rem',
                        transition: 'all 0.2s',
                        whiteSpace: 'nowrap',
                      }}
                    >
                      {label}
                    </button>
                  ))}
                </div>
              </div>

              {/* Department filter */}
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.4rem', minWidth: '200px' }}>
                <label style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.5px' }}>Department</label>
                <select
                  value={filterDepartment}
                  onChange={(e) => { setFilterDepartment(e.target.value); setPage(1); }}
                  style={{ padding: '0.5rem 0.75rem', borderRadius: '8px', border: '2px solid var(--color-border-strong)', fontSize: '0.85rem', color: 'var(--color-text)', background: 'var(--color-surface)', cursor: 'pointer', fontWeight: 500 }}
                >
                  <option value="ALL">All Departments</option>
                  {departments.map((d) => (
                    <option key={d} value={d}>{d}</option>
                  ))}
                </select>
              </div>

              {/* Sort by (dates first) */}
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.4rem', minWidth: '210px' }}>
                <label style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.5px' }}>Sort by</label>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <select
                    value={sortField}
                    onChange={(e) => { setSortField(e.target.value); setPage(1); }}
                    style={{ padding: '0.5rem 0.6rem', borderRadius: '8px', border: '2px solid var(--color-border-strong)', fontSize: '0.85rem', color: 'var(--color-text)', background: 'var(--color-surface)', cursor: 'pointer', fontWeight: 500 }}
                  >
                    <option value="uploadedAt">Uploaded date</option>
                    <option value="deadline">Deadline</option>
                    <option value="submittedAt">Submitted date</option>
                    <option value="validatedAt">Validated date</option>
                    <option value="recommendationNumber">Finding ID</option>
                    <option value="findingTitle">Title</option>
                  </select>
                  <select
                    value={sortDir}
                    onChange={(e) => { setSortDir(e.target.value); setPage(1); }}
                    style={{ padding: '0.5rem 0.6rem', borderRadius: '8px', border: '2px solid var(--color-border-strong)', fontSize: '0.85rem', color: 'var(--color-text)', background: 'var(--color-surface)', cursor: 'pointer', fontWeight: 500 }}
                  >
                    <option value="desc">Newest first</option>
                    <option value="asc">Oldest first</option>
                  </select>
                </div>
              </div>

              {/* Results count */}
              <div style={{ marginLeft: 'auto', textAlign: 'right' }}>
                <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', textTransform: 'uppercase', letterSpacing: '0.5px', marginBottom: '0.2rem' }}>Results</div>
                <div style={{ fontSize: '1.1rem', fontWeight: 700, color: 'var(--color-text)' }}>
                  {filteredSorted.length} <span style={{ fontSize: '0.8rem', fontWeight: 500, color: 'var(--color-text-muted)' }}>of {recommendations.length}</span>
                </div>
              </div>
            </div>

            {filteredSorted.length === 0 ? (
              <div style={{ textAlign: 'center', padding: '4rem 2rem', background: 'var(--color-surface-alt)', borderRadius: '12px', border: '2px dashed var(--color-border-strong)' }}>
                <svg width="44" height="44" viewBox="0 0 24 24" fill="none" stroke="var(--color-text-muted)" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" style={{ marginBottom: '1rem' }}>
                  <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                  <polyline points="14 2 14 8 20 8"></polyline>
                </svg>
                <div style={{ fontSize: '1.1rem', fontWeight: 600, color: 'var(--color-text-secondary)', marginBottom: '0.5rem' }}>
                  {filterStatus === 'DISPATCH' ? 'Nothing awaiting dispatch right now' : 'No recommendations found'}
                </div>
                <div style={{ fontSize: '0.9rem', color: 'var(--color-text-muted)' }}>
                  {filterStatus === 'DISPATCH'
                    ? 'When an auditor submits a new recommendation, it will appear here for you to dispatch to the department.'
                    : 'Try adjusting your search or filters'}
                </div>
              </div>
            ) : (
              <>
                <div className="recommendations-table" style={{ overflowX: 'auto', borderRadius: '12px', border: '2px solid var(--color-border)' }}>
                  <table>
                    <thead>
                      <tr>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('recommendationNumber')}>
                          ID <SortIcon field="recommendationNumber" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('findingTitle')}>
                          Finding Title <SortIcon field="findingTitle" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('responsibleDepartment')}>
                          Department <SortIcon field="responsibleDepartment" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('deadline')}>
                          Deadline <SortIcon field="deadline" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('uploadedAt')}>
                          Uploaded Date <SortIcon field="uploadedAt" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('workflowStatus')}>
                          Stage <SortIcon field="workflowStatus" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('implementationStatus')}>
                          Implementation Status <SortIcon field="implementationStatus" />
                        </th>
                        <th style={{ cursor: 'pointer' }} onClick={() => handleSort('validationStatus')}>
                          Validation Status <SortIcon field="validationStatus" />
                        </th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pagedRecommendations.map((rec) => (
                        <tr key={rec.id}>
                          <td>{rec.recommendationNumber}</td>
                          <td>{rec.findingTitle}</td>
                          <td>{rec.responsibleDepartment}</td>
                          <td>{rec.deadline ? new Date(rec.deadline).toLocaleDateString() : 'N/A'}</td>
                          <td>{rec.uploadedAt ? new Date(rec.uploadedAt).toLocaleDateString() : 'N/A'}</td>
                          <td>
                            <span className="status-badge" style={{ background: 'var(--neutral-status-bg)', color: 'var(--neutral-status-ink)' }}>
                              {(rec.workflowStatus || '').replace(/_/g, ' ') || '—'}
                            </span>
                          </td>
                          <td>
                            <span className={`status-badge status-${rec.implementationStatus?.toLowerCase().replace(/ /g, '_')}`}>
                              {rec.implementationStatus?.replace(/_/g, ' ')}
                            </span>
                          </td>
                          <td>
                            {rec.validationStatus ? (
                              <span className={`status-badge status-${rec.validationStatus?.toLowerCase()}`}>
                                {getStatusLabel(rec.validationStatus)}
                              </span>
                            ) : (
                              <span className="status-pending">Pending Review</span>
                            )}
                          </td>
                          <td>
                            {rec.workflowStatus === 'PENDING_DISPATCH' ? (
                              <button className="btn-review" onClick={() => handleReviewClick(rec)} style={{ background: 'var(--color-primary)', color: '#fff', borderColor: 'var(--color-primary)' }}>Dispatch</button>
                            ) : rec.workflowStatus === 'PROPOSED_TO_DIRECTOR' ? (
                              <button className="btn-review" onClick={() => handleReviewClick(rec)}>Validate</button>
                            ) : (
                              <button className="btn-review" onClick={() => handleReviewClick(rec)} style={{ opacity: 0.75 }}>View</button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {/* Pagination */}
                {(() => {
                  const start = (page - 1) * PAGE_SIZE + 1;
                  const end = Math.min(page * PAGE_SIZE, filteredSorted.length);
                  const pages = [];
                  if (totalPages <= 7) {
                    for (let i = 1; i <= totalPages; i++) pages.push(i);
                  } else if (page <= 4) {
                    pages.push(1, 2, 3, 4, 5, '…', totalPages);
                  } else if (page >= totalPages - 3) {
                    pages.push(1, '…', totalPages - 4, totalPages - 3, totalPages - 2, totalPages - 1, totalPages);
                  } else {
                    pages.push(1, '…', page - 1, page, page + 1, '…', totalPages);
                  }
                  return (
                    <div style={{ marginTop: '1.25rem', borderTop: '1px solid var(--color-border)', paddingTop: '1rem' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
                        <span style={{ fontSize: '0.82rem', color: 'var(--color-text-muted)', fontWeight: 500 }}>
                          Showing {start}–{end} of {filteredSorted.length} result{filteredSorted.length !== 1 ? 's' : ''}
                        </span>
                        <div style={{ display: 'flex', gap: '4px', alignItems: 'center', flexWrap: 'wrap' }}>
                          <button
                            onClick={() => setPage((p) => Math.max(1, p - 1))}
                            disabled={page === 1}
                            style={{ padding: '5px 12px', borderRadius: '7px', border: '1px solid var(--color-border-strong)', background: 'var(--color-surface)', cursor: page === 1 ? 'default' : 'pointer', opacity: page === 1 ? 0.4 : 1, fontWeight: 600, fontSize: '0.88rem', color: 'var(--color-text)' }}
                          >‹ Prev</button>
                          {pages.map((p, i) =>
                            p === '…'
                              ? <span key={`e${i}`} style={{ padding: '5px 6px', color: 'var(--color-text-muted)', fontSize: '0.88rem' }}>…</span>
                              : <button
                                  key={p}
                                  onClick={() => setPage(p)}
                                  style={{ padding: '5px 11px', borderRadius: '7px', border: `1px solid ${page === p ? 'var(--color-primary)' : 'var(--color-border-strong)'}`, background: page === p ? 'var(--color-primary)' : 'var(--color-surface)', color: page === p ? '#fff' : 'var(--color-text)', cursor: 'pointer', fontWeight: page === p ? 700 : 500, fontSize: '0.88rem', minWidth: '34px' }}
                                >{p}</button>
                          )}
                          <button
                            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                            disabled={page === totalPages}
                            style={{ padding: '5px 12px', borderRadius: '7px', border: '1px solid var(--color-border-strong)', background: 'var(--color-surface)', cursor: page === totalPages ? 'default' : 'pointer', opacity: page === totalPages ? 0.4 : 1, fontWeight: 600, fontSize: '0.88rem', color: 'var(--color-text)' }}
                          >Next ›</button>
                        </div>
                      </div>
                    </div>
                  );
                })()}
              </>
            )}
          </section>
        )}
      </main>
    </div>
    </Navbar>
  );
};

export default DirectorReview;
