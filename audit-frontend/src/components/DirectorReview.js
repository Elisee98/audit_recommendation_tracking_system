import React, { useState, useEffect } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { auditRecommendationService, departmentResponseService, userManagementService } from '../services/api';
import EvidenceUpload from './EvidenceUpload';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import { isManagementRole, getDirectorTitle, getUserRole, trackForRole } from '../utils/roleUtils';
import { statusBadgeMeta } from '../styles/statusTokens';
import { ALL_DEPARTMENTS, getSubUnitsForDepartment, getDivisionsForDepartment, getUnitOptionsFor, getSubOptionsForUnit } from '../utils/departments';
import Navbar from './Navbar';
import ActionMenu from './ActionMenu';
import { actionIcons } from './actionIcons';
import './DirectorReview.css';

const DirectorReview = () => {
  const navigate = useNavigate();
  const { id } = useParams();
  const [searchParams] = useSearchParams();
  const arrivedForDispatch = searchParams.get('view') === 'dispatch';
  const [recommendations, setRecommendations] = useState([]);
  const [loading, setLoading] = useState(true);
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
  const [, setDispatchDepartment] = useState('');
  const [iaTargetDepartment, setIaTargetDepartment] = useState('');
  const [iaTargetDivision, setIaTargetDivision] = useState('');
  const [iaTargetUnit, setIaTargetUnit] = useState('');
  const [iaFocalPersonEmail, setIaFocalPersonEmail] = useState('');
  const [iaFocalOptions, setIaFocalOptions] = useState([]);
  const [iaComment, setIaComment] = useState('');
  const [returnReason, setReturnReason] = useState('');
  const [showReturnForm, setShowReturnForm] = useState(false);
  const [showEditForm, setShowEditForm] = useState(false);
  const [editForm, setEditForm] = useState({});
  const [editUnitSub, setEditUnitSub] = useState('');
  const [editFocalOptions, setEditFocalOptions] = useState([]);
  const [showReassignForm, setShowReassignForm] = useState(false);
  const [reassignDepartment, setReassignDepartment] = useState('');
  const [reassignSubUnit, setReassignSubUnit] = useState('');
  const [reassignReason, setReassignReason] = useState('');
  const [reassignRec, setReassignRec] = useState(null);
  const [sortField, setSortField] = useState('uploadedAt');
  const [sortDir, setSortDir] = useState('desc');
  const [page, setPage] = useState(1);
  const [searchQuery, setSearchQuery] = useState('');
  const [departmentResponse, setDepartmentResponse] = useState(null);
  const PAGE_SIZE = 5;

  useEffect(() => {
    if (!iaTargetDepartment) { setIaFocalOptions([]); return; }
    userManagementService.getUsersByDepartment(iaTargetDepartment)
      .then(users => setIaFocalOptions((users || []).filter(u => u.role === 'DEPARTMENTAL_STAFF' && !u.deleted)))
      .catch(() => setIaFocalOptions([]));
  }, [iaTargetDepartment]);

  useEffect(() => {
    if (!showEditForm || !editForm.responsibleDepartment) { setEditFocalOptions([]); return; }
    userManagementService.getUsersByDepartment(editForm.responsibleDepartment)
      .then(users => setEditFocalOptions((users || []).filter(u => u.role === 'DEPARTMENTAL_STAFF' && !u.deleted)))
      .catch(() => setEditFocalOptions([]));
  }, [showEditForm, editForm.responsibleDepartment]);

  useEffect(() => {
    const role = getUserRole();
    const email = localStorage.getItem('userEmail');
    setUserRole(role);
    setUserEmail(email || '');
    setDirectorTitle(getDirectorTitle(role));

    if (!role || !isManagementRole(role)) {
      navigate('/home');
      return;
    }

    if (id) {
      fetchSingleRecommendation(id);
    } else {
      fetchRecommendations();
    }
  }, [id, navigate]);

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
    setIaTargetDepartment(rec.responsibleDepartment || rec.targetDepartment || '');
    setIaTargetDivision(rec.responsibleDivision || rec.targetDivision || '');
    setIaTargetUnit(rec.responsibleUnit || rec.targetUnit || '');
    setIaComment('');
    setIaFocalPersonEmail('');
    setReturnReason('');
    setShowReturnForm(false);
    setShowReassignForm(false);
    setReassignDepartment('');
    setReassignSubUnit('');
    setReassignReason('');
    setDepartmentResponse(null);
    const ws = rec.workflowStatus;
    if (ws === 'SUBMITTED_FOR_VALIDATION' || ws === 'AUDITOR_VALIDATED') {
      try {
        const resp = await departmentResponseService.getByRecommendation(rec.id);
        setDepartmentResponse(resp || null);
        if (resp?.auditorVerdict) setSelectedStatus(resp.auditorVerdict);
      } catch {
        setDepartmentResponse(null);
      }
    }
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

  const canEditRouting = (rec) => !!rec && !rec.dispatchedAt;

  const openEditForm = (rec) => {
    setEditForm({
      responsibleDepartment: rec.responsibleDepartment || rec.targetDepartment || '',
      responsibleDivision: rec.responsibleDivision || '',
      responsibleUnit: rec.responsibleUnit || '',
      deadline: rec.deadline || '',
      description: rec.description || '',
      correctiveActions: rec.correctiveActions || '',
      assignedFocalPerson: rec.assignedFocalPerson || '',
    });
    setEditUnitSub('');
    setShowEditForm(true);
  };

  const handleEditChange = (e) => {
    const { name, value } = e.target;
    setEditForm(prev => ({ ...prev, [name]: value }));
  };

  const handleEditDepartmentChange = (e) => {
    const department = e.target.value;
    setEditForm(prev => ({ ...prev, responsibleDepartment: department, responsibleDivision: '', responsibleUnit: '' }));
  };

  const handleEditDivisionChange = (e) => {
    const division = e.target.value;
    setEditForm(prev => ({ ...prev, responsibleDivision: division, responsibleUnit: '' }));
  };

  const handleEditUnitChange = (e) => {
    const unit = e.target.value;
    setEditForm(prev => ({ ...prev, responsibleUnit: unit }));
    setEditUnitSub('');
  };

  const submitEdit = async (rec) => {
    if (!editForm.responsibleDepartment) {
      showToast({ type: 'warning', message: 'Department required', subMessage: 'Choose the responsible department.' });
      return;
    }
    const unitWithSub = editUnitSub
      ? `${editForm.responsibleUnit} - ${editUnitSub}`
      : editForm.responsibleUnit;
    try {
      setSubmitting(true);
      await auditRecommendationService.updateRecommendation(rec.id, {
        ...rec,
        responsibleDepartment: editForm.responsibleDepartment,
        responsibleDivision: editForm.responsibleDivision || null,
        responsibleUnit: unitWithSub || null,
        deadline: editForm.deadline || null,
        description: editForm.description,
        correctiveActions: editForm.correctiveActions,
        focalPerson: editForm.assignedFocalPerson || null,
      });
      showToast({ type: 'success', message: 'Recommendation updated', subMessage: 'Routing changes were recorded in the audit trail.' });
      setShowEditForm(false);
      setSelectedRec(null);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Update failed', subMessage: err.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleIAReviewDispatch = async (rec) => {
    if (!iaTargetDepartment) {
      showToast({ type: 'warning', message: 'No department set', subMessage: 'The auditor must select a department before submitting the recommendation.' });
      return;
    }
    if (!iaFocalPersonEmail) {
      showToast({ type: 'warning', message: 'Focal person required', subMessage: 'Select the department focal person before dispatching.' });
      return;
    }
    try {
      setSubmitting(true);
      await auditRecommendationService.dispatchIaReview(rec.id, {
        focalPersonEmail: iaFocalPersonEmail.trim() || null,
        comment: iaComment.trim(),
      });
      showToast({ type: 'success', message: 'Dispatched to focal person', subMessage: `${rec.recommendationNumber} was assigned directly to ${iaFocalPersonEmail}.` });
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

  const handleDirectorValidate = async () => {
    if (!selectedStatus) {
      showToast({ type: 'warning', message: 'No verdict selected', subMessage: 'Please choose a final validation status before submitting.' });
      return;
    }
    if (!comment.trim()) {
      showToast({ type: 'warning', message: 'Comment required', subMessage: 'Please add a comment explaining your final validation decision.' });
      return;
    }
    if (!departmentResponse) {
      showToast({ type: 'error', message: 'No response found', subMessage: 'No department evidence is attached to this recommendation.' });
      return;
    }
    try {
      setSubmitting(true);
      await departmentResponseService.validateByDirector(departmentResponse.id, selectedStatus, comment);
      showToast({ type: 'success', message: 'Final validation submitted', subMessage: `${selectedRec.recommendationNumber} has been finally validated by you.` });
      setSelectedRec(null);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Validation failed', subMessage: err.message || 'Please try again or contact support.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleDirectorReturnToDepartment = async () => {
    if (!returnReason.trim()) {
      showToast({ type: 'warning', message: 'Reason required', subMessage: 'Please provide a reason for returning the evidence to the department.' });
      return;
    }
    if (!departmentResponse) {
      showToast({ type: 'error', message: 'No response found', subMessage: 'No department evidence is attached to this recommendation.' });
      return;
    }
    try {
      setSubmitting(true);
      await departmentResponseService.returnByDirector(departmentResponse.id, returnReason);
      showToast({ type: 'success', message: 'Returned to department', subMessage: `${selectedRec.recommendationNumber} evidence has been returned for revision.` });
      setSelectedRec(null);
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Return failed', subMessage: err.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleReassign = async () => {
    const target = reassignRec || selectedRec;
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
      await auditRecommendationService.reassignRecommendation(target.id, reassignDepartment, reassignReason, reassignSubUnit || null);
      showToast({ type: 'success', message: 'Reassigned', subMessage: `${target.recommendationNumber} was cloned to ${reassignDepartment}. The new department can now respond.` });
      setSelectedRec(null);
      setReassignRec(null);
      setShowReassignForm(false);
      setReassignDepartment('');
      setReassignSubUnit('');
      setReassignReason('');
      fetchRecommendations();
    } catch (err) {
      showToast({ type: 'error', message: 'Reassignment failed', subMessage: err.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  const openReassignDialog = (rec) => {
    setReassignRec(rec);
    setReassignDepartment('');
    setReassignSubUnit('');
    setReassignReason('');
  };

  const closeReassignDialog = () => {
    if (submitting) return;
    setReassignRec(null);
    setReassignDepartment('');
    setReassignSubUnit('');
    setReassignReason('');
  };

  const departments = [...new Set(recommendations.map((r) => r.responsibleDepartment).filter(Boolean))].sort();
  const reassignDepartments = [...new Set([...ALL_DEPARTMENTS, ...departments])].sort();

  const getFilteredSorted = () => {
    let list = [...recommendations];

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

    if (filterStatus === 'DISPATCH') list = list.filter((r) => r.workflowStatus === 'PENDING_DISPATCH' || r.workflowStatus === 'FORWARDED_TO_INTERNAL_AUDIT');
    else if (filterStatus === 'PENDING') list = list.filter((r) => r.workflowStatus === 'PROPOSED_TO_DIRECTOR');
    else if (filterStatus === 'VALIDATION_PHASE') list = list.filter((r) => r.workflowStatus === 'AUDITOR_VALIDATED' || r.workflowStatus === 'SUBMITTED_FOR_VALIDATION');
    else if (filterStatus === 'RETURNED') list = list.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR');
    else if (filterStatus === 'VALIDATED') list = list.filter((r) => !!r.validationStatus);

    if (filterDepartment !== 'ALL') list = list.filter((r) => r.responsibleDepartment === filterDepartment);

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
    if (sortField !== field) return <span className="sort-icon sort-icon--neutral">↕</span>;
    return <span className={`sort-icon sort-icon--active ${sortDir === 'asc' ? 'sort-icon--asc' : 'sort-icon--desc'}`}>{sortDir === 'asc' ? '↑' : '↓'}</span>;
  };

  const pendingDispatchCount = recommendations.filter((r) => r.workflowStatus === 'PENDING_DISPATCH' || r.workflowStatus === 'FORWARDED_TO_INTERNAL_AUDIT').length;
  const validationPhaseCount = recommendations.filter((r) => r.workflowStatus === 'AUDITOR_VALIDATED' || r.workflowStatus === 'SUBMITTED_FOR_VALIDATION').length;
  const awaitingValidationCount = recommendations.filter((r) => r.workflowStatus === 'PROPOSED_TO_DIRECTOR').length;
  const returnedCount = recommendations.filter((r) => r.workflowStatus === 'RETURNED_TO_AUDITOR').length;
  const validatedCount = recommendations.filter((r) => Boolean(r.validationStatus)).length;

  if (!userRole) {
    return <div className="director-review-container"><div className="director-loading">Loading...</div></div>;
  }

  /* ======================== DETAIL VIEW ======================== */
  if (selectedRec) {
    const fmtDate = (v) => (v ? new Date(v).toLocaleDateString() : 'N/A');
    const fmtDateTime = (v) => (v ? new Date(v).toLocaleString() : '—');

    return (
      <div className="director-review-container">
        <Toast toasts={toasts} remove={removeToast} />
        <header className="director-header">
          <div className="header-content">
            <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} title="Go to home" />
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
            <div className="info-item full-width">
              <label>Finding Description:</label>
              <p>{selectedRec.findingDescription || selectedRec.description}</p>
            </div>
            <div className="info-item full-width">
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
                <span>{fmtDate(selectedRec.deadline)}</span>
              </div>
              <div className="info-item">
                <label>Current Implementation Status:</label>
                <span className={`status-badge ${statusBadgeMeta(selectedRec.implementationStatus).className}`}>
                  {statusBadgeMeta(selectedRec.implementationStatus).label}
                </span>
              </div>
            </div>
            {selectedRec.correctiveActions && (
              <div className="info-item full-width">
                <label>Corrective Actions:</label>
                <p>{selectedRec.correctiveActions}</p>
              </div>
            )}
          </section>

          <section className="director-section">
            <EvidenceUpload
              recommendationId={selectedRec.id}
              readOnly={true}
              onUploadSuccess={() => {
                console.log('Evidence refreshed');
              }}
            />
          </section>

          {canEditRouting(selectedRec) && !showEditForm && (
            <section className="director-section">
              <button
                type="button"
                className="btn-edit-toggle"
                onClick={() => openEditForm(selectedRec)}
              >
                ✎ Edit recommendation before dispatch
              </button>
              <p className="edit-hint">
                Adjust the responsible department, division, unit, deadline, description and corrective actions.
                Recommendation type, audit team, category and validation status stay as set by Internal Audit.
              </p>
            </section>
          )}

          {showEditForm && (
            <section className="director-section status-selection">
              <h2>Edit Recommendation</h2>
              <p className="edit-hint">
                Changes are recorded in the audit trail with a before → after summary. Available until the
                recommendation is dispatched.
              </p>

              <div className="read-only-fields">
                <strong>Set by Internal Audit (read-only)</strong>
                <div>Type: {selectedRec.recommendationType || '—'}</div>
                <div>Audit team: {selectedRec.auditTeam || '—'}</div>
                <div>Category: {selectedRec.category || '—'}</div>
                <div>Validation status: {selectedRec.validationStatus || '—'}</div>
              </div>

              <div className="edit-field">
                <label>Responsible Department</label>
                <select
                  value={editForm.responsibleDepartment || ''}
                  onChange={handleEditDepartmentChange}
                >
                  <option value="">Select a department</option>
                  {ALL_DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
                </select>
              </div>

              {getDivisionsForDepartment(editForm.responsibleDepartment).length > 0 && (
                <div className="edit-field">
                  <label>Division</label>
                  <select
                    value={editForm.responsibleDivision || ''}
                    onChange={handleEditDivisionChange}
                  >
                    <option value="">Select a division</option>
                    {getDivisionsForDepartment(editForm.responsibleDepartment).map(d => <option key={d} value={d}>{d}</option>)}
                  </select>
                </div>
              )}

              <div className="edit-field">
                <label>Unit</label>
                <select
                  value={editForm.responsibleUnit || ''}
                  onChange={handleEditUnitChange}
                >
                  <option value="">Select a unit</option>
                  {getUnitOptionsFor(editForm.responsibleDepartment, editForm.responsibleDivision).map(u => <option key={u} value={u}>{u}</option>)}
                </select>
              </div>

              {editForm.responsibleUnit && getSubOptionsForUnit(editForm.responsibleUnit).length > 0 && (
                <div className="edit-field">
                  <label>Sub-unit</label>
                  <select value={editUnitSub} onChange={e => setEditUnitSub(e.target.value)}>
                    <option value="">Optional</option>
                    {getSubOptionsForUnit(editForm.responsibleUnit).map(s => <option key={s} value={s}>{s}</option>)}
                  </select>
                </div>
              )}

              <div className="edit-field">
                <label>Focal person</label>
                <select
                  value={editForm.assignedFocalPerson || ''}
                  onChange={e => setEditForm(prev => ({ ...prev, assignedFocalPerson: e.target.value }))}
                >
                  <option value="">Not assigned yet</option>
                  {editFocalOptions.map(person => <option key={person.email} value={person.email}>{person.fullName || person.userId || person.email} — {person.email}</option>)}
                </select>
                <p className="edit-hint">
                  All focal persons in {editForm.responsibleDepartment || 'the selected department'} are listed, whatever unit they belong to.
                </p>
              </div>

              <div className="edit-field">
                <label>Deadline</label>
                <input
                  type="date"
                  value={editForm.deadline ? String(editForm.deadline).slice(0, 10) : ''}
                  onChange={handleEditChange}
                  name="deadline"
                />
              </div>

              <div className="edit-field">
                <label>Description</label>
                <textarea
                  value={editForm.description}
                  onChange={handleEditChange}
                  name="description"
                  rows={4}
                />
              </div>

              <div className="edit-field">
                <label>Corrective Actions</label>
                <textarea
                  value={editForm.correctiveActions}
                  onChange={handleEditChange}
                  name="correctiveActions"
                  rows={4}
                />
              </div>

              <div className="edit-actions">
                <button className="btn-submit" onClick={() => submitEdit(selectedRec)} disabled={submitting}>
                  {submitting ? 'Saving...' : 'Save changes'}
                </button>
                <button type="button" className="btn-cancel" onClick={() => setShowEditForm(false)} disabled={submitting}>
                  Cancel
                </button>
              </div>
            </section>
          )}

          {selectedRec.workflowStatus === 'FORWARDED_TO_INTERNAL_AUDIT' ? (
            <section className="director-section status-selection">
              <h2>Internal Audit Review & Dispatch</h2>
              <p className="edit-hint">
                The auditor selected this destination when creating the recommendation. Choose a focal person from the responsible department to receive it directly.
              </p>

              <div className="read-only-fields">
                <strong>Dispatch destination</strong>
                <div>{iaTargetDepartment || 'Department not set'}</div>
                {iaTargetDivision && <div>{iaTargetDivision}</div>}
                {iaTargetUnit && <div>{iaTargetUnit}</div>}
              </div>

              <div className="edit-field">
                <label>Department focal person</label>
                <select
                  value={iaFocalPersonEmail}
                  onChange={e => setIaFocalPersonEmail(e.target.value)}
                >
                  <option value="">Select a focal person</option>
                  {iaFocalOptions.map(person => <option key={person.email} value={person.email}>{person.fullName || person.userId || person.email} — {person.email}</option>)}
                </select>
                <p className="edit-hint">
                  All focal persons in {iaTargetDepartment || 'the responsible department'} are listed, whatever unit they belong to.
                </p>
              </div>

              <div className="edit-field">
                <label>Comment (optional)</label>
                <textarea
                  value={iaComment}
                  onChange={(e) => setIaComment(e.target.value)}
                  rows={3}
                  placeholder="Notes for the focal person…"
                />
              </div>

              <div className="edit-actions">
                <button className="btn-submit" onClick={() => handleIAReviewDispatch(selectedRec)} disabled={submitting || !iaTargetDepartment || !iaFocalPersonEmail}>
                  {submitting ? 'Dispatching...' : 'Dispatch to Focal Person'}
                </button>
                <button
                  onClick={() => setShowReturnForm((v) => !v)}
                  disabled={submitting}
                  className="btn-return-toggle"
                >
                  {showReturnForm ? 'Hide Return' : '↩ Return to Auditor'}
                </button>
              </div>

              {showReturnForm && (
                <div className="return-form">
                  <label>Reason for returning <span className="required">*</span></label>
                  <textarea
                    value={returnReason}
                    onChange={(e) => setReturnReason(e.target.value)}
                    rows={3}
                    placeholder="Explain what needs to be corrected before dispatch..."
                  />
                  <button
                    onClick={() => handleReturnToAuditor(selectedRec)}
                    disabled={submitting || !returnReason.trim()}
                    className="btn-return-confirm"
                  >
                    {submitting ? 'Returning...' : 'Confirm Return to Auditor'}
                  </button>
                </div>
              )}
            </section>
          ) : selectedRec.workflowStatus === 'SUBMITTED_FOR_VALIDATION' || selectedRec.workflowStatus === 'AUDITOR_VALIDATED' ? (
            <section className="director-section status-selection">
              <h2>Final Validation — Department Response</h2>
              <p className="edit-hint">
                The department has submitted evidence that awaits <strong>your final validation</strong>.
                Your verdict is final — you may validate the recommendation directly or return the evidence
                to the department for revision.
              </p>

              {departmentResponse ? (
                <>
                  <div className="response-card">
                    <h3 style={{ margin: '0 0 1rem', fontSize: '0.95rem', color: 'var(--color-heading)' }}>Department Submission</h3>
                    <div className="info-grid">
                      <div className="info-item">
                        <label>Submitted by:</label>
                        <span>{departmentResponse.submittedByName || departmentResponse.submittedByEmail || 'Unknown'}</span>
                      </div>
                      <div className="info-item">
                        <label>Submitted at:</label>
                        <span>{departmentResponse.submittedAt ? fmtDateTime(departmentResponse.submittedAt) : '—'}</span>
                      </div>
                    </div>
                    <div className="info-item full-width">
                      <label>Implementation Activities:</label>
                      <p>{departmentResponse.implementationActivities || '—'}</p>
                    </div>
                    <div className="info-item full-width">
                      <label>Person Who Carried Out the Finding:</label>
                      <p>{departmentResponse.personCarriedOut || '—'}</p>
                    </div>
                    <div className="info-item full-width">
                      <label>Description:</label>
                      <p>{departmentResponse.description || '—'}</p>
                    </div>
                    <div className="info-item full-width">
                      <label>Department Comment:</label>
                      <p>{departmentResponse.comment || '—'}</p>
                    </div>
                  </div>

                  <div className="response-card">
                    <h3 style={{ margin: '0 0 0.75rem', fontSize: '0.95rem', color: 'var(--color-heading)' }}>Auditor's Verdict</h3>
                    {departmentResponse.auditorVerdict ? (
                      <>
                        <p style={{ margin: '0 0 0.5rem' }}>
                          <span className={`status-badge ${statusBadgeMeta(departmentResponse.auditorVerdict).className}`}>
                            {statusBadgeMeta(departmentResponse.auditorVerdict).label}
                          </span>
                          {departmentResponse.auditorValidatedBy && (
                            <span style={{ marginLeft: '1rem', fontSize: '0.8rem', color: 'var(--color-text-muted)' }}>
                              by {departmentResponse.auditorValidatedByName || departmentResponse.auditorValidatedBy}
                              {departmentResponse.auditorValidatedAt ? ` on ${new Date(departmentResponse.auditorValidatedAt).toLocaleDateString()}` : ''}
                            </span>
                          )}
                        </p>
                        {departmentResponse.auditorComment && (
                          <p style={{ margin: '0', fontSize: '0.9rem', color: 'var(--color-text-secondary)' }}>
                            <strong>Comment:</strong> {departmentResponse.auditorComment}
                          </p>
                        )}
                      </>
                    ) : (
                      <p style={{ margin: '0', fontSize: '0.9rem', color: 'var(--color-text-muted)' }}>
                        The responsible auditor has not validated this response yet. You may still give your
                        final validation now — your verdict is final.
                      </p>
                    )}
                  </div>

                  <p className="edit-hint">
                    Choose the final validation status for this recommendation:
                  </p>

                  <div className="validation-options">
                    {[
                      { value: 'FULLY_IMPLEMENTED', label: 'Fully Implemented', color: 'var(--success)', desc: 'All corrective actions completed and evidence confirmed.' },
                      { value: 'PARTIALLY_IMPLEMENTED', label: 'Partially Implemented', color: 'var(--warning)', desc: 'Some corrective actions completed; further work remains.' },
                      { value: 'NOT_IMPLEMENTED', label: 'Not Implemented', color: 'var(--danger)', desc: 'Required corrective actions were not implemented.' },
                      { value: 'NOT_APPLICABLE', label: 'Not Applicable', color: 'var(--info)', desc: 'The recommendation no longer applies.' },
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

                  <div className="comment-field">
                    <label htmlFor="directorComment">Comment / Justification <span className="required">*</span></label>
                    <textarea
                      id="directorComment"
                      value={comment}
                      onChange={(e) => setComment(e.target.value)}
                      className="comment-textarea"
                      rows="4"
                      placeholder="Provide your justification for this final validation status..."
                    />
                  </div>

                  <div className="edit-actions">
                    <button
                      className="btn-submit"
                      onClick={handleDirectorValidate}
                      disabled={submitting || !selectedStatus || !comment.trim()}
                    >
                      {submitting ? 'Submitting...' : 'Submit Final Validation'}
                    </button>
                    <button
                      onClick={() => setShowReturnForm((v) => !v)}
                      disabled={submitting}
                      className="btn-return-toggle"
                    >
                      {showReturnForm ? 'Hide Return' : '↩ Return to Department'}
                    </button>
                  </div>

                  {showReturnForm && (
                    <div className="return-form">
                      <label>Reason for returning to the department <span className="required">*</span></label>
                      <p className="edit-hint">
                        The evidence will be sent back to the department and both the auditor's and your verdicts will be reset.
                      </p>
                      <textarea
                        value={returnReason}
                        onChange={(e) => setReturnReason(e.target.value)}
                        rows={3}
                        placeholder="Explain what needs to be revised before final validation..."
                      />
                      <button
                        onClick={handleDirectorReturnToDepartment}
                        disabled={submitting || !returnReason.trim()}
                        className="btn-return-confirm"
                      >
                        {submitting ? 'Returning...' : 'Confirm Return to Department'}
                      </button>
                    </div>
                  )}
                </>
              ) : (
                <p style={{ fontSize: '0.95rem', color: 'var(--color-text-secondary)' }}>
                  No department response was found for this recommendation. It may still be with the department.
                </p>
              )}
            </section>
          ) : selectedRec.workflowStatus === 'PROPOSED_TO_DIRECTOR' ? (
            <section className="director-section status-selection">
              <h2>Director / Team Leader QMS Validation</h2>
              <p className="edit-hint">
                Validate the implementation status of this audit recommendation:
              </p>

              <div className="validation-options">
                {[
                  { value: 'FULLY_IMPLEMENTED', label: 'Fully Implemented', color: 'var(--success)', desc: 'All corrective actions completed and evidence confirmed.' },
                  { value: 'PARTIALLY_IMPLEMENTED', label: 'Partially Implemented', color: 'var(--warning)', desc: 'Some corrective actions completed; further work remains.' },
                  { value: 'NOT_IMPLEMENTED', label: 'Not Implemented', color: 'var(--danger)', desc: 'Required corrective actions were not implemented.' },
                  { value: 'NOT_APPLICABLE', label: 'Not Applicable', color: 'var(--info)', desc: 'The recommendation no longer applies.' },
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

              <div className="comment-field">
                <label htmlFor="directorComment">Comment / Justification <span className="required">*</span></label>
                <textarea
                  id="directorComment"
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                  className="comment-textarea"
                  rows="4"
                  placeholder="Provide your justification for this validation status..."
                />
              </div>

              <div className="edit-actions">
                <button
                  className="btn-submit"
                  onClick={handleStatusUpdate}
                  disabled={submitting || !selectedStatus || !comment.trim()}
                >
                  {submitting ? 'Submitting...' : 'Submit Validation'}
                </button>
                <button
                  onClick={() => setShowReturnForm((v) => !v)}
                  disabled={submitting}
                  className="btn-return-toggle"
                >
                  {showReturnForm ? 'Hide Return' : '↩ Return to Auditor'}
                </button>
              </div>

              {showReturnForm && (
                <div className="return-form">
                  <p className="edit-hint">
                    The recommendation will be returned to the auditor. Use the comment box above as your return reason, or add a separate note below.
                  </p>
                  <textarea
                    value={returnReason}
                    onChange={(e) => setReturnReason(e.target.value)}
                    rows={3}
                    placeholder="Explain what needs to be revised before final validation..."
                  />
                  <button
                    onClick={() => handleReturnToAuditor(selectedRec)}
                    disabled={submitting || !returnReason.trim()}
                    className="btn-return-confirm"
                  >
                    {submitting ? 'Returning...' : 'Confirm Return to Auditor'}
                  </button>
                </div>
              )}
            </section>
          ) : (
            <section className="director-section status-selection">
              <h2>Final Validation</h2>
              <p className="edit-hint">
                This recommendation is at stage <strong>{(selectedRec.workflowStatus || '').replace(/_/g, ' ')}</strong>
                {selectedRec.workflowStatus === 'VALIDATED_BY_DIRECTOR'
                  ? ' — it has been finally validated.'
                  : ' and is not awaiting your action yet (it is with the department or auditor).'}
              </p>

              {selectedRec.workflowStatus === 'VALIDATED_BY_DIRECTOR' && selectedRec.validationStatus !== 'BEYOND_RRA_MANAGEMENT_CONTROL' && (
                <div className="reassign-section">
                  <h3 style={{ margin: '0 0 0.5rem', fontSize: '1rem', color: 'var(--color-heading)' }}>Reassign to Another Department</h3>
                  <p className="edit-hint">
                    Create a linked copy for a different department that still needs to implement and submit evidence.
                    Your current record is kept unchanged and stays valid.
                  </p>
                  <button
                    className="btn-secondary"
                    onClick={() => setShowReassignForm((v) => !v)}
                    disabled={submitting}
                  >
                    {showReassignForm ? 'Cancel Reassignment' : '↗ Reassign to Another Department'}
                  </button>

                  {showReassignForm && (
                    <div className="reassign-form">
                      <label>Target Department <span className="required">*</span></label>
                      <select
                        value={reassignDepartment}
                        onChange={(e) => { setReassignDepartment(e.target.value); setReassignSubUnit(''); }}
                      >
                        <option value="">— Select department —</option>
                        {reassignDepartments
                          .filter((d) => d !== selectedRec.responsibleDepartment)
                          .map((d) => (
                            <option key={d} value={d}>{d}</option>
                          ))}
                      </select>

                      {reassignDepartment && getSubUnitsForDepartment(reassignDepartment).length > 0 && (
                        <>
                          <label>Target Unit</label>
                          <select
                            value={reassignSubUnit}
                            onChange={e => setReassignSubUnit(e.target.value)}
                          >
                            <option value="">— Select unit —</option>
                            {getSubUnitsForDepartment(reassignDepartment).map((s) => (
                              <option key={s} value={s}>{s}</option>
                            ))}
                          </select>
                        </>
                      )}

                      <label>Reason (optional)</label>
                      <textarea
                        value={reassignReason}
                        onChange={(e) => setReassignReason(e.target.value)}
                        rows={3}
                        placeholder="Explain why this recommendation is being reassigned..."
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
                </div>
              )}
            </section>
          )}
        </main>
      </div>
    );
  }

  /* ======================== LIST VIEW ======================== */
  return (
    <Navbar activePage="director-review">
    <div className="director-review-container">
      <Toast toasts={toasts} remove={removeToast} />
      <header className="director-header">
        <div className="header-content">
          <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} title="Go to home" />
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
        <div className="director-summary-cards" aria-label="Recommendation overview">
          {[
            { key: 'DISPATCH', title: 'Pending Dispatch', count: pendingDispatchCount, action: 'Review dispatch queue', tone: 'dispatch' },
            { key: 'PENDING', title: 'Awaiting Final Validation', count: awaitingValidationCount, action: 'Review recommendations', tone: 'validation' },
            { key: 'VALIDATION_PHASE', title: 'Department Responses', count: validationPhaseCount, action: 'Validate or return', tone: 'responses' },
            { key: 'VALIDATED', title: 'Validated', count: validatedCount, action: 'View validated records', tone: 'validated' },
            { key: 'ALL', title: 'All Audit Recommendations', count: recommendations.length, action: 'View all recommendations', tone: 'total' },
          ].map((card) => (
            <button
              key={card.key}
              type="button"
              className={`director-summary-card director-summary-card--${card.tone}${filterStatus === card.key ? ' is-active' : ''}`}
              onClick={() => { setFilterStatus(card.key); setPage(1); }}
              aria-pressed={filterStatus === card.key}
              disabled={loading}
            >
              <span className="director-summary-card__title">{card.title}</span>
              <span className="director-summary-card__count" aria-live="polite">{loading ? '—' : card.count}</span>
              <span className="director-summary-card__action">{card.action}<span aria-hidden="true"> →</span></span>
            </button>
          ))}
        </div>

        {loading && <div className="director-loading">Loading recommendations...</div>}
        {error && <div className="director-error">{error}</div>}

        {!loading && !error && (
          <section className="director-section">
            <h2 style={{ marginBottom: '0.5rem' }}>
              {filterStatus === 'DISPATCH' ? 'Dispatch to Departments'
                : filterStatus === 'VALIDATION_PHASE' ? 'Responses Ready for Your Final Validation'
                : filterStatus === 'PENDING' ? 'Awaiting Final Validation'
                : filterStatus === 'VALIDATED' ? 'Validated Recommendations'
                : 'All Audit Recommendations'}
            </h2>
            {filterStatus === 'VALIDATION_PHASE' && (
              <p className="section-hint">
                The department has submitted evidence. You can give <strong>your final validation</strong> now,
                or wait for the responsible auditor's verdict first — whichever comes first, your decision is final.
                You may also return the evidence to the department for revision.
              </p>
            )}
            {filterStatus === 'DISPATCH' && (
              <p className="section-hint">
                These recommendations were submitted by auditors and are waiting for you to dispatch them to the
                responsible department. Click <strong>Dispatch</strong>, confirm the department, and the department
                will then see the recommendation and can submit evidence.
              </p>
            )}

            <div className="director-filter-bar">
              <div className="director-search director-search">
                <input
                  type="text"
                  placeholder="Search by ID, title, department, or audit type..."
                  value={searchQuery}
                  onChange={(e) => { setSearchQuery(e.target.value); setPage(1); }}
                />
              </div>

              <div className="director-filter-group">
                <label>Status</label>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  {[
                    { key: 'ALL', label: 'All' },
                    { key: 'DISPATCH', label: `Pending Dispatch (${pendingDispatchCount})` },
                    { key: 'VALIDATION_PHASE', label: `Ready for Final Validation (${validationPhaseCount})` },
                    { key: 'PENDING', label: `Awaiting Validation (${awaitingValidationCount})` },
                    { key: 'RETURNED', label: `Returned (${returnedCount})` },
                    { key: 'VALIDATED', label: 'Validated' },
                  ].map(({ key, label }) => (
                    <button
                      key={key}
                      onClick={() => { setFilterStatus(key); setPage(1); }}
                      className={`director-filter-chip${filterStatus === key ? ' is-active' : ''}`}
                    >
                      {label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="director-filter-group">
                <label>Department</label>
                <select
                  className="director-filter-select"
                  value={filterDepartment}
                  onChange={(e) => { setFilterDepartment(e.target.value); setPage(1); }}
                >
                  <option value="ALL">All Departments</option>
                  {departments.map((d) => (
                    <option key={d} value={d}>{d}</option>
                  ))}
                </select>
              </div>

              <div className="director-filter-group">
                <label>Sort by</label>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <select
                    className="director-filter-select"
                    value={sortField}
                    onChange={(e) => { setSortField(e.target.value); setPage(1); }}
                  >
                    <option value="uploadedAt">Uploaded date</option>
                    <option value="deadline">Deadline</option>
                    <option value="submittedAt">Submitted date</option>
                    <option value="validatedAt">Validated date</option>
                    <option value="recommendationNumber">Finding ID</option>
                    <option value="findingTitle">Title</option>
                  </select>
                  <select
                    className="director-filter-select"
                    value={sortDir}
                    onChange={(e) => { setSortDir(e.target.value); setPage(1); }}
                  >
                    <option value="desc">Newest first</option>
                    <option value="asc">Oldest first</option>
                  </select>
                </div>
              </div>

              <div style={{ marginLeft: 'auto', textAlign: 'right' }}>
                <div className="director-results">Results</div>
                <div className="director-results-val">
                  {filteredSorted.length} <span style={{ fontSize: '0.8rem', fontWeight: 500, color: 'var(--color-text-muted)' }}>of {recommendations.length}</span>
                </div>
              </div>
            </div>

            {filteredSorted.length === 0 ? (
              <div className="director-empty">
                <svg viewBox="0 0 24 24">
                  <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                  <polyline points="14 2 14 8 20 8"></polyline>
                </svg>
                <h3>
                  {filterStatus === 'DISPATCH' ? 'Nothing awaiting dispatch right now' : 'No recommendations found'}
                </h3>
                <p>
                  {filterStatus === 'DISPATCH'
                    ? 'When an auditor submits a new recommendation, it will appear here for you to dispatch to the department.'
                    : 'Try adjusting your search or filters'}
                </p>
              </div>
            ) : (
              <>
                <div className="director-table-wrap">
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
                        <th className="td-actions">Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pagedRecommendations.map((rec) => (
                        <tr key={rec.id}>
                          <td className="td-finding-id">{rec.recommendationNumber}</td>
                          <td className="td-truncate" title={rec.findingTitle}>{rec.findingTitle}</td>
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
                            {(() => {
                              const displayStatus = rec.validationStatus || rec.implementationStatus;
                              if (!displayStatus) {
                                return <span className="status-pending">Pending Review</span>;
                              }
                              const meta = statusBadgeMeta(displayStatus);
                              return (
                                <span className={`status-badge ${meta.className}`}>
                                  {meta.label}
                                </span>
                              );
                            })()}
                          </td>
                          <td className="td-actions">
                            <div style={{ display: 'flex', justifyContent: 'center' }}>
                              <ActionMenu actions={(() => {
                                const acts = [];
                                if (rec.workflowStatus === 'PENDING_DISPATCH') {
                                  acts.push({ key: 'dispatch', label: 'Dispatch', icon: actionIcons.send, onClick: () => handleReviewClick(rec) });
                                } else if (rec.workflowStatus === 'SUBMITTED_FOR_VALIDATION') {
                                  acts.push({ key: 'view', label: 'Awaiting Auditor', icon: actionIcons.view, onClick: () => handleReviewClick(rec) });
                                } else if (rec.workflowStatus === 'AUDITOR_VALIDATED' || rec.workflowStatus === 'PROPOSED_TO_DIRECTOR') {
                                  acts.push({ key: 'validate', label: 'Validate', icon: actionIcons.approve, onClick: () => handleReviewClick(rec) });
                                }
                                if (rec.workflowStatus === 'VALIDATED_BY_DIRECTOR' && rec.validationStatus !== 'BEYOND_RRA_MANAGEMENT_CONTROL') {
                                  acts.push({ key: 'reassign', label: 'Reassign', icon: actionIcons.reassign, divider: true, danger: true, onClick: () => openReassignDialog(rec) });
                                }
                                if (!acts.length) {
                                  acts.push({ key: 'view', label: 'View', icon: actionIcons.view, onClick: () => handleReviewClick(rec) });
                                }
                                return acts;
                              })()} />
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="director-pagination">
                  <div className="director-pagination-info">
                    Showing {(page - 1) * PAGE_SIZE + 1}–{Math.min(page * PAGE_SIZE, filteredSorted.length)} of {filteredSorted.length} result{filteredSorted.length !== 1 ? 's' : ''}
                  </div>
                  <div className="director-pagination-controls">
                    <button
                      onClick={() => setPage((p) => Math.max(1, p - 1))}
                      disabled={page === 1}
                      className={`director-pag-btn${page === 1 ? ' director-pag-btn--disabled' : ''}`}
                    >
                      ‹ Prev
                    </button>
                    {(() => {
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
                      return pages.map((p, i) =>
                        p === '…'
                          ? <span key={`e${i}`} className="director-pag-ellipsis">…</span>
                          : <button
                              key={p}
                              onClick={() => setPage(p)}
                              className={`director-pag-btn${page === p ? ' director-pag-btn--active' : ''}`}
                            >
                              {p}
                            </button>
                      );
                    })()}
                    <button
                      onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                      disabled={page === totalPages}
                      className={`director-pag-btn${page === totalPages ? ' director-pag-btn--disabled' : ''}`}
                    >
                      Next ›
                    </button>
                  </div>
                </div>
              </>
            )}
          </section>
        )}
      </main>

      {reassignRec && (
        <div
          style={{ position: 'fixed', inset: 0, zIndex: 1000, background: 'rgba(15,23,42,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem' }}
          onClick={closeReassignDialog}
        >
          <div
            style={{ background: 'var(--color-surface)', borderRadius: '16px', maxWidth: 520, width: '100%', padding: '1.75rem', boxShadow: '0 20px 50px rgba(0,0,0,0.25)' }}
            onClick={(e) => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: '0.75rem' }}>
              <div>
                <h3 style={{ margin: 0, fontSize: '1.1rem', color: 'var(--color-heading)' }}>Reassign to Another Department</h3>
                <p style={{ margin: '0.35rem 0 0', fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>
                  {reassignRec.recommendationNumber} · {reassignRec.findingTitle}
                </p>
              </div>
              <button onClick={closeReassignDialog} disabled={submitting} style={{ border: 'none', background: 'transparent', color: 'var(--color-text-muted)', fontSize: '1.3rem', cursor: 'pointer', lineHeight: 1 }}>×</button>
            </div>

            <div style={{ background: 'var(--color-surface-alt)', borderRadius: '10px', padding: '0.9rem 1rem', marginBottom: '1.25rem', border: '1px solid var(--color-border)' }}>
              <p style={{ margin: 0, fontSize: '0.85rem', color: 'var(--color-text-secondary)', lineHeight: 1.5 }}>
                This sends a <strong>linked copy</strong> of the recommendation to another department so they can implement
                it and submit evidence. Your current record stays unchanged. The new department gets a notification and can
                act immediately.
              </p>
            </div>

            <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
              Target department <span style={{ color: 'var(--danger)' }}>*</span>
            </label>
            <select
              value={reassignDepartment}
              onChange={(e) => setReassignDepartment(e.target.value)}
              style={{
                width: '100%', padding: '0.65rem 0.85rem', borderRadius: '8px',
                border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                color: 'var(--color-text)', background: 'var(--color-surface)', boxSizing: 'border-box', marginBottom: '1.25rem',
              }}
            >
              <option value="">— Choose a department —</option>
              {reassignDepartments
                .filter((d) => d !== reassignRec.responsibleDepartment)
                .map((d) => (
                  <option key={d} value={d}>{d}</option>
                ))}
            </select>

            <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
              Reason (optional)
            </label>
            <textarea
              value={reassignReason}
              onChange={(e) => setReassignReason(e.target.value)}
              rows={3}
              placeholder="e.g. This finding also applies to your department — please take action."
              style={{
                width: '100%', padding: '0.6rem 0.85rem', borderRadius: '8px',
                border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
                color: 'var(--color-text)', background: 'var(--color-surface)', resize: 'vertical',
                boxSizing: 'border-box',
              }}
            />

            <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end', marginTop: '1.5rem' }}>
              <button
                onClick={closeReassignDialog}
                disabled={submitting}
                className="btn-secondary"
              >
                Cancel
              </button>
              <button
                className="btn-submit"
                onClick={handleReassign}
                disabled={submitting || !reassignDepartment}
              >
                {submitting ? 'Reassigning...' : 'Reassign'}
              </button>
            </div>
          </div>
        </div>
      )}
      </div>
    </Navbar>
    );
};

export default DirectorReview;
