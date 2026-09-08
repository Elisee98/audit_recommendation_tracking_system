import React, { useState } from 'react';
import { auditRecommendationService } from '../services/api';
import { ALL_DEPARTMENTS, getSubUnitsForDepartment } from '../utils/departments';

/**
 * Shared "Reassign to Another Department" modal.
 *
 * Props:
 *  - rec           recommendation being reassigned (null hides the modal)
 *  - departments   list of department names to offer (defaults to ALL_DEPARTMENTS)
 *  - showToast     toast helper ({type, message, subMessage})
 *  - onClose       called when the user dismisses/cancels
 *  - onReassigned  optional; called with the created linked record after success
 */
const ReassignModal = ({ rec, departments = ALL_DEPARTMENTS, showToast, onClose, onReassigned }) => {
  const [targetDepartment, setTargetDepartment] = useState('');
  const [targetSubUnit, setTargetSubUnit] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (!rec) return null;

  const close = () => {
    if (submitting) return;
    setTargetDepartment('');
    setTargetSubUnit('');
    setReason('');
    onClose?.();
  };

  const options = [...new Set(departments.map((d) => (typeof d === 'object' && d.name) ? d.name : d).filter(Boolean))].sort();
  const subUnits = getSubUnitsForDepartment(targetDepartment);

  const handleDepartmentChange = (value) => {
    setTargetDepartment(value);
    setTargetSubUnit('');
  };

  const handleSubmit = async () => {
    if (!targetDepartment) {
      showToast?.({ type: 'warning', message: 'Department required', subMessage: 'Please choose a target department for the reassignment.' });
      return;
    }
    if (targetDepartment === rec.responsibleDepartment) {
      showToast?.({ type: 'warning', message: 'Same department', subMessage: 'Choose a department different from the current one.' });
      return;
    }
    setSubmitting(true);
    try {
      const updated = await auditRecommendationService.reassignRecommendation(rec.id, targetDepartment, reason, targetSubUnit || null);
      showToast?.({ type: 'success', message: 'Reassigned', subMessage: `${rec.recommendationNumber} was cloned to ${targetDepartment}. The new department can now respond.` });
      onReassigned?.(updated);
      setTargetDepartment('');
      setTargetSubUnit('');
      setReason('');
      onClose?.();
    } catch (e) {
      showToast?.({ type: 'error', message: 'Reassignment failed', subMessage: e.message || 'Please try again.' });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      style={{ position: 'fixed', inset: 0, zIndex: 1000, background: 'rgba(15,23,42,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem' }}
      onClick={close}
    >
      <div
        style={{ background: 'var(--color-surface)', borderRadius: '16px', maxWidth: 520, width: '100%', padding: '1.75rem', boxShadow: '0 20px 50px rgba(0,0,0,0.25)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: '0.75rem' }}>
          <div>
            <h3 style={{ margin: 0, fontSize: '1.1rem', color: 'var(--color-heading)' }}>Reassign to Another Department</h3>
            <p style={{ margin: '0.35rem 0 0', fontSize: '0.85rem', color: 'var(--color-text-muted)' }}>
              {rec.recommendationNumber} · {rec.findingTitle}
            </p>
          </div>
          <button onClick={close} disabled={submitting} style={{ border: 'none', background: 'transparent', color: 'var(--color-text-muted)', fontSize: '1.3rem', cursor: 'pointer', lineHeight: 1 }}>×</button>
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
          value={targetDepartment}
          onChange={(e) => handleDepartmentChange(e.target.value)}
          style={{
            width: '100%', padding: '0.65rem 0.85rem', borderRadius: '8px',
            border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
            color: 'var(--color-text)', background: 'var(--color-surface)', boxSizing: 'border-box', marginBottom: '1.25rem',
          }}
        >
          <option value="">— Choose a department —</option>
          {options
            .filter((d) => d !== rec.responsibleDepartment)
            .map((d) => (
              <option key={d} value={d}>{d}</option>
            ))}
        </select>

        {targetDepartment && subUnits.length > 0 && (
          <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
            Target sub-unit
          </label>
        )}
        {targetDepartment && subUnits.length > 0 && (
          <select
            value={targetSubUnit}
            onChange={(e) => setTargetSubUnit(e.target.value)}
            style={{
              width: '100%', padding: '0.65rem 0.85rem', borderRadius: '8px',
              border: '2px solid var(--color-border-strong)', fontSize: '0.9rem',
              color: 'var(--color-text)', background: 'var(--color-surface)', boxSizing: 'border-box', marginBottom: '1.25rem',
            }}
          >
            <option value="">— Choose a sub-unit —</option>
            {subUnits.map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        )}

        <label style={{ display: 'block', fontWeight: 600, fontSize: '0.88rem', marginBottom: '0.4rem', color: 'var(--color-text)' }}>
          Reason (optional)
        </label>
        <textarea
          value={reason}
          onChange={(e) => setReason(e.target.value)}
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
          <button onClick={close} disabled={submitting} className="btn-secondary">
            Cancel
          </button>
          <button className="btn-submit" onClick={handleSubmit} disabled={submitting || !targetDepartment}>
            {submitting ? 'Reassigning...' : 'Reassign'}
          </button>
        </div>
      </div>
    </div>
  );
};

export default ReassignModal;
