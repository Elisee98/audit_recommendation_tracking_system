import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { authService } from '../services/api';
import { getUserRole, getUserEmail, getUserDepartment } from '../utils/roleUtils';
import Navbar from './Navbar';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import './Settings.css';

const NAV_ITEMS = [
  {
    id: 'profile',
    label: 'Personal Information',
    icon: (
      <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/>
        <circle cx="12" cy="7" r="4"/>
      </svg>
    ),
  },
  {
    id: 'password',
    label: 'Change Password',
    icon: (
      <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
        <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
      </svg>
    ),
  },
  {
    id: 'security',
    label: 'Security',
    icon: (
      <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
      </svg>
    ),
  },
  {
    id: 'preferences',
    label: 'Preferences',
    icon: (
      <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="12" cy="12" r="3"/>
        <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>
      </svg>
    ),
  },
];

const Settings = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();

  const email      = getUserEmail()      || '';
  const rawRole    = getUserRole()       || '';
  const role       = rawRole.replace(/_/g, ' ');
  const department = getUserDepartment() || '—';
  const userId     = localStorage.getItem('userId') || '—';
  const avatarLetter = email ? email.charAt(0).toUpperCase() : 'U';
  const displayName  = email ? email.split('@')[0].replace(/[._]/g, ' ') : 'User';

  const [activeSection, setActiveSection] = useState('profile');
  const [pwForm, setPwForm] = useState({ newPassword: '', confirmPassword: '' });
  const [pwLoading, setPwLoading] = useState(false);
  const [theme, setTheme] = useState(
    () => document.documentElement.getAttribute('data-theme') || localStorage.getItem('theme') || 'light',
  );
  const [otpEnabled, setOtpEnabled] = useState(true);
  const [otpLoading, setOtpLoading] = useState(false);

  const refs = {
    profile:     useRef(null),
    password:    useRef(null),
    security:    useRef(null),
    preferences: useRef(null),
  };

  useEffect(() => {
    authService.getOtpPreference()
      .then(data => setOtpEnabled(data.otpEnabled))
      .catch(() => {}); // silently keep default true
  }, []);

  const scrollTo = (id) => {
    setActiveSection(id);
    refs[id]?.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  const handlePwChange = (e) => {
    setPwForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));
  };

  const PW_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

  const handlePwSubmit = async (e) => {
    e.preventDefault();
    if (!PW_PATTERN.test(pwForm.newPassword)) {
      showToast({ type: 'error', message: 'Password must be 8+ characters with an uppercase letter, a lowercase letter, and a number.' });
      return;
    }
    if (pwForm.newPassword !== pwForm.confirmPassword) {
      showToast({ type: 'error', message: 'Passwords do not match.' });
      return;
    }
    setPwLoading(true);
    try {
      await authService.resetPassword(email, pwForm.newPassword, pwForm.confirmPassword);
      showToast({ type: 'success', message: 'Password changed successfully.' });
      setPwForm({ newPassword: '', confirmPassword: '' });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to change password.' });
    } finally {
      setPwLoading(false);
    }
  };

  const applyTheme = (t) => {
    setTheme(t);
    localStorage.setItem('theme', t);
    document.documentElement.setAttribute('data-theme', t);
  };

  const handleOtpToggle = async () => {
    const next = !otpEnabled;
    setOtpLoading(true);
    try {
      await authService.setOtpPreference(next);
      setOtpEnabled(next);
      showToast({
        type: 'success',
        message: next ? 'OTP verification enabled' : 'OTP verification disabled',
        subMessage: next
          ? 'A verification code will be emailed on each login.'
          : 'You will log in with just your password.',
      });
    } catch (err) {
      showToast({ type: 'error', message: err.message || 'Failed to update setting.' });
    } finally {
      setOtpLoading(false);
    }
  };

  return (
    <Navbar activePage="settings">
      {/* ── Page header ── */}
      <header className="sett-header">
        <div className="sett-header-brand">
          <img
            src="/Logo.jpeg"
            alt="RRA logo"
            className="sett-logo"
            onClick={() => navigate('/home')}
          />
          <div>
            <h1 className="sett-header-title">Settings</h1>
            <p className="sett-header-sub">
              Rwanda Revenue Authority — Internal Audit and Integrity Department
            </p>
          </div>
        </div>
        <NotificationBell userEmail={email} />
      </header>

      <div className="sett-layout">
        {/* ── Sidebar navigation ── */}
        <aside className="sett-sidebar">
          <p className="sett-sidebar-heading">Account</p>
          <nav className="sett-nav">
            {NAV_ITEMS.map(({ id, label, icon }) => (
              <button
                key={id}
                className={`sett-nav-item${activeSection === id ? ' sett-nav-item--active' : ''}`}
                onClick={() => scrollTo(id)}
              >
                <span className="sett-nav-icon">{icon}</span>
                {label}
              </button>
            ))}
          </nav>
        </aside>

        {/* ── Main content ── */}
        <main className="sett-main">

          {/* ─ Personal Information ─ */}
          <section ref={refs.profile} id="profile" className="sett-card">
            <div className="sett-card-head">
              <h2 className="sett-card-title">Personal Information</h2>
              <p className="sett-card-sub">Your account details registered in the system</p>
            </div>
            <hr className="sett-divider" />

            {/* Avatar row */}
            <div className="sett-avatar-row">
              <div className="sett-avatar">{avatarLetter}</div>
              <div className="sett-avatar-info">
                <p className="sett-avatar-name">{displayName}</p>
                <span className="sett-role-badge">{role || 'User'}</span>
              </div>
            </div>

            {/* Info fields — read-only */}
            <div className="sett-fields-grid">
              <div className="sett-field">
                <label className="sett-label">Email address</label>
                <div className="sett-readonly">{email || '—'}</div>
              </div>
              <div className="sett-field">
                <label className="sett-label">Role</label>
                <div className="sett-readonly">{role || '—'}</div>
              </div>
              <div className="sett-field">
                <label className="sett-label">Department</label>
                <div className="sett-readonly">{department}</div>
              </div>
              <div className="sett-field">
                <label className="sett-label">User ID</label>
                <div className="sett-readonly sett-readonly--mono">{userId}</div>
              </div>
            </div>
          </section>

          {/* ─ Change Password ─ */}
          <section ref={refs.password} id="password" className="sett-card">
            <div className="sett-card-head">
              <h2 className="sett-card-title">Change Password</h2>
              <p className="sett-card-sub">8+ characters with an uppercase letter, a lowercase letter, and a number</p>
            </div>
            <hr className="sett-divider" />

            <form onSubmit={handlePwSubmit}>
              <div className="sett-fields-grid">
                <div className="sett-field">
                  <label className="sett-label" htmlFor="newPassword">New password</label>
                  <input
                    id="newPassword"
                    name="newPassword"
                    type="password"
                    value={pwForm.newPassword}
                    onChange={handlePwChange}
                    className="sett-input"
                    placeholder="Enter your new password"
                    required
                    minLength={8}
                    autoComplete="new-password"
                  />
                </div>
                <div className="sett-field">
                  <label className="sett-label" htmlFor="confirmPassword">Confirm new password</label>
                  <input
                    id="confirmPassword"
                    name="confirmPassword"
                    type="password"
                    value={pwForm.confirmPassword}
                    onChange={handlePwChange}
                    className="sett-input"
                    placeholder="Repeat your new password"
                    required
                    minLength={8}
                    autoComplete="new-password"
                  />
                </div>
              </div>
              <div className="sett-form-actions">
                <button
                  type="submit"
                  className="sett-btn-primary"
                  disabled={pwLoading}
                >
                  {pwLoading ? 'Saving…' : 'Update password'}
                </button>
              </div>
            </form>
          </section>

          {/* ─ Security ─ */}
          <section ref={refs.security} id="security" className="sett-card">
            <div className="sett-card-head">
              <h2 className="sett-card-title">Security</h2>
              <p className="sett-card-sub">Manage how you verify your identity when logging in</p>
            </div>
            <hr className="sett-divider" />

            <div className="sett-pref-row">
              <div className="sett-pref-info">
                <p className="sett-pref-label">Two-factor login (OTP)</p>
                <p className="sett-pref-desc">
                  {otpEnabled
                    ? 'A 6-digit code is emailed to you on every login.'
                    : 'Disabled — you log in with your password only.'}
                </p>
              </div>
              <button
                type="button"
                className={`sett-otp-toggle${otpEnabled ? ' sett-otp-toggle--on' : ''}`}
                onClick={handleOtpToggle}
                disabled={otpLoading}
                aria-pressed={otpEnabled}
                aria-label={otpLoading ? 'Updating…' : otpEnabled ? 'OTP on — click to disable' : 'OTP off — click to enable'}
                title={otpLoading ? 'Updating…' : otpEnabled ? 'On — click to disable' : 'Off — click to enable'}
              >
                <span className="sett-otp-knob" />
              </button>
            </div>

            {!otpEnabled && (
              <div className="sett-security-warn">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ flexShrink: 0 }}>
                  <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/>
                  <line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/>
                </svg>
                Without OTP, anyone who knows your password can access your account. Make sure your password is strong.
              </div>
            )}
          </section>

          {/* ─ Preferences ─ */}
          <section ref={refs.preferences} id="preferences" className="sett-card">
            <div className="sett-card-head">
              <h2 className="sett-card-title">Preferences</h2>
              <p className="sett-card-sub">Personalise your ARTS experience</p>
            </div>
            <hr className="sett-divider" />

            <div className="sett-pref-row">
              <div className="sett-pref-info">
                <p className="sett-pref-label">Theme</p>
                <p className="sett-pref-desc">Choose between light and dark interface</p>
              </div>
              <div className="sett-theme-toggle">
                <button
                  type="button"
                  className={`sett-theme-btn${theme === 'light' ? ' sett-theme-btn--active' : ''}`}
                  onClick={() => applyTheme('light')}
                >
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="12" cy="12" r="5"/>
                    <line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/>
                    <line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/>
                    <line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/>
                    <line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/>
                  </svg>
                  Light Mode
                </button>
                <button
                  type="button"
                  className={`sett-theme-btn${theme === 'dark' ? ' sett-theme-btn--active' : ''}`}
                  onClick={() => applyTheme('dark')}
                >
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/>
                  </svg>
                  Dark Mode
                </button>
              </div>
            </div>

            <div className="sett-pref-row">
              <div className="sett-pref-info">
                <p className="sett-pref-label">System</p>
                <p className="sett-pref-desc">Application version and environment</p>
              </div>
              <div className="sett-sys-badges">
                <span className="sett-badge">ARTS v1.0</span>
                <span className="sett-badge">Rwanda Revenue Authority</span>
              </div>
            </div>
          </section>

        </main>
      </div>

      <footer className="sett-footer">
        &copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department
      </footer>

      <Toast toasts={toasts} remove={removeToast} />
    </Navbar>
  );
};

export default Settings;
