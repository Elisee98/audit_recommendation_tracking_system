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
import { useNavigate, Link } from 'react-router-dom';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import {
  ALL_DEPARTMENTS,
  defaultRoleForDepartment,
  rolesForDepartment,
  getSubUnitsForDepartment,
} from '../utils/departments';
import {
  ShieldIcon,
  UserCheckIcon,
  ClipboardCheckIcon,
  BriefcaseIcon,
  Users2Icon,
  BuildingIcon,
  UserCogIcon,
  BadgeCheckIcon,
  AwardIcon,
  CrownIcon,
  UsersIcon,
  UserPlusIcon,
  ArrowLeftIcon,
  SearchIcon,
  RefreshIcon,
  ChevronDownIcon,
  ChevronRightIcon,
  XIcon,
  CheckIcon,
} from '../utils/icons';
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
  INTERNAL_AUDITOR:    { label: 'Internal Auditor',     color: '#1d4ed8', bg: '#dbeafe', icon: UserCheckIcon },
  QMS_AUDITOR:         { label: 'QMS Auditor',           color: '#0f766e', bg: '#ccfbf1', icon: ClipboardCheckIcon },
  DIRECTOR_IA:         { label: 'Director IA',           color: '#7c3aed', bg: '#ede9fe', icon: BriefcaseIcon },
  TEAM_LEADER_QMS:     { label: 'Team Leader QMS',       color: '#b45309', bg: '#fef3c7', icon: Users2Icon },
  DEPARTMENTAL_STAFF:  { label: 'Dept. Staff',           color: '#374151', bg: '#f3f4f6', icon: BuildingIcon },
  DIRECTOR:            { label: 'Director',              color: '#0369a1', bg: '#e0f2fe', icon: UserCogIcon },
  ASSISTANT_COMMISSIONER: { label: 'Assistant Commissioner', color: '#4338ca', bg: '#e0e7ff', icon: BadgeCheckIcon },
  COMMISSIONER:        { label: 'Commissioner',          color: '#be185d', bg: '#fce7f3', icon: AwardIcon },
  COMMISSIONER_GENERAL:{ label: 'Commissioner General',  color: '#be185d', bg: '#fce7f3', icon: CrownIcon },
  ADMIN:               { label: 'Administrator',         color: '#0a2e5c', bg: '#e0e7ff', icon: ShieldIcon },
};

// Track visual metadata for the Signup Approval Delegation panel
const TRACK_META = {
  AUDIT: {
    role: 'INTERNAL_AUDITOR',
    label: 'Internal Audit + Dept Staff',
    icon: UserCheckIcon,
    color: '#1d4ed8',
    bg: '#dbeafe',
    hint: 'Delegated auditors approve/reject signups for Internal Audit and Department Staff.',
  },
  QMS: {
    role: 'QMS_AUDITOR',
    label: 'Quality Management System',
    icon: ClipboardCheckIcon,
    color: '#0f766e',
    bg: '#ccfbf1',
    hint: 'Delegated auditors approve/reject signups for the QMS track.',
  },
};

const canCreateUsers = (role) => role === 'ADMIN';

// Stats presentation mode:
//   'grid'      — every role gets an equal compact card (all 12 visible).
//   'condensed' — featured Total Users card + cards only for roles with more
//                 than one member; the remaining roles roll into chips below.
// Flip this to compare the two options side by side.
const STATS_DISPLAY = 'grid'; // 'grid' | 'condensed'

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

// Reusable, compact KPI card (horizontal — icon accent, then number+label
// read as one unit). Linear/Notion dashboard density.
function StatCard({ count, label, icon: Icon, color, bg, featured }) {
  return (
    <div className={`um-stat-card${featured ? ' um-stat-card--featured' : ''}`}>
      <span className="um-stat-icon" style={{ background: bg, color }}>
        <Icon />
      </span>
      <span className="um-stat-text">
        <span className="um-stat-num">{count}</span>
        <span className="um-stat-lbl">{label}</span>
      </span>
    </div>
  );
}

// Avatar circle with initial derived from an email address.
function PersonAvatar({ email, color }) {
  const initial = (email || '?').trim().charAt(0).toUpperCase() || '?';
  return (
    <span className="um-avatar" style={{ background: color || '#1976d2' }}>{initial}</span>
  );
}

// Leading identity cell: colored initial avatar, bold email on top, muted
// "ID: …" beneath — folds the low-value User ID column out of its own column.
function PersonCell({ email, id, color }) {
  return (
    <div className="um-person-cell">
      <PersonAvatar email={email} color={color} />
      <span className="um-person-cell-text">
        <span className="um-person-cell-name">{email || '—'}</span>
        {id && <span className="um-person-cell-id">ID: {id}</span>}
      </span>
    </div>
  );
}

// Reusable admin table (Linear/Notion density): fixed-layout grid that fits
// the container (no horizontal scroll), sortable headers, and a footer slot
// for pagination / row counts. Column cells come from `render(row)`.
function DataTable({ columns, data, rowKey, sortField, sortDir, onSort, footer, getRowProps }) {
  return (
    <div className="um-table-wrap table-scrollbar-safe">
      <table className="um-table">
        <thead>
          <tr>
            {columns.map(col => {
              const field = col.field || col.key;
              const sortable = Boolean(col.sortable) && typeof onSort === 'function';
              return (
                <th
                  key={col.key}
                  scope="col"
                  className={['um-th', sortable ? 'um-th--sortable' : '', col.className || ''].filter(Boolean).join(' ')}
                  onClick={sortable ? () => onSort(field) : undefined}
                >
                  <span className="um-th-label">{col.label}</span>
                  {sortable && (
                    <span className={`um-sort-ind${sortField === field ? ' um-sort-ind--active' : ''}`}>
                      {sortField === field ? (sortDir === 'asc' ? '↑' : '↓') : '↕'}
                    </span>
                  )}
                </th>
              );
            })}
          </tr>
        </thead>
        <tbody>
          {data.map(row => {
            const rowProps = getRowProps ? (getRowProps(row) || {}) : {};
            return (
              <tr key={row[rowKey]} className={rowProps.className} style={rowProps.style}>
                {columns.map(col => (
                  <td key={col.key} className={`um-td${col.className ? ` ${col.className}` : ''}`}>
                    {col.render(row)}
                  </td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>
      {footer}
    </div>
  );
}

// Compact prev/next + numbered pagination control.
function TablePagination({ page, totalPages, onPageChange }) {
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
    <div className="um-pagination" role="navigation" aria-label="Pagination">
      <button type="button" className="um-pag-btn" aria-label="Previous page" disabled={page === 1}
        onClick={() => onPageChange(p => Math.max(1, p - 1))}>‹</button>
      {pages.map((p, i) =>
        p === '…'
          ? <span key={`e${i}`} className="um-pag-ellipsis">…</span>
          : <button key={p} type="button" className={`um-pag-btn${p === page ? ' um-pag-btn--active' : ''}`}
              aria-current={p === page ? 'page' : undefined} onClick={() => onPageChange(p)}>{p}</button>
      )}
      <button type="button" className="um-pag-btn" aria-label="Next page" disabled={page === totalPages}
        onClick={() => onPageChange(p => Math.min(totalPages, p + 1))}>›</button>
    </div>
  );
}

// Footer bar: "Showing 1–10 of 19 users" on the left, pagination on the right.
function TableFooter({ countStart, countEnd, countTotal, noun, page, totalPages, onPageChange }) {
  const label = totalPages <= 1
    ? `Showing all ${countTotal} ${noun}`
    : `Showing ${countStart}–${countEnd} of ${countTotal} ${noun}`;
  return (
    <div className="um-table-footer">
      <span className="um-table-footer-info">{label}</span>
      <TablePagination page={page} totalPages={totalPages} onPageChange={onPageChange} />
    </div>
  );
}

// A single person row used inside delegation track cards.
// Delegated rows show a Revoke action; eligible rows behave as clickable
// list items (settings-list pattern) that surface the Delegate-Approver modal.
function PersonRow({ email, color, delegated, maxed, onSelect, onRevoke }) {
  if (delegated) {
    return (
      <div className="um-person um-person--delegated">
        <PersonAvatar email={email} color={color} />
        <span className="um-person-email">{email}</span>
        <button className="um-delegate" onClick={onRevoke}>Revoke</button>
      </div>
    );
  }
  return (
    <button
      type="button"
      className="um-person um-person--clickable"
      disabled={maxed}
      title={maxed ? `Maximum of ${MAX_DELEGATED_APPROVERS_PER_TRACK} backup approvers reached for this track` : 'Open delegation details'}
      onClick={onSelect}
    >
      <PersonAvatar email={email} color={color} />
      <span className="um-person-email">{email}</span>
      <span className="um-person-chevron"><ChevronRightIcon /></span>
    </button>
  );
}

// Card for one signup-approval delegation track (Internal Audit or QMS).
function DelegationCard({ track, eligible, delegated, available, maxed, onSelect, onRevoke }) {
  const meta = TRACK_META[track];
  return (
    <div className="um-track-card">
      <div className="um-track-head">
        <div className="um-track-title">
          <span className="um-track-icon" style={{ background: meta.bg, color: meta.color }}>
            <meta.icon />
          </span>
          {meta.label}
        </div>
        <span className="um-track-badge">{delegated.length}/{MAX_DELEGATED_APPROVERS_PER_TRACK}</span>
      </div>

      <p className="um-track-sub">Delegated</p>
      {delegated.length === 0 ? (
        <div className="um-empty-delegates">No delegated approvers yet. {meta.hint}</div>
      ) : (
        <div className="um-people-list">
          {delegated.map(u => (
            <PersonRow
              key={u.id}
              email={u.email}
              color={meta.color}
              delegated
              onRevoke={() => onRevoke(u)}
            />
          ))}
        </div>
      )}

      {available.length > 0 && (
        <>
          <p className="um-track-sub" style={{ marginTop: '1rem' }}>Eligible auditors</p>
          <div className="um-people-list">
            {available.map(u => (
              <PersonRow
                key={u.id}
                email={u.email}
                color={meta.color}
                maxed={maxed}
                onSelect={() => onSelect(u, track)}
              />
            ))}
          </div>
        </>
      )}
    </div>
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
  const [closing, setClosing] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const handleClickOutside = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) closeMenu();
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [open]);

  const closeMenu = () => {
    if (!open) return;
    setClosing(true);
    setTimeout(() => { setClosing(false); setOpen(false); }, 130);
  };

  const run = (fn) => { setOpen(false); setClosing(false); fn(); };
  const toggle = () => (open ? closeMenu() : setOpen(true));

  return (
    <div className="um-actions" ref={menuRef}>
      {/* Single actions entry point — kebab reveals all row actions */}
      <div className="um-more">
        <button
          type="button"
          className={`um-action-btn um-more-btn${open ? ' um-more-btn--open' : ''}`}
          title="Row actions"
          aria-label="Row actions"
          aria-haspopup="menu"
          aria-expanded={open}
          onClick={toggle}
        >
          <svg viewBox="0 0 24 24" fill="currentColor">
            <circle cx="12" cy="5" r="1.5" />
            <circle cx="12" cy="12" r="1.5" />
            <circle cx="12" cy="19" r="1.5" />
          </svg>
        </button>

        {open && (
          <div className={`um-more-menu${closing ? ' um-more-menu--closing' : ''}`} role="menu">
            <button type="button" role="menuitem" className="um-more-item" onClick={() => run(onEdit)}>
              <span className="um-more-item-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" />
                </svg>
              </span>
              <span className="um-more-item-label">Edit user</span>
            </button>

            <button type="button" role="menuitem" className="um-more-item" onClick={() => run(onReset)}>
              <span className="um-more-item-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4" />
                </svg>
              </span>
              <span className="um-more-item-label">Reset password</span>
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
                <span className="um-more-item-icon">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                    {isDelegated && <polyline points="9 12 11 14 15 10" />}
                  </svg>
                </span>
                <span className="um-more-item-label">{isDelegated ? 'Revoke delegation' : 'Delegate approval'}</span>
              </button>
            )}

            <div className="um-more-divider" />

            <button type="button" role="menuitem" className="um-more-item um-more-item--danger" onClick={() => run(onDelete)}>
              <span className="um-more-item-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M3 6h18" />
                  <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
                  <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                  <line x1="10" y1="11" x2="10" y2="17" />
                  <line x1="14" y1="11" x2="14" y2="17" />
                </svg>
              </span>
              <span className="um-more-item-label">Delete user</span>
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

// Small uppercase section divider for grouped modal forms.
function FormSection({ title, icon: Icon, children }) {
  return (
    <section className="um-form-section">
      <span className="um-form-section-title">
        {Icon && <span className="um-form-section-icon"><Icon size={13} /></span>}
        {title}
      </span>
      {children}
    </section>
  );
}

// Places two fields (or field groups) side by side on wide-enough screens.
function FormRow({ children }) {
  return <div className="um-form-row">{children}</div>;
}

// Reusable labelled field with optional leading icon, error text, success
// check, and trailing elements (e.g. a select chevron). Consistent label →
// control → helper vertical rhythm across every field.
function FormField({
  label,
  required,
  icon: Icon,
  error,
  valid,
  status,
  hint,
  children,
}) {
  return (
    <div className={`um-field${error ? ' um-field--error' : ''}${valid ? ' um-field--valid' : ''}`}>
      <label>
        {label}
        {required && <span className="um-required-ast">*</span>}
      </label>
      <div className="um-control">
        {Icon && <span className="um-control-icon"><Icon size={15} /></span>}
        {children}
        {status === 'checking' && <span className="um-control-spin" aria-hidden="true" />}
        {valid && status !== 'checking' && <span className="um-control-check" aria-hidden="true"><CheckIcon size={14} /></span>}
        {error && status !== 'checking' && <span className="um-control-err" aria-hidden="true">!</span>}
      </div>
      {error
        ? <span className="um-field-hint um-field-hint--error">{error}</span>
        : hint && <span className="um-field-hint">{hint}</span>}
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
  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});
  const [userIdState, setUserIdState] = useState('idle'); // idle | checking | available | taken
  const [succeeded, setSucceeded] = useState(false);
  const checkTimer = useRef(null);

  const availableRoles = rolesForDepartment(form.department);
  const subUnits = getSubUnitsForDepartment(form.department);

  // Field validity (used for the subtle success checkmark + inline errors)
  const validEmail = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test((form.email || '').trim());
  const validPhone = (form.phone || '').trim().length >= 6;
  const validUserId = form.userId && USER_ID_PATTERN.test(form.userId);
  const passwordFilled = Boolean(form.password);
  const passwordValid = passwordFilled && PW_PATTERN.test(form.password);
  const confirmMatches = passwordFilled && confirmPassword === form.password;

  // Password strength (0-4) for the meter — shown only while typing
  const strength = (() => {
    const pw = form.password || '';
    if (!pw) return 0;
    let s = 0;
    if (pw.length >= 8) s++;
    if (pw.length >= 12) s++;
    if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) s++;
    if (/\d/.test(pw) && /[^A-Za-z0-9]/.test(pw)) s++;
    return s;
  })();
  const strengthLevel = strength <= 1 ? 'weak' : strength === 2 ? 'medium' : 'strong';
  const strengthLabel = strength === 0 ? '' : strength <= 1 ? 'Weak' : strength === 2 ? 'Medium' : 'Strong';

  // Live User ID availability check (debounced) against existing users.
  useEffect(() => {
    const uid = (form.userId || '').trim();
    if (checkTimer.current) clearTimeout(checkTimer.current);
    if (!uid || !USER_ID_PATTERN.test(uid)) { setUserIdState('idle'); return undefined; }
    setUserIdState('checking');
    checkTimer.current = setTimeout(async () => {
      try {
        const existing = await userManagementService.getAllUsers();
        const taken = (existing || []).some(u => (u.userId || '').toLowerCase() === uid.toLowerCase());
        setUserIdState(taken ? 'taken' : 'available');
      } catch {
        setUserIdState('idle');
      }
    }, 450);
    return () => { if (checkTimer.current) clearTimeout(checkTimer.current); };
  }, [form.userId]);

  useEffect(() => () => { if (checkTimer.current) clearTimeout(checkTimer.current); }, []);

  const set = (k, v) => {
    setForm(f => k === 'department'
      ? { ...f, department: v, subUnit: '', role: defaultRoleForDepartment(v) }
      : { ...f, [k]: v });
  };
  const onBlur = (k) => setTouched(t => ({ ...t, [k]: true }));

  const fieldError = (key) => {
    if (!touched[key] && !errors[key]) return undefined;
    return errors[key];
  };

  const validate = (markAll = false) => {
    const next = {};
    if (markAll) setTouched({ userId: 1, email: 1, phone: 1 });
    if (!form.userId?.trim()) next.userId = 'User ID is required';
    else if (!USER_ID_PATTERN.test(form.userId)) next.userId = 'User ID can only contain letters, digits, underscores (_), and hyphens (-)';
    else if (userIdState === 'taken') next.userId = 'This User ID is already taken';
    if (!form.email?.trim()) next.email = 'Email is required';
    else if (!validEmail) next.email = 'Enter a valid email address';
    if (!form.phone?.trim()) next.phone = 'Phone is required';
    else if (!validPhone) next.phone = 'Enter a valid phone number';
    if (form.department && form.password) {
      if (!passwordValid) next.password = 'Password must be 8+ characters with an uppercase letter, a lowercase letter, and a number';
      else if (!confirmMatches) next.confirmPassword = 'Passwords do not match';
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSave = async () => {
    if (!validate(true)) return;
    setSaving(true); setErr('');
    try {
      await onSave(form);
      setSucceeded(true);
    } catch (e) {
      setErr(e.message || 'Failed to create user');
      setSaving(false);
    }
  };

  // Auto-close after success confirmation (~1.5s)
  useEffect(() => {
    if (!succeeded) return undefined;
    const t = setTimeout(onCancel, 1500);
    return () => clearTimeout(t);
  }, [succeeded, onCancel]);

  if (succeeded) {
    return (
      <div className="um-overlay">
        <div className="um-modal um-modal-sm um-success-modal">
          <div className="um-success-check" aria-hidden="true"><CheckIcon size={28} /></div>
          <h3>User created successfully</h3>
          <p>“{form.email || form.userId}” can now sign in. Closing…</p>
        </div>
      </div>
    );
  }

  return (
    <div className="um-overlay">
      <div className="um-modal um-modal--form">
        <div className="um-modal-header">
          <div className="um-modal-title">
            <span className="um-modal-title-icon"><UserPlusIcon size={16} /></span>
            <div>
              <h3>Create New User</h3>
              <p className="um-modal-title-sub">Add a new account and assign their department and role.</p>
            </div>
          </div>
          <button className="um-close" onClick={onCancel} disabled={saving} aria-label="Close"><XIcon size={16} /></button>
        </div>
        {err && <div className="um-alert um-alert-error">{err}</div>}
        <div className="um-modal-body um-form um-scroll-fade">
          <FormSection title="Account Details" icon={UsersIcon}>
            <FormField
              label="User ID"
              required
              error={fieldError('userId')}
              valid={!!validUserId && !errors.userId && userIdState === 'available'}
              status={userIdState === 'checking' ? 'checking' : (userIdState === 'taken' ? 'error' : null)}
              hint={!form.userId
                ? 'Letters, digits, _ or - only'
                : userIdState === 'checking'
                  ? 'Checking availability…'
                  : userIdState === 'available'
                    ? '✓ Available'
                    : userIdState === 'taken'
                      ? 'This User ID is unavailable'
                      : undefined}
            >
              <input
                value={form.userId}
                onChange={e => set('userId', e.target.value)}
                onBlur={() => onBlur('userId')}
                placeholder="e.g. jspear"
                autoComplete="off"
                spellCheck={false}
              />
            </FormField>

            <FormRow>
              <FormField
                label="Email"
                required
                error={fieldError('email')}
                valid={validEmail && !errors.email}
              >
                <input
                  type="email"
                  value={form.email}
                  onChange={e => set('email', e.target.value)}
                  onBlur={() => onBlur('email')}
                  placeholder="name@domain.com"
                />
              </FormField>
              <FormField
                label="Phone"
                required
                error={fieldError('phone')}
                valid={validPhone && !errors.phone}
                hint={!form.phone && 'e.g. 0783000000'}
              >
                <input
                  value={form.phone}
                  onChange={e => set('phone', e.target.value)}
                  onBlur={() => onBlur('phone')}
                  placeholder="01X XXX XXXX"
                />
              </FormField>
            </FormRow>
          </FormSection>

          <FormSection title="Security" icon={ShieldIcon}>
            <FormRow>
              <FormField
                label="Password"
                error={fieldError('password')}
                valid={!!(passwordValid && confirmMatches)}
                hint="Optional — leave blank to email a temporary password."
              >
                <input
                  type="password"
                  value={form.password}
                  onChange={e => set('password', e.target.value)}
                  placeholder="Set an initial password"
                  autoComplete="new-password"
                />
              </FormField>
              <FormField
                label="Confirm Password"
                error={fieldError('confirmPassword')}
                valid={!!confirmMatches}
                hint={passwordFilled && !confirmMatches ? undefined : 'Re-enter the password'}
              >
                <input
                  type="password"
                  value={confirmPassword}
                  onChange={e => setConfirmPassword(e.target.value)}
                  placeholder="Confirm password"
                  autoComplete="new-password"
                  disabled={!passwordFilled}
                />
              </FormField>
            </FormRow>
            {passwordFilled && (
              <div className="um-strength">
                <div className="um-strength-bars" aria-hidden="true">
                  {[1, 2, 3].map(i => (
                    <span key={i} className={`um-strength-bar um-strength-bar--${i <= strength ? strengthLevel : 'empty'}`} />
                  ))}
                </div>
                <span className={`um-strength-label um-strength-label--${strengthLevel}`}>{strengthLabel}</span>
              </div>
            )}
            <p className="um-field-hint">
              Leave the password blank and a temporary password will be generated and emailed instead.
              Otherwise use 8+ characters with an uppercase letter, a lowercase letter, and a number.
            </p>
          </FormSection>

          <FormSection title="Assignment" icon={BriefcaseIcon}>
            <FormRow>
              <div className="um-field">
                <label>Department <span className="um-required-ast">*</span></label>
                <div className="um-control um-select">
                  <select value={form.department} onChange={e => set('department', e.target.value)}>
                    <option value="">Select a department…</option>
                    {ALL_DEPARTMENTS.map(d => <option key={d} value={d}>{d}</option>)}
                  </select>
                  <span className="um-select-chev"><ChevronDownIcon size={15} /></span>
                </div>
                {!form.department && <span className="um-field-hint">Which department will this user belong to?</span>}
              </div>

              <div className="um-field">
                <label>Role <span className="um-required-ast">*</span></label>
                <div className="um-control um-select">
                  <select
                    value={form.role}
                    onChange={e => set('role', e.target.value)}
                    disabled={!form.department}
                  >
                    {!form.department && <option value="">Select a department first…</option>}
                    {form.department && availableRoles.length !== 1 && <option value="">Select a role…</option>}
                    {availableRoles.map(r => <option key={r} value={r}>{ROLE_META[r]?.label || r}</option>)}
                  </select>
                  <span className="um-select-chev"><ChevronDownIcon size={15} /></span>
                </div>
                {!form.role && form.department && <span className="um-field-hint">Choose a role within {form.department}</span>}
              </div>
            </FormRow>

            {form.department && subUnits.length > 0 && (
              <div className="um-field">
                <label>Sub-Unit</label>
                <div className="um-control um-select">
                  <select value={form.subUnit} onChange={e => set('subUnit', e.target.value)}>
                    <option value="">Select a sub-unit…</option>
                    {subUnits.map(s => <option key={s} value={s}>{s}</option>)}
                  </select>
                  <span className="um-select-chev"><ChevronDownIcon size={15} /></span>
                </div>
              </div>
            )}
          </FormSection>
        </div>
        <div className="um-modal-footer um-form-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel} disabled={saving}>Cancel</button>
          <button className="um-btn um-btn-primary" onClick={handleSave} disabled={saving || userIdState === 'checking'}>
            <UserPlusIcon size={15} />
            {saving ? 'Creating…' : 'Create User'}
          </button>
        </div>
      </div>
    </div>
  );
}

function SignupApproversPanel({ users, onSelect, onRevoke }) {
  const tracks = ['AUDIT', 'QMS'];
  return (
    <div className="um-delegation-grid">
      {tracks.map(t => {
        const meta = TRACK_META[t];
        const eligible = users.filter(u => u.role === meta.role && !u.deleted);
        const delegated = eligible.filter(u => u.signupApprovalDelegated === true);
        const available = eligible.filter(u => u.signupApprovalDelegated !== true);
        const maxed = delegated.length >= MAX_DELEGATED_APPROVERS_PER_TRACK;
        return (
          <DelegationCard
            key={t}
            track={t}
            eligible={eligible}
            delegated={delegated}
            available={available}
            maxed={maxed}
            onSelect={onSelect}
            onRevoke={onRevoke}
          />
        );
      })}
    </div>
  );
}

// Centered dialog shown when the admin clicks an eligible auditor row.
// Confirms who/track/what-delegation-grants and lets them Confirm or Cancel.
function DelegateApproverModal({ user, trackKey, onConfirm, onCancel }) {
  const meta = TRACK_META[trackKey] || TRACK_META.AUDIT;
  return (
    <div className="um-overlay" onClick={onCancel}>
      <div
        className="um-modal um-modal-sm"
        onClick={e => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-labelledby="um-delegate-title"
      >
        <div className="um-modal-header">
          <h3 id="um-delegate-title">Delegate Approver</h3>
          <button className="um-close" onClick={onCancel} aria-label="Close">✕</button>
        </div>
        <div className="um-delegate-modal-body">
          <div className="um-delegate-subject">
            <PersonAvatar email={user?.email} color={meta.color} />
            <div style={{ minWidth: 0 }}>
              <div className="um-delegate-subject-name">{user?.email}</div>
              <div className="um-delegate-subject-sub">{ROLE_META[meta.role]?.label || meta.role}</div>
            </div>
          </div>

          <div className="um-delegate-track">
            <span className="um-delegate-track-icon" style={{ background: meta.bg, color: meta.color }}>
              <meta.icon />
            </span>
            <span>{meta.label}</span>
          </div>

          <p className="um-delegate-note">
            Delegating grants <strong>{user?.email}</strong> backup approval rights to
            approve or reject new signup requests for the <strong>{meta.label}</strong>{' '}
            track on behalf of the administrator. {meta.hint} Delegated auditors retain
            these rights until revoked.
          </p>
        </div>
        <div className="um-modal-footer">
          <button className="um-btn um-btn-ghost" onClick={onCancel}>Cancel</button>
          <button className="um-btn um-btn-primary" onClick={() => onConfirm(user)}>
            Confirm Delegation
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
  const [isDelegatedApprover, setIsDelegatedApprover] = useState(
    () => localStorage.getItem('signupApprovalDelegated') === 'true'
  );
  const [search,      setSearch]      = useState('');
  const [roleFilter,  setRoleFilter]  = useState('');

  const [editUser,    setEditUser]    = useState(null);
  const [resetUser,   setResetUser]   = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [delegationTarget, setDelegationTarget] = useState(null); // { user, trackKey }
  const [delegationOpen, setDelegationOpen] = useState(false);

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
  const [uSortDir,    setUSortDir]    = useState('desc');

const handleUSort = (field) => {
    setUSortDir(d => uSortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'asc');
    setUSortField(field);
    setUsersPage(1);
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

  // Close the delegation drawer on Escape.
  useEffect(() => {
    if (!delegationOpen) return undefined;
    const handleKey = (event) => {
      if (event.key === 'Escape') setDelegationOpen(false);
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [delegationOpen]);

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

  const handleConfirmDelegation = async (user) => {
    setDelegationTarget(null);
    await handleAssignDelegation(user);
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

  // Active delegations across both tracks (for the trigger badge).
  const totalDelegated = users.filter(u => u.signupApprovalDelegated === true).length;

  // Condensed stats: roles with real membership get cards, low-volume roles
  // (≤1) collapse into chips below the grid.
  const prominentRoles = ROLES.filter(r => roleCounts[r] > 1);
  const otherRoles = ROLES.filter(r => roleCounts[r] <= 1);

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

  // Column configs for the two tables. `sortable` surfaces the header sort
  // affordance; `render` produces the cell content. DataTable keeps them in
  // a fixed layout so everything fits with no horizontal scroll.
  const pendingColumns = [
    { key: 'person', label: 'User', className: 'um-col-person', render: r => <PersonCell email={r.email} id={r.userId} color="#2563eb" /> },
    { key: 'phone', label: 'Phone', className: 'um-col-phone', render: r => <>{(r.phone || '—')}</> },
    { key: 'phone-placeholder', label: ' ', className: 'um-col-filler', render: () => null },
    { key: 'dept', label: 'Department', className: 'um-col-dept', render: r => <span className="um-trunc" title={r.department}>{r.department || '—'}</span> },
    { key: 'role', label: 'Requested Role', className: 'um-col-role', render: r => <RoleBadge role={r.requestedRole} /> },
    { key: 'date', label: 'Submitted', className: 'um-col-date', render: r => <>{formatDate(r.createdAt)}</> },
    { key: 'actions', label: 'Actions', className: 'um-col-actions', render: r => (
        <div className="um-actions">
          <button className="um-btn-icon um-btn-approve" onClick={() => handleApprove(r.id)}>✓ Approve</button>
          <button className="um-btn-icon um-btn-del" onClick={() => { setRejectTarget(r); setRejectReason(''); }}>✕ Reject</button>
        </div>
      ) },
  ];

  const renderUserActions = (user) => {
    if (user.deleted) {
      return (
        <div className="um-actions">
          <span className="um-row-note">Deactivated</span>
          {userRole === 'ADMIN' || user.role !== 'ADMIN' ? (
            <button className="um-btn-icon um-btn-edit" title="Re-enable user" onClick={() => handleReenable(user)}>Re-enable</button>
          ) : null}
        </div>
      );
    }
    if (user.role === 'ADMIN' && userRole !== 'ADMIN') {
      return <span className="um-row-note">Protected</span>;
    }
    return (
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
    );
  };

  const userColumns = [
    { key: 'person', label: 'User', className: 'um-col-person', sortable: true, render: u => (
        <PersonCell email={u.email} id={u.userId} color={(ROLE_META[u.role] || {}).color || '#2563eb'} />
      ) },
    { key: 'phone', label: 'Phone', className: 'um-col-phone', render: u => <>{u.phone || '—'}</> },
    { key: 'filler', label: ' ', className: 'um-col-filler', render: () => null },
    { key: 'dept', label: 'Department', className: 'um-col-dept', sortable: true, render: u => <span className="um-trunc" title={u.department}>{u.department || '—'}</span> },
    { key: 'role', label: 'Role', className: 'um-col-role', sortable: true, render: u => <span className="um-badge-row">
        {u.deleted
          ? <span className="um-status-badge um-status--deleted">Deleted</span>
          : <><RoleBadge role={u.role} />
              {u.signupApprovalDelegated === true && (
                <span className="um-status-badge um-status--delegated" title="ADMIN-delegated backup signup approver">Delegated</span>
              )}</>}
      </span> },
    { key: 'date', label: 'Joined', className: 'um-col-date', sortable: true, render: u => <>{formatDate(u.createdAt)}</> },
    { key: 'actions', label: 'Actions', className: 'um-col-actions', render: renderUserActions },
  ];

  // Footer row-count ranges.
  const usersFooter = (
    <TableFooter
      countStart={(usersPage - 1) * UM_PAGE_SIZE + 1}
      countEnd={Math.min(usersPage * UM_PAGE_SIZE, sortedFiltered.length)}
      countTotal={sortedFiltered.length}
      noun={sortedFiltered.length === 1 ? 'user' : 'users'}
      page={usersPage}
      totalPages={uTotalPages}
      onPageChange={setUsersPage}
    />
  );
  const pendingFooter = (
    <TableFooter
      countStart={(pendingPage - 1) * UM_PAGE_SIZE + 1}
      countEnd={Math.min(pendingPage * UM_PAGE_SIZE, pendingRequests.length)}
      countTotal={pendingRequests.length}
      noun={pendingRequests.length === 1 ? 'request' : 'requests'}
      page={pendingPage}
      totalPages={pTotalPages}
      onPageChange={setPendingPage}
    />
  );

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
              <div className="um-breadcrumb">
                <Link to="/home">Home</Link>
                <span>›</span>
                <span>Administration</span>
              </div>
              <h1 className="um-title">{canManageExistingUsers(userRole) ? 'User Management' : 'Signup Requests'}</h1>
              <p className="um-subtitle">
                {canManageExistingUsers(userRole) ? 'Manage system accounts and roles' : 'Review signup requests assigned to your audit track'}
              </p>
            </div>
          </div>
          <div className="um-header-right">
            <NotificationBell userEmail={userEmail} />
            <button className="um-back-btn" onClick={() => navigate('/home')}>
              <ArrowLeftIcon />
              <span>Back</span>
            </button>
          </div>
        </div>
      </header>

      <main className="um-main">
        {/* Stats grid — featured Total Users + role counts */}
        {canManageExistingUsers(userRole) && (
          <section aria-label="User statistics">
            <p className="um-section-title">Overview</p>

            {STATS_DISPLAY === 'grid' ? (
              /* Full grid — every role gets an equal compact card */
              <div className="um-stats">
                <StatCard
                  count={users.length}
                  label="Total Users"
                  icon={UsersIcon}
                  color="#1565c0"
                  bg="#eff6fe"
                  featured
                />
                {ROLES.map(r => (
                  <StatCard
                    key={r}
                    count={roleCounts[r]}
                    label={ROLE_META[r].label}
                    icon={ROLE_META[r].icon}
                    color={ROLE_META[r].color}
                    bg={ROLE_META[r].bg}
                  />
                ))}
              </div>
            ) : (
              /* Condensed — substantive roles as cards, the rest as chips */
              <>
                <div className="um-stats">
                  <StatCard
                    count={users.length}
                    label="Total Users"
                    icon={UsersIcon}
                    color="#1565c0"
                    bg="#eff6fe"
                    featured
                  />
                  {prominentRoles.map(r => (
                    <StatCard
                      key={r}
                      count={roleCounts[r]}
                      label={ROLE_META[r].label}
                      icon={ROLE_META[r].icon}
                      color={ROLE_META[r].color}
                      bg={ROLE_META[r].bg}
                    />
                  ))}
                </div>
                {otherRoles.length > 0 && (
                  <div className="um-other-roles">
                    <p className="um-section-title">Other roles</p>
                    <div className="um-roles-condensed">
                      {otherRoles.map(r => (
                        <span key={r} className="um-role-chip">
                          <span className="um-role-chip-dot" style={{ background: ROLE_META[r].color }} />
                          {ROLE_META[r].label}
                          <span className="um-role-chip-count">{roleCounts[r]}</span>
                        </span>
                      ))}
                    </div>
                  </div>
                )}
              </>
            )}
          </section>
        )}

        {/* Signup Approval Delegation — ADMIN only, on-demand drawer */}
        {userRole && canManageSignupApprovalDelegation(userRole) && (
          <>
            <button
              type="button"
              className="um-delegation-trigger"
              onClick={() => setDelegationOpen(true)}
              aria-haspopup="dialog"
              aria-expanded={delegationOpen}
            >
              <span className="um-delegation-trigger-icon">
                <ShieldIcon />
              </span>
              <span className="um-delegation-trigger-text">
                <span className="um-delegation-trigger-title">Manage Signup Approval Delegation</span>
                <span className="um-delegation-trigger-desc">
                  Grant auditors backup approval rights for the Internal Audit and QMS tracks
                </span>
              </span>
              {totalDelegated > 0 && (
                <span className="um-delegation-trigger-badge" title={`${totalDelegated} delegated approver(s) active`}>
                  {totalDelegated} delegated
                </span>
              )}
              <span className="um-delegation-trigger-chevron"><ChevronRightIcon /></span>
            </button>

            {/* Delegate Approver confirm dialog — renders above the drawer */}
            {delegationTarget && (
              <DelegateApproverModal
                user={delegationTarget.user}
                trackKey={delegationTarget.trackKey}
                onConfirm={handleConfirmDelegation}
                onCancel={() => setDelegationTarget(null)}
              />
            )}

            {/* Delegation slide-over drawer */}
            {delegationOpen && (
              <div className="um-drawer" onClick={() => setDelegationOpen(false)}>
                <div className="um-drawer-panel" onClick={e => e.stopPropagation()}>
                  <div className="um-drawer-head">
                    <div>
                      <h3 className="um-drawer-title">Signup Approval Delegation</h3>
                      <p className="um-drawer-sub">
                        Grant an auditor backup approval rights. Internal Audit delegates also
                        handle Department Staff signups; QMS delegates handle QMS signups.
                        Admin can't approve directly.
                      </p>
                    </div>
                    <button
                      type="button"
                      className="um-drawer-close"
                      onClick={() => setDelegationOpen(false)}
                      aria-label="Close delegation panel"
                    >
                      ×
                    </button>
                  </div>
                  <div className="um-drawer-body">
                    <SignupApproversPanel
                      users={users}
                      onSelect={(user, trackKey) => setDelegationTarget({ user, trackKey })}
                      onRevoke={handleRemoveDelegation}
                    />
                  </div>
                </div>
              </div>
            )}
          </>
        )}

        {/* Tabs — show Pending Requests tab to all approvers */}
        {canManageExistingUsers(userRole) && canApproveSignups(userRole, isDelegatedApprover) && (
          <div className="um-tabs">
            <button
              className={`um-tab ${activeTab === 'users' ? 'um-tab--active' : ''}`}
              onClick={() => setActiveTab('users')}
            >
              All Users
            </button>
            <button
              className={`um-tab ${activeTab === 'pending' ? 'um-tab--active' : ''}`}
              onClick={() => { setActiveTab('pending'); loadPendingRequests(); }}
            >
              Pending Requests
              {pendingRequests.length > 0 && (
                <span className="um-tab-badge">{pendingRequests.length}</span>
              )}
            </button>
          </div>
        )}

        {/* Toolbar */}
        {canManageExistingUsers(userRole) && activeTab === 'users' && <div className="um-toolbar">
          <div className="um-search-wrap">
            <span className="um-search-icon"><SearchIcon /></span>
            <input
              className="um-search"
              placeholder="Search by name, email, or department…"
              value={search}
              onChange={e => setSearch(e.target.value)}
            />
            {search && (
              <button className="um-clear" onClick={() => setSearch('')} aria-label="Clear search">
                <XIcon />
              </button>
            )}
          </div>
          <div className="um-select">
            <select className="um-role-filter" value={roleFilter} onChange={e => setRoleFilter(e.target.value)}>
              <option value="">All Roles</option>
              {ROLES.map(r => <option key={r} value={r}>{ROLE_META[r].label}</option>)}
            </select>
            <span className="um-select-chevron"><ChevronDownIcon /></span>
          </div>
          <button className="um-btn um-btn-ghost" onClick={loadUsers}>
            <RefreshIcon />
            Refresh
          </button>
          {canCreateUsers(userRole) && (
            <button className="um-btn um-btn-primary" onClick={() => setShowCreateModal(true)}>
              <UserPlusIcon />
              Create User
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
              <DataTable
                columns={pendingColumns}
                data={pagedPending}
                rowKey="id"
                footer={pendingFooter}
              />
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
            <DataTable
              columns={userColumns}
              data={pagedUsers}
              rowKey="id"
              sortField={uSortField}
              sortDir={uSortDir}
              onSort={handleUSort}
              footer={usersFooter}
              getRowProps={u => ({ style: u.deleted ? { opacity: 0.55 } : undefined })}
            />
          )
        )}
      </main>
    </div>
    </Navbar>
  );
};

export default UserManagement;
