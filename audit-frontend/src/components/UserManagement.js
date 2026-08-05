import React, { useState, useEffect, useMemo } from 'react';
import { userManagementService } from '../services/api';
import { canAccessAdminFeatures, getUserRole } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import './UserManagement.css';

const ROLES = [
  'INTERNAL_AUDITOR',
  'QMS_AUDITOR',
  'DIRECTOR_IA',
  'TEAM_LEADER_QMS',
  'DEPARTMENTAL_STAFF',
  'COMMISSIONER_GENERAL',
];

const ROLE_META = {
  INTERNAL_AUDITOR:    { label: 'Internal Auditor',     color: '#1d4ed8', bg: '#dbeafe' },
  QMS_AUDITOR:         { label: 'QMS Auditor',           color: '#0f766e', bg: '#ccfbf1' },
  DIRECTOR_IA:         { label: 'Director IA',           color: '#7c3aed', bg: '#ede9fe' },
  TEAM_LEADER_QMS:     { label: 'Team Leader QMS',       color: '#b45309', bg: '#fef3c7' },
  DEPARTMENTAL_STAFF:  { label: 'Dept. Staff',           color: '#374151', bg: '#f3f4f6' },
  COMMISSIONER_GENERAL:{ label: 'Commissioner General',  color: '#be185d', bg: '#fce7f3' },
};

const canDirectlyManageUsers = (role) =>
  role === 'DIRECTOR_IA' || role === 'TEAM_LEADER_QMS';

// Only directors approve/reject signup requests
const canApproveSignups = (role) =>
  role === 'DIRECTOR_IA' || role === 'TEAM_LEADER_QMS';

const DEPARTMENTS = [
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

function EditModal({ user, onSave, onCancel }) {
  const [form, setForm] = useState({ ...user });
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }));

  const handleSave = async () => {
    if (!form.userId?.trim()) { setErr('User ID is required'); return; }
    if (!form.email?.trim())  { setErr('Email is required'); return; }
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
            <select value={form.department || ''} onChange={e => set('department', e.target.value)}>
              <option value="">— Select Department —</option>
              {DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
            </select>
          </div>
          <div className="um-field">
            <label>Role</label>
            <select value={form.role || ''} onChange={e => set('role', e.target.value)}>
              {ROLES.map(r => (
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
  const [password, setPassword]   = useState('');
  const [confirm,  setConfirm]    = useState('');
  const [saving,   setSaving]     = useState(false);
  const [err,      setErr]        = useState('');

  const handleSave = async () => {
    if (password.length < 6)    { setErr('Password must be at least 6 characters'); return; }
    if (password !== confirm)   { setErr('Passwords do not match'); return; }
    setSaving(true); setErr('');
    try {
      await onSave(password);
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
        <p className="um-subtitle">Setting new password for <strong>{user.email}</strong></p>
        {err && <div className="um-alert um-alert-error">{err}</div>}
        <div className="um-modal-body">
          <div className="um-field">
            <label>New Password</label>
            <input type="password" value={password} onChange={e => setPassword(e.target.value)} placeholder="Min. 6 characters" />
          </div>
          <div className="um-field">
            <label>Confirm Password</label>
            <input type="password" value={confirm} onChange={e => setConfirm(e.target.value)} placeholder="Repeat password" />
          </div>
        </div>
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
  const [form, setForm] = useState({
    userId: '', email: '', phone: '', password: '', department: '', role: 'DEPARTMENTAL_STAFF'
  });
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');
  const [userIdError, setUserIdError] = useState('');

  const set = (k, v) => {
    setForm(f => ({ ...f, [k]: v }));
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
    if (!form.password?.trim()) { setErr('Password is required'); return; }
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
            <label>Password *</label>
            <input type="password" value={form.password} onChange={e => set('password', e.target.value)} placeholder="Min. 6 characters" />
          </div>
          <div className="um-field">
            <label>Department</label>
            <select value={form.department} onChange={e => set('department', e.target.value)}>
              <option value="">— Select Department —</option>
              {DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
            </select>
          </div>
          <div className="um-field">
            <label>Role *</label>
            <select value={form.role} onChange={e => set('role', e.target.value)}>
              {ROLES.map(r => <option key={r} value={r}>{ROLE_META[r]?.label || r}</option>)}
            </select>
          </div>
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

const UserManagement = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();

  const [users,       setUsers]       = useState([]);
  const [loading,     setLoading]     = useState(true);
  const [userRole,    setUserRole]    = useState(null);
  const [userEmail,   setUserEmail]   = useState('');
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

    if (role && !canAccessAdminFeatures(role)) {
      navigate('/home');
      return;
    }
    if (role) {
      loadUsers();
      if (canApproveSignups(role)) loadPendingRequests();
    }
  }, [navigate]);

  const loadUsers = async () => {
    try {
      setLoading(true);
      const data = await userManagementService.getAllUsers();
      setUsers(data);
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to load users' });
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
      role:       form.role,
    });
    setEditUser(null);
    showToast({ type: 'success', message: 'User updated successfully' });
    loadUsers();
  };

  const handleSavePassword = async (password) => {
    await userManagementService.resetPassword(resetUser.id, password, 'Reset by administrator');
    setResetUser(null);
    showToast({ type: 'success', message: `Password reset for ${resetUser.email}` });
  };

  const handleConfirmDelete = async () => {
    try {
      await userManagementService.deleteUser(deleteTarget.id);
      setDeleteTarget(null);
      showToast({ type: 'success', message: 'User deleted' });
      loadUsers();
    } catch (err) {
      setDeleteTarget(null);
      showToast({ type: 'error', message: err.message || 'Failed to delete user' });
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
    await userManagementService.createUser(form);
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

  if (!canAccessAdminFeatures(userRole)) {
    return (
      <div className="um-page">
        <div className="um-empty">
          <div className="um-empty-icon">🔒</div>
          <h2>Access Denied</h2>
          <p>Only auditors and directors can access user management.</p>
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
      {showCreateModal && (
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
              <h1 className="um-title">User Management</h1>
              <p className="um-subtitle">Manage system accounts and roles</p>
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
        <div className="um-stats">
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
        </div>

        {/* Tabs — show Pending Requests tab to all approvers */}
        {canApproveSignups(userRole) && (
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
        <div className="um-toolbar">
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
          {canDirectlyManageUsers(userRole) && (
            <button className="um-btn um-btn-primary um-btn-sm" onClick={() => setShowCreateModal(true)}>
              + Create User
            </button>
          )}
        </div>

        {/* Table / Pending */}
        {activeTab === 'pending' && canApproveSignups(userRole) ? (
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
                          : <RoleBadge role={user.role} />}
                      </td>
                      <td>{formatDate(user.createdAt)}</td>
                      <td className="um-actions">
                        {user.deleted ? (
                          <span style={{ fontSize:'0.8rem', color:'var(--text-muted, #9ca3af)', fontStyle:'italic' }}>Account deactivated</span>
                        ) : (
                          <>
                            <button className="um-btn-icon um-btn-edit" title="Edit user" onClick={() => setEditUser({ ...user })}>Edit</button>
                            <button className="um-btn-icon um-btn-key" title="Reset password" onClick={() => setResetUser(user)}>Reset</button>
                            <button className="um-btn-icon um-btn-del" title="Delete user" onClick={() => setDeleteTarget(user)}>Delete</button>
                          </>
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
