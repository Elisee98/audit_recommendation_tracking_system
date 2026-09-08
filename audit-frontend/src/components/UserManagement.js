import React, { useState, useEffect, useRef, useMemo } from 'react';
import { userManagementService } from '../services/api';
import {
  canAccessUserManagement,
  canManageExistingUsers,
  getUserRole,
  canApproveSignups,
  canManageSignupApprovalDelegation,
  isEligibleForSignupApprovalDelegation,
  delegationTrackForRole,
} from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import {
  ALL_DEPARTMENTS,
  defaultRoleForDepartment,
  rolesForDepartment,
  getSubUnitsForDepartment,
} from '../utils/departments';
import './UserManagement.css';

const ROLES = [
  'INTERNAL_AUDITOR',
  'QMS_AUDITOR',
  'DIRECTOR_IA',
  'TEAM_LEADER_QMS',
  'DEPARTMENTAL_STAFF',
  'DIRECTOR',
  'ASSISTANT_COMMISSIONER',
  'COMMISSIONER',
  'COMMISSIONER_GENERAL',
  'ADMIN',
];

const ROLE_META = {
  INTERNAL_AUDITOR:    { label: 'Internal Auditor',     color: '#1d4ed8', bg: '#dbeafe' },
  QMS_AUDITOR:         { label: 'QMS Auditor',           color: '#0f766e', bg: '#ccfbf1' },
  DIRECTOR_IA:         { label: 'Director IA',           color: '#7c3aed', bg: '#ede9fe' },
  TEAM_LEADER_QMS:     { label: 'Team Leader QMS',       color: '#b45309', bg: '#fef3c7' },
  DEPARTMENTAL_STAFF:  { label: 'Dept. Staff',           color: '#374151', bg: '#f3f4f6' },
  DIRECTOR:            { label: 'Director',              color: '#0369a1', bg: '#e0f2fe' },
  ASSISTANT_COMMISSIONER: { label: 'Assistant Commissioner', color: '#4338ca', bg: '#e0e7ff' },
  COMMISSIONER:        { label: 'Commissioner',          color: '#be185d', bg: '#fce7f3' },
  COMMISSIONER_GENERAL:{ label: 'Commissioner General',  color: '#be185d', bg: '#fce7f3' },
  ADMIN:               { label: 'Administrator',         color: '#0a2e5c', bg: '#e0e7ff' },
};

const canCreateUsers = (role) => role === 'ADMIN';

// Max ADMIN-delegated backup signup approvers per track (matches the backend)
const MAX_DELEGATED_APPROVERS_PER_TRACK = 2;

function RoleBadge({ role }) {
  const meta = ROLE_META[role] || { label: role, color: '#374151', bg: '#f3f4f6' };
  return (
    <span className="um-role-badge" style={{ color: meta.color, background: meta.bg }}>
      {meta.label}
    </span>
  );
}

function ConfirmModal({ message, onConfirm, onCancel, danger }) {
  return (
    <div className="um-overlay">
      <div className="um-modal um-modal-sm">
        <p className="um-confirm-msg">{message}</p>
        <div className="um-modal-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel}>Cancel</button>
          <button className={`um-btn ${danger ? 'um-btn-danger' : 'um-btn-primary'}`} onClick={onConfirm}>
            Confirm
          </button>
        </div>
      </div>
    </div>
  );
}

function UserActionsMenu({
  onEdit,
  onReset,
  onDelete,
  delegateVisible,
  isDelegated,
  onDelegate,
  onRevoke,
  delegateDisabled,
  delegateTitle,
}) {
  const [open, setOpen] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const handleClickOutside = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) setOpen(false);
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [open]);

  const run = (fn) => { setOpen(false); fn(); };

  return (
    <div className="um-actions" ref={menuRef}>
      {/* Edit — always visible, icon + label secondary button */}
      <button type="button" className="um-action-btn um-edit-btn" title="Edit user" aria-label="Edit user" onClick={() => run(onEdit)}>
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
        </svg>
        <span>Edit</span>
      </button>

      {/* More actions — ellipsis dropdown */}
      <div className="um-more">
        <button
          type="button"
          className={`um-action-btn um-more-btn${open ? ' um-more-btn--open' : ''}`}
          title="More actions"
          aria-label="More actions"
          aria-haspopup="menu"
          aria-expanded={open}
          onClick={() => setOpen((o) => !o)}
        >
          <svg viewBox="0 0 24 24" fill="currentColor">
            <circle cx="12" cy="5" r="1.5" />
            <circle cx="12" cy="12" r="1.5" />
            <circle cx="12" cy="19" r="1.5" />
          </svg>
        </button>

        {open && (
          <div className="um-more-menu" role="menu">
            <button type="button" role="menuitem" className="um-more-item" onClick={() => run(onReset)}>
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4" />
              </svg>
              Reset password
            </button>

            {delegateVisible && (
              <button
                type="button"
                role="menuitem"
                className="um-more-item"
                disabled={!isDelegated && delegateDisabled}
                title={delegateTitle}
                onClick={() => run(isDelegated ? onRevoke : onDelegate)}
              >
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                  {isDelegated && <polyline points="9 12 11 14 15 10" />}
                </svg>
                {isDelegated ? 'Revoke delegation' : 'Delegate approval'}
              </button>
            )}

            <div className="um-more-divider" />

            <button type="button" role="menuitem" className="um-more-item um-more-item--danger" onClick={() => run(onDelete)}>
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M3 6h18" />
                <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                <line x1="10" y1="11" x2="10" y2="17" />
                <line x1="14" y1="11" x2="14" y2="17" />
              </svg>
              Delete user
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

function EditModal({ user, onSave, onCancel }) {
  const [form, setForm] = useState(() => {
    if (user.role === 'ADMIN') return { ...user };
    const validRoles = rolesForDepartment(user.department);
    return {
      ...user,
      subUnit: user.subUnit || '',
      role: validRoles.includes(user.role)
        ? user.role
        : defaultRoleForDepartment(user.department),
    };
  });
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');

  const isBootstrapAdmin = form.role === 'ADMIN';
  const availableRoles = isBootstrapAdmin ? ['ADMIN'] : rolesForDepartment(form.department);
  const subUnits = getSubUnitsForDepartment(form.department);
  const set = (k, v) => setForm(f => {
    if (k !== 'department') return { ...f, [k]: v };
    const validRoles = rolesForDepartment(v);
    const role = validRoles.includes(f.role) ? f.role : defaultRoleForDepartment(v);
    return { ...f, department: v, subUnit: '', role };
  });

  const handleSave = async () => {
    if (!form.userId?.trim()) { setErr('User ID is required'); return; }
    if (!form.email?.trim())  { setErr('Email is required'); return; }
    if (!isBootstrapAdmin && !form.department) { setErr('Department is required'); return; }
    if (!form.role) { setErr('Role is required'); return; }
    setSaving(true);
    setErr('');
    try {
      await onSave(form);
    } catch (e) {
      setErr(e.message || 'Failed to save');
      setSaving(false);
    }
  };

  return (
    <div className="um-overlay">
      <div className="um-modal">
        <div className="um-modal-header">
          <h3>Edit User</h3>
          <button className="um-close" onClick={onCancel}>✕</button>
        </div>
        {err && <div className="um-alert um-alert-error">{err}</div>}
        <div className="um-modal-body">
          <div className="um-field">
            <label>User ID</label>
            <input value={form.userId || ''} onChange={e => set('userId', e.target.value)} />
          </div>
          <div className="um-field">
            <label>Email</label>
            <input type="email" value={form.email || ''} onChange={e => set('email', e.target.value)} />
          </div>
          <div className="um-field">
            <label>Phone</label>
            <input value={form.phone || ''} onChange={e => set('phone', e.target.value)} />
          </div>
          <div className="um-field">
            <label>Department</label>
            <select value={form.department || ''} onChange={e => set('department', e.target.value)} disabled={isBootstrapAdmin}>
              <option value="">— Select Department —</option>
              {ALL_DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
            </select>
          </div>
          {!isBootstrapAdmin && form.department && subUnits.length > 0 && (
            <div className="um-field">
              <label>Sub-Unit</label>
              <select value={form.subUnit || ''} onChange={e => set('subUnit', e.target.value)}>
                <option value="">— Select Sub-Unit —</option>
                {subUnits.map(s => <option key={s} value={s}>{s}</option>)}
              </select>
            </div>
          )}
          <div className="um-field">
            <label>Role</label>
            <select value={form.role || ''} onChange={e => set('role', e.target.value)} disabled={isBootstrapAdmin || !form.department}>
              {availableRoles.length !== 1 && <option value="">— Select Role —</option>}
              {availableRoles.map(r => (
                <option key={r} value={r}>{ROLE_META[r]?.label || r}</option>
              ))}
            </select>
          </div>
        </div>
        <div className="um-modal-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel} disabled={saving}>Cancel</button>
          <button className="um-btn um-btn-primary" onClick={handleSave} disabled={saving}>
            {saving ? 'Saving…' : 'Save Changes'}
          </button>
        </div>
      </div>
    </div>
  );
}

function ResetPasswordModal({ user, onSave, onCancel }) {
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');

  const handleSave = async () => {
    setSaving(true); setErr('');
    try {
      await onSave();
    } catch (e) {
      setErr(e.message || 'Failed to reset'); setSaving(false);
    }
  };

  return (
    <div className="um-overlay">
      <div className="um-modal um-modal-sm">
        <div className="um-modal-header">
          <h3>Reset Password</h3>
          <button className="um-close" onClick={onCancel}>✕</button>
        </div>
        <p className="um-subtitle">
          Reset the password for <strong>{user.email}</strong>? A temporary password will be
          generated and emailed to the user. They must change it at their next login.
        </p>
        {err && <div className="um-alert um-alert-error">{err}</div>}
        <div className="um-modal-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel} disabled={saving}>Cancel</button>
          <button className="um-btn um-btn-primary" onClick={handleSave} disabled={saving}>
            {saving ? 'Saving…' : 'Reset Password'}
          </button>
        </div>
      </div>
    </div>
  );
}

function CreateUserModal({ onSave, onCancel }) {
  const USER_ID_PATTERN = /^[a-zA-Z0-9_-]+$/;
  const PW_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;
  const [form, setForm] = useState({
    userId: '', email: '', phone: '', password: '', department: '', subUnit: '', role: ''
  });
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');
  const [userIdError, setUserIdError] = useState('');

  const availableRoles = rolesForDepartment(form.department);
  const subUnits = getSubUnitsForDepartment(form.department);
  const set = (k, v) => {
    setForm(f => k === 'department'
      ? { ...f, department: v, subUnit: '', role: defaultRoleForDepartment(v) }
      : { ...f, [k]: v });
    if (k === 'userId') {
      if (v && !USER_ID_PATTERN.test(v)) {
        setUserIdError('User ID can only contain letters, digits, underscores (_), and hyphens (-)');
      } else {
        setUserIdError('');
      }
    }
  };

  const handleSave = async () => {
    if (!form.userId?.trim()) { setErr('User ID is required'); return; }
    if (userIdError) { setErr(userIdError); return; }
    if (!form.email?.trim()) { setErr('Email is required'); return; }
    if (!form.phone?.trim()) { setErr('Phone is required'); return; }
    if (!form.department) { setErr('Department is required'); return; }
    if (!form.role) { setErr('Role is required'); return; }
    if (form.password) {
      if (!PW_PATTERN.test(form.password)) {
        setErr('Password must be 8+ characters with an uppercase letter, a lowercase letter, and a number');
        return;
      }
      if (form.password !== confirmPassword) {
        setErr('Passwords do not match');
        return;
      }
    }
    setSaving(true); setErr('');
    try {
      await onSave(form);
    } catch (e) {
      setErr(e.message || 'Failed to create user');
      setSaving(false);
    }
  };

  return (
    <div className="um-overlay">
      <div className="um-modal">
        <div className="um-modal-header">
          <h3>Create New User</h3>
          <button className="um-close" onClick={onCancel}>✕</button>
        </div>
        {err && <div className="um-alert um-alert-error">{err}</div>}
        <div className="um-modal-body">
          <div className="um-field">
            <label>User ID *</label>
            <input
              value={form.userId}
              onChange={e => set('userId', e.target.value)}
              placeholder="Letters, digits, _ or - only"
            />
            {userIdError && (
              <div style={{ color: '#dc2626', fontSize: '0.75rem', marginTop: '2px' }}>{userIdError}</div>
            )}
          </div>
          <div className="um-field">
            <label>Email *</label>
            <input type="email" value={form.email} onChange={e => set('email', e.target.value)} />
          </div>
          <div className="um-field">
            <label>Phone *</label>
            <input value={form.phone} onChange={e => set('phone', e.target.value)} placeholder="e.g. 0783000000" />
          </div>
          <div className="um-field">
            <label>Password</label>
            <input
              type="password"
              value={form.password}
              onChange={e => set('password', e.target.value)}
              placeholder="Optional — 8+ chars, upper &amp; lower case, number"
            />
          </div>
          <div className="um-field">
            <label>Confirm Password</label>
            <input
              type="password"
              value={confirmPassword}
              onChange={e => setConfirmPassword(e.target.value)}
              placeholder="Re-enter the password"
            />
          </div>
          <div className="um-field">
            <label>Department</label>
            <select value={form.department} onChange={e => set('department', e.target.value)}>
              <option value="">— Select Department —</option>
              {ALL_DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
            </select>
          </div>
          {form.department && subUnits.length > 0 && (
            <div className="um-field">
              <label>Sub-Unit</label>
              <select value={form.subUnit} onChange={e => set('subUnit', e.target.value)}>
                <option value="">— Select Sub-Unit —</option>
                {subUnits.map(s => <option key={s} value={s}>{s}</option>)}
              </select>
            </div>
          )}
          <div className="um-field">
            <label>Role *</label>
            <select value={form.role} onChange={e => set('role', e.target.value)} disabled={!form.department}>
              {availableRoles.length !== 1 && <option value="">— Select Role —</option>}
              {availableRoles.map(r => <option key={r} value={r}>{ROLE_META[r]?.label || r}</option>)}
            </select>
          </div>
          <p className="um-subtitle" style={{ marginTop: '4px' }}>
            Optional: set an initial password for the user. Leave it blank and a temporary
            password will be generated and emailed instead.
          </p>
        </div>
        <div className="um-modal-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel} disabled={saving}>Cancel</button>
          <button className="um-btn um-btn-primary" onClick={handleSave} disabled={saving || !!userIdError}>
            {saving ? 'Creating…' : 'Create User'}
          </button>
        </div>
      </div>
    </div>
  );
}

function SignupApproversPanel({ users, onDelegate, onRevoke }) {
  const tracks = [
    { key: 'AUDIT', role: 'INTERNAL_AUDITOR', label: 'Internal Audit + Department Staff' },
    { key: 'QMS', role: 'QMS_AUDITOR', label: 'Quality Management System' },
  ];
  return (
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '16px' }}>
      {tracks.map(t => {
        const eligible = users.filter(u => u.role === t.role && !u.deleted);
        const delegated = eligible.filter(u => u.signupApprovalDelegated === true);
        const available = eligible.filter(u => u.signupApprovalDelegated !== true);
        const maxed = delegated.length >= MAX_DELEGATED_APPROVERS_PER_TRACK;
        return (
          <div key={t.key} style={{ border: '1px solid var(--color-border)', borderRadius: '10px', padding: '14px', background: 'var(--color-surface)' }}>
            <div style={{ fontSize: '0.78rem', fontWeight: 700, letterSpacing: '0.04em', color: 'var(--color-text-muted)', marginBottom: '10px' }}>
              {t.label.toUpperCase()}
            </div>

            <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', marginBottom: '4px' }}>
              Delegated approvers ({delegated.length}/{MAX_DELEGATED_APPROVERS_PER_TRACK})
            </div>
            {delegated.length === 0 ? (
              <div style={{ fontSize: '0.82rem', color: 'var(--color-text-muted)', fontStyle: 'italic', marginBottom: '10px' }}>
                No delegated approvers yet. Delegated auditors can approve/reject new signups for this track.
              </div>
            ) : (
              delegated.map(u => (
                <div key={u.id} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '8px', padding: '6px 8px', borderRadius: '8px', background: '#e0e7ff', marginBottom: '6px' }}>
                  <span style={{ fontSize: '0.82rem', color: '#0a2e5c', fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis' }}>{u.email}</span>
                  <button className="um-btn-icon um-btn-del" title="Remove backup signup approval" onClick={() => onRevoke(u)}>Revoke</button>
                </div>
              ))
            )}

            {available.length > 0 && (
              <>
                <div style={{ fontSize: '0.75rem', fontWeight: 600, color: 'var(--color-text-muted)', margin: '8px 0 4px' }}>Eligible auditors</div>
                {available.map(u => (
                  <div key={u.id} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '8px', padding: '6px 8px', borderRadius: '8px', background: 'var(--color-surface-alt)', marginBottom: '6px' }}>
                    <span style={{ fontSize: '0.82rem', overflow: 'hidden', textOverflow: 'ellipsis' }}>{u.email}</span>
                    <button
                      className="um-btn-icon um-btn-key"
                      title={maxed ? `Maximum of ${MAX_DELEGATED_APPROVERS_PER_TRACK} backup approvers reached for this track` : 'Grant backup signup approval'}
                      disabled={maxed}
                      onClick={() => onDelegate(u)}
                    >Delegate</button>
                  </div>
                ))}
              </>
            )}
          </div>
        );
      })}
    </div>
  );
}

const UserManagement = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();

  const [users,       setUsers]       = useState([]);
  const [loading,     setLoading]     = useState(true);
  const [userRole,    setUserRole]    = useState(null);
  const [userEmail,   setUserEmail]   = useState('');
  const [isDelegatedApprover, setIsDelegatedApprover] = useState(
    () => localStorage.getItem('signupApprovalDelegated') === 'true'
  );
  const [search,      setSearch]      = useState('');
  const [roleFilter,  setRoleFilter]  = useState('');

  const [editUser,    setEditUser]    = useState(null);
  const [resetUser,   setResetUser]   = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [activeTab, setActiveTab] = useState('users'); // 'users' | 'pending'
  const [pendingRequests, setPendingRequests] = useState([]);
  const [pendingLoading, setPendingLoading] = useState(false);
  const [rejectTarget, setRejectTarget] = useState(null); // { id, userId, email }
  const [rejectReason, setRejectReason] = useState('');
  const UM_PAGE_SIZE = 10;
  const [usersPage,   setUsersPage]   = useState(1);
  const [pendingPage, setPendingPage] = useState(1);
  const [uSortField,  setUSortField]  = useState('createdAt');
  const [uSortDir,    setUSSortDir]   = useState('desc');

  const handleUSort = (field) => {
    setUSSortDir(d => uSortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'asc');
    setUSortField(field);
    setUsersPage(1);
  };

  const USortIcon = ({ field }) => {
    if (uSortField !== field) return <span style={{ marginLeft: 4, opacity: 0.35 }}>↕</span>;
    return <span style={{ marginLeft: 4, color: 'var(--color-primary)' }}>{uSortDir === 'asc' ? '↑' : '↓'}</span>;
  };

  useEffect(() => {
    const role  = getUserRole();
    const email = localStorage.getItem('userEmail');
    setUserRole(role);
    setUserEmail(email || '');

    if (!role || !email) return;

    const initializeAccess = async () => {
      try {
        const currentUser = await userManagementService.getUserByEmail(email);
        const delegated = currentUser.signupApprovalDelegated === true;
        localStorage.setItem('signupApprovalDelegated', String(delegated));
        setIsDelegatedApprover(delegated);

        if (!canAccessUserManagement(role, delegated)) {
          navigate('/home');
          return;
        }
        if (canManageExistingUsers(role)) {
          setActiveTab('users');
          await loadUsers();
          if (canApproveSignups(role, delegated)) await loadPendingRequests();
        } else {
          setActiveTab('pending');
          setLoading(false);
          await loadPendingRequests();
        }
      } catch (err) {
        showToast({ type: 'error', message: err.message || 'Failed to verify user access' });
        navigate('/home');
      }
    };

    initializeAccess();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [navigate]);

  useEffect(() => {
    const handleDelegationChange = (event) => {
      if (userRole !== 'INTERNAL_AUDITOR' && userRole !== 'QMS_AUDITOR') return;
      const delegated = event.detail === true;
      setIsDelegatedApprover(delegated);
      if (!delegated) navigate('/home');
    };
    window.addEventListener('signup-delegation-changed', handleDelegationChange);
    return () => window.removeEventListener('signup-delegation-changed', handleDelegationChange);
  }, [navigate, userRole]);

  const loadUsers = async () => {
    try {
      setLoading(true);
      const data = await userManagementService.getAllUsers();
      setUsers(data);
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to load users' });
      return false;
    } finally {
      setLoading(false);
    }
  };

  const handleSaveEdit = async (form) => {
    await userManagementService.updateUser(form.id, {
      userId:     form.userId,
      email:      form.email,
      phone:      form.phone,
      department: form.department,
      subUnit:    form.subUnit || null,
      role:       form.role,
    });
    setEditUser(null);
    showToast({ type: 'success', message: 'User updated successfully' });
    loadUsers();
  };

  const handleSavePassword = async () => {
    await userManagementService.resetPassword(resetUser.id, null, 'Reset by administrator');
    setResetUser(null);
    showToast({ type: 'success', message: `Temporary password emailed to ${resetUser.email}` });
  };

  const handleConfirmDelete = async () => {
    try {
      await userManagementService.deleteUser(deleteTarget.id);
      setDeleteTarget(null);
      showToast({ type: 'success', message: 'User deactivated' });
      loadUsers();
    } catch (err) {
      setDeleteTarget(null);
      showToast({ type: 'error', message: err.message || 'Failed to deactivate user' });
    }
  };

  const handleReenable = async (user) => {
    try {
      await userManagementService.activateUser(user.id);
      showToast({ type: 'success', message: `User ${user.userId} re-enabled` });
      loadUsers();
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to re-enable user' });
    }
  };

  const handleAssignDelegation = async (user) => {
    try {
      await userManagementService.assignSignupApprovalDelegation(user.id);
      showToast({ type: 'success', message: `${user.email} is now a backup signup approver (${delegationTrackForRole(user.role)} track)` });
      loadUsers();
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to assign delegation' });
    }
  };

  const handleRemoveDelegation = async (user) => {
    try {
      await userManagementService.removeSignupApprovalDelegation(user.id);
      showToast({ type: 'success', message: `Signup approval delegation removed from ${user.email}` });
      loadUsers();
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to remove delegation' });
    }
  };

  const loadPendingRequests = async () => {
    try {
      setPendingLoading(true);
      const data = await userManagementService.getSignupRequests();
      setPendingRequests(data);
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to load pending requests' });
    } finally {
      setPendingLoading(false);
    }
  };

  const handleCreateUser = async (form) => {
    await userManagementService.createUser({ ...form, subUnit: form.subUnit || null });
    setShowCreateModal(false);
    showToast({ type: 'success', message: 'User created successfully' });
    loadUsers();
  };

  const handleApprove = async (id) => {
    try {
      await userManagementService.approveSignupRequest(id);
      showToast({ type: 'success', message: 'Request approved, user account created' });
      loadPendingRequests();
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to approve request' });
    }
  };

  const handleReject = async () => {
    if (!rejectReason.trim()) {
      showToast({ type: 'error', message: 'Please provide a rejection reason' });
      return;
    }
    try {
      await userManagementService.rejectSignupRequest(rejectTarget.id, rejectReason);
      setRejectTarget(null);
      setRejectReason('');
      showToast({ type: 'success', message: 'Request rejected' });
      loadPendingRequests();
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to reject request' });
    }
  };

  const formatDate = (d) => {
    if (!d) return '—';
    return new Date(d).toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
  };

  // Stats
  const roleCounts = ROLES.reduce((acc, r) => {
    acc[r] = users.filter(u => u.role === r).length;
    return acc;
  }, {});

  const delegatedCountFor = (role) =>
    users.filter(u => u.role === role && u.signupApprovalDelegated === true).length;

  const sortedFiltered = useMemo(() => {
    const q = search.toLowerCase();
    const flt = users.filter(u => {
      const matchesSearch = !q
        || u.userId?.toLowerCase().includes(q)
        || u.email?.toLowerCase().includes(q)
        || u.department?.toLowerCase().includes(q);
      const matchesRole = !roleFilter || u.role === roleFilter;
      return matchesSearch && matchesRole;
    });
    const dir = uSortDir === 'asc' ? 1 : -1;
    return flt.sort((a, b) => {
      switch (uSortField) {
        case 'userId':     return dir * (a.userId || '').localeCompare(b.userId || '');
        case 'email':      return dir * (a.email || '').localeCompare(b.email || '');
        case 'department': return dir * (a.department || '').localeCompare(b.department || '');
        case 'role':       return dir * (a.role || '').localeCompare(b.role || '');
        default:           return dir * ((a.createdAt || '') < (b.createdAt || '') ? -1 : 1);
      }
    });
  }, [users, search, roleFilter, uSortField, uSortDir]);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { setUsersPage(1); }, [search, roleFilter]);

  const uTotalPages  = Math.max(1, Math.ceil(sortedFiltered.length / UM_PAGE_SIZE));
  const pagedUsers   = sortedFiltered.slice((usersPage - 1) * UM_PAGE_SIZE, usersPage * UM_PAGE_SIZE);
  const pTotalPages  = Math.max(1, Math.ceil(pendingRequests.length / UM_PAGE_SIZE));
  const pagedPending = pendingRequests.slice((pendingPage - 1) * UM_PAGE_SIZE, pendingPage * UM_PAGE_SIZE);

  const renderPagination = (page, totalPages, setPage) => {
    if (totalPages <= 1) return null;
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
      <div style={{ display: 'flex', gap: '4px', justifyContent: 'center', marginTop: '12px', flexWrap: 'wrap' }}>
        <button className="um-btn um-btn-ghost um-btn-sm" onClick={() => setPage(p => Math.max(1, p - 1))} disabled={page === 1}>‹</button>
        {pages.map((p, i) =>
          p === '…'
            ? <span key={`e${i}`} style={{ padding: '4px 8px', color: 'var(--color-text-muted)' }}>…</span>
            : <button key={p} className={`um-btn um-btn-sm ${page === p ? 'um-btn-primary' : 'um-btn-ghost'}`} onClick={() => setPage(p)}>{p}</button>
        )}
        <button className="um-btn um-btn-ghost um-btn-sm" onClick={() => setPage(p => Math.min(totalPages, p + 1))} disabled={page === totalPages}>›</button>
      </div>
    );
  };

  if (!userRole) return <div className="um-page"><div className="um-loading">Loading…</div></div>;

  if (!canAccessUserManagement(userRole, isDelegatedApprover)) {
    return (
      <div className="um-page">
        <div className="um-empty">
          <div className="um-empty-icon">🔒</div>
          <h2>Access Denied</h2>
          <p>Only ADMIN and authorized signup approvers can access this page.</p>
          <button className="um-btn um-btn-primary" onClick={() => navigate('/home')}>Go to Home</button>
        </div>
      </div>
    );
  }

  return (
    <Navbar activePage="users">
    <div className="um-page">
      <Toast toasts={toasts} remove={removeToast} />

      {/* Modals */}
      {showCreateModal && userRole === 'ADMIN' && (
        <CreateUserModal
          onSave={handleCreateUser}
          onCancel={() => setShowCreateModal(false)}
        />
      )}
      {editUser && (
        <EditModal
          user={editUser}
          onSave={handleSaveEdit}
          onCancel={() => setEditUser(null)}
        />
      )}
      {resetUser && (
        <ResetPasswordModal
          user={resetUser}
          onSave={handleSavePassword}
          onCancel={() => setResetUser(null)}
        />
      )}
      {deleteTarget && (
        <ConfirmModal
          message={`Deactivate user "${deleteTarget.userId}" (${deleteTarget.email})? They will no longer be able to log in but their data will be kept.`}
          danger
          onConfirm={handleConfirmDelete}
          onCancel={() => setDeleteTarget(null)}
        />
      )}

      {/* Header */}
      <header className="um-header">
        <div className="um-header-inner">
          <div className="um-header-left">
            <img src="/Logo.jpeg" alt="RRA" className="um-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="um-title">{canManageExistingUsers(userRole) ? 'User Management' : 'Signup Requests'}</h1>
              <p className="um-subtitle">
                {canManageExistingUsers(userRole) ? 'Manage system accounts and roles' : 'Review signup requests assigned to your audit track'}
              </p>
            </div>
          </div>
          <div className="um-header-right">
            <NotificationBell userEmail={userEmail} />
            <button className="um-btn um-btn-ghost" onClick={() => navigate('/home')}>← Back</button>
          </div>
        </div>
      </header>

      <main className="um-main">
        {/* Stats row */}
        {canManageExistingUsers(userRole) && <div className="um-stats">
          <div className="um-stat-card um-stat-total">
            <span className="um-stat-num">{users.length}</span>
            <span className="um-stat-lbl">Total Users</span>
          </div>
          {ROLES.map(r => (
            <div key={r} className="um-stat-card" style={{ borderTop: `3px solid ${ROLE_META[r].color}` }}>
              <span className="um-stat-num" style={{ color: ROLE_META[r].color }}>{roleCounts[r]}</span>
              <span className="um-stat-lbl">{ROLE_META[r].label}</span>
            </div>
          ))}
        </div>}

        {/* Signup Approval Delegation — ADMIN only */}
        {userRole && canManageSignupApprovalDelegation(userRole) && (
          <div style={{ marginBottom: '16px' }}>
            <div style={{ fontSize: '0.78rem', fontWeight: 700, letterSpacing: '0.04em', color: 'var(--color-text-muted)' }}>
              SIGNUP APPROVAL DELEGATION
            </div>
            <p style={{ fontSize: '0.82rem', color: 'var(--color-text-muted)', margin: '4px 0 10px' }}>
              Grant an auditor backup approval rights. Internal Audit delegates also handle
              Department Staff signups; QMS delegates handle QMS signups. Admin can't approve directly.
            </p>
            <SignupApproversPanel
              users={users}
              onDelegate={handleAssignDelegation}
              onRevoke={handleRemoveDelegation}
            />
          </div>
        )}

        {/* Tabs — show Pending Requests tab to all approvers */}
        {canManageExistingUsers(userRole) && canApproveSignups(userRole, isDelegatedApprover) && (
          <div className="um-tabs" style={{ display: 'flex', gap: '8px', marginBottom: '16px' }}>
            <button
              className={`um-btn ${activeTab === 'users' ? 'um-btn-primary' : 'um-btn-ghost'}`}
              onClick={() => setActiveTab('users')}
            >
              All Users
            </button>
            <button
              className={`um-btn ${activeTab === 'pending' ? 'um-btn-primary' : 'um-btn-ghost'}`}
              onClick={() => { setActiveTab('pending'); loadPendingRequests(); }}
            >
              Pending Requests
              {pendingRequests.length > 0 && (
                <span style={{ marginLeft: '6px', background: '#ef4444', color: '#fff', borderRadius: '999px', padding: '0 7px', fontSize: '0.75rem' }}>
                  {pendingRequests.length}
                </span>
              )}
            </button>
          </div>
        )}

        {/* Toolbar */}
        {canManageExistingUsers(userRole) && activeTab === 'users' && <div className="um-toolbar">
          <div className="um-search-wrap">
            <span className="um-search-icon">🔍</span>
            <input
              className="um-search"
              placeholder="Search by name, email, or department…"
              value={search}
              onChange={e => setSearch(e.target.value)}
            />
            {search && <button className="um-clear" onClick={() => setSearch('')}>✕</button>}
          </div>
          <select className="um-role-filter" value={roleFilter} onChange={e => setRoleFilter(e.target.value)}>
            <option value="">All Roles</option>
            {ROLES.map(r => <option key={r} value={r}>{ROLE_META[r].label}</option>)}
          </select>
          <button className="um-btn um-btn-ghost um-btn-sm" onClick={loadUsers}>↺ Refresh</button>
          {canCreateUsers(userRole) && (
            <button className="um-btn um-btn-primary um-btn-sm" onClick={() => setShowCreateModal(true)}>
              + Create User
            </button>
          )}
        </div>}

        {/* Table / Pending */}
        {activeTab === 'pending' && canApproveSignups(userRole, isDelegatedApprover) ? (
          <div>
            <h2 style={{ fontSize: '1.1rem', fontWeight: 600, marginBottom: '12px' }}>Pending Signup Requests</h2>
            {/* Reject reason modal */}
            {rejectTarget && (
              <div className="um-overlay">
                <div className="um-modal um-modal-sm">
                  <div className="um-modal-header">
                    <h3>Reject Request</h3>
                    <button className="um-close" onClick={() => { setRejectTarget(null); setRejectReason(''); }}>✕</button>
                  </div>
                  <p className="um-subtitle">Rejecting request from <strong>{rejectTarget.email}</strong></p>
                  <div className="um-modal-body">
                    <div className="um-field">
                      <label>Reason *</label>
                      <textarea
                        value={rejectReason}
                        onChange={e => setRejectReason(e.target.value)}
                        placeholder="Provide a reason for rejection…"
                        rows={3}
                        style={{ width: '100%', padding: '8px', border: '1px solid #d1d5db', borderRadius: '6px' }}
                      />
                    </div>
                  </div>
                  <div className="um-modal-footer">
                    <button className="um-btn um-btn-ghost" onClick={() => { setRejectTarget(null); setRejectReason(''); }}>Cancel</button>
                    <button className="um-btn um-btn-danger" onClick={handleReject}>Reject</button>
                  </div>
                </div>
              </div>
            )}
            {pendingLoading ? (
              <div className="um-loading">Loading pending requests…</div>
            ) : pendingRequests.length === 0 ? (
              <div className="um-empty">
                <div className="um-empty-icon">✅</div>
                <p>No pending signup requests.</p>
              </div>
            ) : (
              <div className="um-table-wrap table-scrollbar-safe">
                <table className="um-table">
                  <thead>
                    <tr>
                      <th>User ID</th>
                      <th>Email</th>
                      <th>Phone</th>
                      <th>Department</th>
                      <th>Requested Role</th>
                      <th>Submitted</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {pagedPending.map(req => (
                      <tr key={req.id}>
                        <td className="um-userid">{req.userId}</td>
                        <td className="um-email">{req.email}</td>
                        <td>{req.phone || '—'}</td>
                        <td className="um-dept" title={req.department}>{req.department || '—'}</td>
                        <td><RoleBadge role={req.requestedRole} /></td>
                        <td>{formatDate(req.createdAt)}</td>
                        <td className="um-actions">
                          <button
                            className="um-btn-icon um-btn-edit"
                            style={{ background: '#d1fae5', color: '#065f46' }}
                            onClick={() => handleApprove(req.id)}
                          >
                            ✓ Approve
                          </button>
                          <button
                            className="um-btn-icon um-btn-del"
                            onClick={() => { setRejectTarget(req); setRejectReason(''); }}
                          >
                            ✕ Reject
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div className="um-count">{pendingRequests.length} pending request(s)</div>
                {renderPagination(pendingPage, pTotalPages, setPendingPage)}
              </div>
            )}
          </div>
        ) : (
          /* existing users table block */
          loading ? (
            <div className="um-loading">Loading users…</div>
          ) : sortedFiltered.length === 0 ? (
            <div className="um-empty">
              <div className="um-empty-icon">👤</div>
              <p>{search || roleFilter ? 'No users match your filter.' : 'No users found.'}</p>
            </div>
          ) : (
            <div className="um-table-wrap table-scrollbar-safe">
              <table className="um-table">
                <thead>
                  <tr>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleUSort('userId')}>User ID<USortIcon field="userId"/></th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleUSort('email')}>Email<USortIcon field="email"/></th>
                    <th>Phone</th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleUSort('department')}>Department<USortIcon field="department"/></th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleUSort('role')}>Role<USortIcon field="role"/></th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleUSort('createdAt')}>Joined<USortIcon field="createdAt"/></th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {pagedUsers.map(user => (
                    <tr key={user.id} style={user.deleted ? { opacity: 0.55 } : undefined}>
                      <td className="um-userid">{user.userId}</td>
                      <td className="um-email">{user.email}</td>
                      <td>{user.phone || '—'}</td>
                      <td className="um-dept" title={user.department}>{user.department || '—'}</td>
                      <td>
                        {user.deleted
                          ? <span style={{ display:'inline-block', padding:'2px 8px', borderRadius:'12px', fontSize:'0.75rem', fontWeight:600, background:'#fee2e2', color:'#991b1b' }}>Deleted</span>
                          : <><RoleBadge role={user.role} />
                            {user.signupApprovalDelegated === true && (
                              <span style={{ display:'inline-block', padding:'2px 8px', borderRadius:'12px', fontSize:'0.75rem', fontWeight:600, marginLeft:6, background:'#e0e7ff', color:'#0a2e5c' }} title="ADMIN-delegated backup signup approver">Delegated</span>
                            )}</>}
                      </td>
                      <td>{formatDate(user.createdAt)}</td>
                      <td className="um-actions">
                        {user.deleted ? (
                          <>
                            <span style={{ fontSize:'0.8rem', color:'var(--text-muted, #9ca3af)', fontStyle:'italic' }}>Account deactivated</span>
                            {(userRole === 'ADMIN' || user.role !== 'ADMIN') && (
                              <button className="um-btn-icon um-btn-edit" title="Re-enable user" onClick={() => handleReenable(user)}>Re-enable</button>
                            )}
                          </>
                        ) : user.role === 'ADMIN' && userRole !== 'ADMIN' ? (
                          <span style={{ fontSize:'0.8rem', color:'var(--text-muted, #9ca3af)', fontStyle:'italic' }}>Protected account</span>
                        ) : (
                          <UserActionsMenu
                            onEdit={() => setEditUser({ ...user })}
                            onReset={() => setResetUser(user)}
                            onDelete={() => setDeleteTarget(user)}
                            delegateVisible={canManageSignupApprovalDelegation(userRole) && isEligibleForSignupApprovalDelegation(user.role)}
                            isDelegated={user.signupApprovalDelegated === true}
                            onDelegate={() => handleAssignDelegation(user)}
                            onRevoke={() => handleRemoveDelegation(user)}
                            delegateDisabled={delegatedCountFor(user.role) >= MAX_DELEGATED_APPROVERS_PER_TRACK}
                            delegateTitle={delegatedCountFor(user.role) >= MAX_DELEGATED_APPROVERS_PER_TRACK
                              ? `Maximum of ${MAX_DELEGATED_APPROVERS_PER_TRACK} backup approvers reached for the ${delegationTrackForRole(user.role)} track`
                              : `Grant backup signup approval (${delegationTrackForRole(user.role)} track)`}
                          />
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <div className="um-count">{sortedFiltered.length} of {users.length} users shown</div>
              {renderPagination(usersPage, uTotalPages, setUsersPage)}
            </div>
          )
        )}
      </main>
    </div>
    </Navbar>
  );
};

export default UserManagement;
