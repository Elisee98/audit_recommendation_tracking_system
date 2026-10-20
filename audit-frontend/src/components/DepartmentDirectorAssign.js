import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { auditRecommendationService, userManagementService } from '../services/api';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import { getUserDepartment, getUserRole, getUserSubUnit, ROLES } from '../utils/roleUtils';
import './DepartmentDirectorAssign.css';

/**
 * Department Director assignment queue.
 *
 * After the Internal Audit Director dispatches a recommendation (workflow
 * ASSIGNED_TO_DEPARTMENT_DIRECTOR), the department DIRECTOR assigns it to one or more
 * auditees (DEPARTMENTAL_STAFF) in their own department. Assigning moves the
 * recommendation to the auditee queue (ASSISTANT_TO_FOCAL_PERSON) so the auditees
 * submit evidence through the existing validation process.
 *
 * ASSISTANT_COMMISSIONER / COMMISSIONER remain read-only and never reach this screen.
 */
const DepartmentDirectorAssign = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();

  const role = getUserRole();
  const department = getUserDepartment() || '';

  const [recs, setRecs] = useState([]);
  const [loading, setLoading] = useState(false);

  const [assigning, setAssigning] = useState(null);   // the rec being assigned
  const [staff, setStaff] = useState([]);
  const [selectedAuditees, setSelectedAuditees] = useState([]);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState('');

  const isDirector = role === ROLES.DIRECTOR;

  const guard = useCallback(() => {
    if (!role) {
      navigate('/login', { replace: true });
      return;
    }
    if (role !== ROLES.DIRECTOR) {
      navigate('/home', { replace: true });
    }
  }, [role, navigate]);

  useEffect(() => {
    guard();
  }, [guard]);

  const fetchQueue = useCallback(async () => {
    if (!department) return;
    const subUnit = getUserSubUnit();
    setLoading(true);
    try {
      const all = await auditRecommendationService.getAllRecommendations();
      const unitFilter = (r) => {
        if (!subUnit) return true;
        const unit = r.targetUnit || r.responsibleUnit || '';
        return !unit || unit.trim().toLowerCase() === subUnit.trim().toLowerCase();
      };
      const mine = (all || []).filter(
        (r) =>
          r.workflowStatus === 'ASSIGNED_TO_DEPARTMENT_DIRECTOR' &&
          (r.responsibleDepartment || '').trim().toLowerCase() === department.trim().toLowerCase() &&
          unitFilter(r)
      );
      setRecs(mine);
    } catch (e) {
      setRecs([]);
    } finally {
      setLoading(false);
    }
  }, [department]);

  useEffect(() => {
    if (isDirector) fetchQueue();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isDirector, fetchQueue]);

  // Load the department's auditee candidates (DEPARTMENTAL_STAFF) on demand.
  // The backend scopes the list to the requester's own department, so DIRECTOR can
  // fetch it (the generic /users endpoint is restricted to admin roles).
  const loadStaff = useCallback(async () => {
    if (!department) return;
    try {
      const subUnit = getUserSubUnit();
      const users = await userManagementService.getDepartmentAuditees();
      const candidates = (users || []).filter(
        (u) =>
          u.role === ROLES.DEPARTMENTAL_STAFF &&
          u.department &&
          u.department.trim().toLowerCase() === department.trim().toLowerCase() &&
          !u.deleted &&
          (!subUnit || !u.subUnit || u.subUnit.trim().toLowerCase() === subUnit.trim().toLowerCase())
      );
      setStaff(candidates);
    } catch (e) {
      setStaff([]);
      setModalError('Could not load auditees for your department.');
    }
  }, [department]);

  const openAssign = (rec) => {
    setAssigning(rec);
    setSelectedAuditees([]);
    setModalError('');
    loadStaff();
  };

  const closeAssign = () => {
    if (submitting) return;
    setAssigning(null);
    setSelectedAuditees([]);
    setStaff([]);
    setModalError('');
  };

  const toggleAuditee = (id) => {
    setSelectedAuditees((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]
    );
  };

  const handleAssign = async () => {
    if (!assigning) return;
    if (selectedAuditees.length === 0) {
      setModalError('Select at least one auditee.');
      return;
    }
    setSubmitting(true);
    setModalError('');
    try {
      await auditRecommendationService.assignAuditees(assigning.id, {
        auditeeIds: selectedAuditees,
      });
      showToast({
        type: 'success',
        message: 'Recommendation assigned to auditee(s).',
      });
      closeAssign();
      await fetchQueue();
    } catch (e) {
      const msg = e.message || 'Failed to assign auditees.';
      if (msg.includes('current status')) {
        // The recommendation was already dispatched/assigned (stale queue entry).
        // Notify the director and drop it from the list instead of blocking the modal.
        showToast({ type: 'info', message: msg });
        closeAssign();
        await fetchQueue();
      } else {
        setModalError(msg);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const openDetail = (rec) => {
    closeAssign();
    navigate(`/recommendations/${rec.id}`);
  };

  const visibleRecs = useMemo(() => recs, [recs]);

  if (!isDirector) return null;

  return (
    <Navbar activePage="department-director-assign">
      <Toast toasts={toasts} remove={removeToast} />

      <div className="dda-page">
        <div className="dda-header">
          <div>
            <h1 className="dda-title">Assign to Auditees</h1>
            <p className="dda-subtitle">
              Recommendations dispatched by the Internal Audit Director to{' '}
              <strong>{department}</strong>. Assign each to one or more auditees.
            </p>
          </div>
          <NotificationBell />
        </div>

        <div className="dda-toolbar">
          <button
            className="dda-refresh"
            onClick={fetchQueue}
            disabled={loading || submitting}
          >
            {loading ? 'Loading…' : 'Refresh'}
          </button>
        </div>

        {visibleRecs.length === 0 ? (
          <div className="dda-empty">
            {loading
              ? 'Loading recommendations…'
              : 'No recommendations awaiting your assignment at the moment.'}
          </div>
        ) : (
          <div className="dda-table-wrap">
            <table className="dda-table">
              <thead>
                <tr>
                  <th>Recommendation No.</th>
                  <th>Finding Title</th>
                  <th>Type</th>
                  <th>Division / Unit</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {visibleRecs.map((rec) => (
                  <tr key={rec.id}>
                    <td>{rec.recommendationNumber || '—'}</td>
                    <td title={rec.findingTitle}>
                      {rec.findingTitle || '—'}
                    </td>
                    <td>{rec.recommendationType || '—'}</td>
                    <td>
                      {[rec.responsibleDivision, rec.responsibleUnit]
                        .filter(Boolean)
                        .join(' / ') || '—'}
                    </td>
                    <td className="dda-actions">
                      <button
                        className="dda-btn-assign"
                        onClick={() => openAssign(rec)}
                      >
                        Assign
                      </button>
                      <button
                        className="dda-btn-view"
                        onClick={() => openDetail(rec)}
                      >
                        View
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {assigning && (
        <div className="dda-modal-backdrop" onClick={closeAssign}>
          <div className="dda-modal" onClick={(e) => e.stopPropagation()}>
            <div className="dda-modal-header">
              <h2>Assign to auditee(s)</h2>
              <button
                className="dda-modal-close"
                onClick={closeAssign}
                disabled={submitting}
                aria-label="Close"
              >
                ×
              </button>
            </div>

            <div className="dda-modal-body">
              <div className="dda-modal-rec">
                <div>
                  <strong>No.:</strong>{' '}
                  {assigning.recommendationNumber || '—'}
                </div>
                <div>
                  <strong>Finding:</strong> {assigning.findingTitle || '—'}
                </div>
              </div>

              <p className="dda-modal-label">
                Select auditee(s) (departmental staff) to receive this
                recommendation:
              </p>

              {staff.length === 0 ? (
                <div className="dda-no-staff">
                  No departmental staff found in your department.
                </div>
              ) : (
                <div className="dda-staff-list">
                  {staff.map((u) => (
                    <label key={u.id} className="dda-staff-item">
                      <input
                        type="checkbox"
                        checked={selectedAuditees.includes(u.id)}
                        onChange={() => toggleAuditee(u.id)}
                      />
                      <span className="dda-staff-email">{u.email}</span>
                      {u.userId && (
                        <span className="dda-staff-id">{u.userId}</span>
                      )}
                    </label>
                  ))}
                </div>
              )}

              {modalError && <div className="dda-modal-error">{modalError}</div>}
            </div>

            <div className="dda-modal-footer">
              <button
                className="dda-btn-cancel"
                onClick={closeAssign}
                disabled={submitting}
              >
                Cancel
              </button>
              <button
                className="dda-btn-assign"
                onClick={handleAssign}
                disabled={submitting || staff.length === 0}
              >
                {submitting
                  ? 'Assigning…'
                  : `Assign (${selectedAuditees.length})`}
              </button>
            </div>
          </div>
        </div>
      )}
    </Navbar>
  );
};

export default DepartmentDirectorAssign;
