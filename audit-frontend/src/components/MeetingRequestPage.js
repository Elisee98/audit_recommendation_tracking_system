import React, { useState, useEffect, useCallback } from 'react';
import { meetingRequestService, userManagementService } from '../services/api';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import NotificationBell from './NotificationBell';
import { getUserEmail, getUserRole, canRequestMeetings } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import './MeetingRequestPage.css';

const STATUS_LABELS = {
  PENDING:     { label: 'Pending',     color: '#92400e', bg: '#fef3c7', border: '#fde68a' },
  ACCEPTED:    { label: 'Accepted',    color: '#166534', bg: '#dcfce7', border: '#bbf7d0' },
  REJECTED:    { label: 'Rejected',    color: '#991b1b', bg: '#fee2e2', border: '#fecaca' },
  RESCHEDULED: { label: 'Rescheduled', color: '#5b21b6', bg: '#ede9fe', border: '#ddd6fe' },
  COMPLETED:   { label: 'Completed',   color: '#0c4a6e', bg: '#e0f2fe', border: '#bae6fd' },
  CANCELLED:   { label: 'Cancelled',   color: '#334155', bg: '#f1f5f9', border: '#e2e8f0' },
};

const MeetingRequestPage = () => {
  const navigate = useNavigate();
  const userEmail = getUserEmail();
  const userRole  = getUserRole();

  const [users,        setUsers]        = useState([]);
  const [sentMeetings, setSentMeetings] = useState([]);
  const [loadingUsers, setLoadingUsers] = useState(false);
  const [loadingSent,  setLoadingSent]  = useState(false);

  const [selectedEmails,   setSelectedEmails]   = useState([]);
  const [subject,          setSubject]           = useState('');
  const [description,      setDescription]       = useState('');
  const [meetingType,      setMeetingType]       = useState('PHYSICAL');
  const [proposedDateTime, setProposedDateTime]  = useState('');
  const [submitting,       setSubmitting]        = useState(false);

  const [recipientTab, setRecipientTab] = useState('users');
  const [customEmail,  setCustomEmail]  = useState('');
  const [deptFilter,   setDeptFilter]   = useState('');
  const [userSearch,   setUserSearch]   = useState('');

  const { toasts, showToast, removeToast } = useToast();

  useEffect(() => {
    if (!userRole || !canRequestMeetings(userRole)) { navigate('/home'); return; }
    loadUsers();
    loadSentMeetings();
  }, [userRole, navigate]);

  const loadUsers = async () => {
    try {
      setLoadingUsers(true);
      const data = await userManagementService.getAllUsers();
      setUsers(Array.isArray(data) ? data : (data.users || data.content || []));
    } catch { /* silently ignore */ } finally { setLoadingUsers(false); }
  };

  const loadSentMeetings = useCallback(async () => {
    if (!userEmail) return;
    try {
      setLoadingSent(true);
      const data = await meetingRequestService.getMeetingRequestsByRequester(userEmail);
      setSentMeetings(Array.isArray(data) ? data : []);
    } catch { setSentMeetings([]); } finally { setLoadingSent(false); }
  }, [userEmail]);

  const departments = [...new Set(users.map(u => u.department).filter(Boolean))].sort();

  const filteredUsers = users.filter(u => {
    if (deptFilter && u.department !== deptFilter) return false;
    if (userSearch) {
      const q = userSearch.toLowerCase();
      const name = `${u.firstName || ''} ${u.lastName || ''} ${u.email || ''}`.toLowerCase();
      if (!name.includes(q)) return false;
    }
    return true;
  });

  const toggleEmail = email => setSelectedEmails(prev =>
    prev.includes(email) ? prev.filter(e => e !== email) : [...prev, email]
  );

  const addCustomRecipient = () => {
    const email = customEmail.trim();
    if (!email || !email.includes('@')) {
      showToast({ type: 'warning', message: 'Enter a valid email address' });
      return;
    }
    if (!selectedEmails.includes(email)) setSelectedEmails(prev => [...prev, email]);
    setCustomEmail('');
  };

  const removeRecipient = email => setSelectedEmails(prev => prev.filter(e => e !== email));

  const getUserDisplayName = email => {
    const u = users.find(x => x.email === email);
    if (!u) return email;
    const name = `${u.firstName || ''} ${u.lastName || ''}`.trim();
    return name || email;
  };

  const handleSubmit = async e => {
    e.preventDefault();
    if (selectedEmails.length === 0) { showToast({ type: 'warning', message: 'Select at least one recipient' }); return; }
    if (!subject.trim())             { showToast({ type: 'warning', message: 'Subject is required' }); return; }
    if (!proposedDateTime)           { showToast({ type: 'warning', message: 'Proposed date and time is required' }); return; }

    setSubmitting(true);
    let ok = 0; const errs = [];

    for (const email of selectedEmails) {
      try {
        await meetingRequestService.createMeetingRequest({
          recipientEmail: email,
          recipientName: getUserDisplayName(email),
          meetingSubject: subject.trim(),
          meetingDescription: description.trim(),
          meetingType,
          proposedDateTime: new Date(proposedDateTime).toISOString().slice(0, 19),
        });
        ok++;
      } catch (err) { errs.push(`${email}: ${err.message}`); }
    }

    setSubmitting(false);

    if (ok > 0) {
      showToast({
        type: 'success',
        message: `Meeting request sent to ${ok} recipient${ok > 1 ? 's' : ''}`,
        subMessage: 'They will be notified by email.',
      });
      setSubject(''); setDescription(''); setProposedDateTime('');
      setSelectedEmails([]); setMeetingType('PHYSICAL');
      await loadSentMeetings();
    }
    if (errs.length > 0) showToast({ type: 'error', message: `${errs.length} request(s) failed`, subMessage: errs[0] });
  };

  const minDateTime = new Date();
  minDateTime.setMinutes(minDateTime.getMinutes() + 30);
  const minStr = minDateTime.toISOString().slice(0, 16);

  const typeLabel = t => t === 'PHYSICAL' ? 'In-Person' : 'Virtual';

  return (
    <Navbar activePage="meeting-requests">
      <div className="mrp-page">
        <Toast toasts={toasts} remove={removeToast} />

        {/* ── Page header ── */}
        <header className="mrp-header">
          <div className="mrp-header-inner">
            <img
              src="/Logo.jpeg"
              alt="RRA Logo"
              className="mrp-logo"
              onClick={() => navigate('/home')}
            />
            <div>
              <h1 className="mrp-header-title">Meeting Requests</h1>
              <p className="mrp-header-sub">Rwanda Revenue Authority — Schedule meetings with departments</p>
            </div>
            <div className="mrp-header-right">
              <NotificationBell userEmail={userEmail} />
              <button className="mrp-btn-home" onClick={() => navigate('/home')}>Home</button>
            </div>
          </div>
        </header>

        <div className="mrp-body">
          {/* ── Left: Form ── */}
          <form className="mrp-form-col" onSubmit={handleSubmit}>

            {/* Recipients card */}
            <div className="mrp-card">
              <div className="mrp-card-head">
                <span className="mrp-card-icon">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
                    <circle cx="9" cy="7" r="4"/>
                    <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
                    <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
                  </svg>
                </span>
                <h2 className="mrp-card-title">Recipients</h2>
                {selectedEmails.length > 0 && (
                  <span className="mrp-count-badge">{selectedEmails.length} selected</span>
                )}
              </div>

              <div className="mrp-tabs">
                <button type="button" className={`mrp-tab${recipientTab === 'users' ? ' mrp-tab--active' : ''}`} onClick={() => setRecipientTab('users')}>
                  User List
                </button>
                <button type="button" className={`mrp-tab${recipientTab === 'custom' ? ' mrp-tab--active' : ''}`} onClick={() => setRecipientTab('custom')}>
                  Add by Email
                </button>
              </div>

              {recipientTab === 'users' && (
                <>
                  <div className="mrp-filter-row">
                    <select className="mrp-select" value={deptFilter} onChange={e => setDeptFilter(e.target.value)}>
                      <option value="">All departments</option>
                      {departments.map(d => <option key={d} value={d}>{d}</option>)}
                    </select>
                    <input
                      type="text"
                      className="mrp-input"
                      placeholder="Search by name or email…"
                      value={userSearch}
                      onChange={e => setUserSearch(e.target.value)}
                    />
                  </div>
                  <div className="mrp-user-list">
                    {loadingUsers ? (
                      <div className="mrp-list-msg">Loading users…</div>
                    ) : filteredUsers.length === 0 ? (
                      <div className="mrp-list-msg">No users match the filter.</div>
                    ) : filteredUsers.map(u => (
                      <label key={u.email} className={`mrp-user-row${selectedEmails.includes(u.email) ? ' mrp-user-row--on' : ''}`}>
                        <input
                          type="checkbox"
                          className="mrp-checkbox"
                          checked={selectedEmails.includes(u.email)}
                          onChange={() => toggleEmail(u.email)}
                        />
                        <div className="mrp-user-info">
                          <span className="mrp-user-name">
                            {`${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email}
                          </span>
                          <span className="mrp-user-email">{u.email}</span>
                        </div>
                        {u.department && <span className="mrp-dept-chip">{u.department}</span>}
                      </label>
                    ))}
                  </div>
                </>
              )}

              {recipientTab === 'custom' && (
                <div className="mrp-custom-row">
                  <input
                    type="email"
                    className="mrp-input"
                    placeholder="recipient@example.com"
                    value={customEmail}
                    onChange={e => setCustomEmail(e.target.value)}
                    onKeyDown={e => e.key === 'Enter' && (e.preventDefault(), addCustomRecipient())}
                  />
                  <button type="button" className="mrp-btn-add" onClick={addCustomRecipient}>
                    Add
                  </button>
                </div>
              )}

              {selectedEmails.length > 0 && (
                <div className="mrp-chips-wrap">
                  {selectedEmails.map(email => (
                    <span key={email} className="mrp-chip">
                      {getUserDisplayName(email)}
                      <button type="button" className="mrp-chip-x" onClick={() => removeRecipient(email)} aria-label="Remove">
                        <svg width="10" height="10" viewBox="0 0 10 10" fill="none" stroke="currentColor" strokeWidth="2">
                          <line x1="1" y1="1" x2="9" y2="9"/><line x1="9" y1="1" x2="1" y2="9"/>
                        </svg>
                      </button>
                    </span>
                  ))}
                </div>
              )}
            </div>

            {/* Meeting details card */}
            <div className="mrp-card">
              <div className="mrp-card-head">
                <span className="mrp-card-icon">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <rect x="3" y="4" width="18" height="18" rx="2" ry="2"/>
                    <line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                  </svg>
                </span>
                <h2 className="mrp-card-title">Meeting Details</h2>
              </div>

              <div className="mrp-field">
                <label className="mrp-label" htmlFor="mrp-subject">
                  Subject <span className="mrp-req">*</span>
                </label>
                <input
                  id="mrp-subject"
                  type="text"
                  className="mrp-input"
                  placeholder="e.g. Follow-up on audit recommendation REF-001"
                  value={subject}
                  onChange={e => setSubject(e.target.value)}
                />
              </div>

              <div className="mrp-field">
                <label className="mrp-label" htmlFor="mrp-desc">Agenda / Description</label>
                <textarea
                  id="mrp-desc"
                  className="mrp-textarea"
                  rows={4}
                  placeholder="Outline what will be discussed…"
                  value={description}
                  onChange={e => setDescription(e.target.value)}
                />
              </div>

              <div className="mrp-row-2">
                <div className="mrp-field">
                  <label className="mrp-label">Meeting Format</label>
                  <div className="mrp-toggle">
                    {['PHYSICAL', 'VIRTUAL'].map(t => (
                      <button
                        key={t}
                        type="button"
                        className={`mrp-toggle-btn${meetingType === t ? ' mrp-toggle-btn--on' : ''}`}
                        onClick={() => setMeetingType(t)}
                      >
                        {typeLabel(t)}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="mrp-field">
                  <label className="mrp-label" htmlFor="mrp-dt">
                    Proposed Date &amp; Time <span className="mrp-req">*</span>
                  </label>
                  <input
                    id="mrp-dt"
                    type="datetime-local"
                    className="mrp-input"
                    min={minStr}
                    value={proposedDateTime}
                    onChange={e => setProposedDateTime(e.target.value)}
                  />
                </div>
              </div>

              <button type="submit" className="mrp-btn-submit" disabled={submitting}>
                {submitting
                  ? 'Sending…'
                  : selectedEmails.length > 1
                    ? `Send to ${selectedEmails.length} Recipients`
                    : 'Send Meeting Request'}
              </button>
            </div>
          </form>

          {/* ── Right: Sent meetings ── */}
          <div className="mrp-sent-col">
            <div className="mrp-card">
              <div className="mrp-card-head">
                <span className="mrp-card-icon">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>
                  </svg>
                </span>
                <h2 className="mrp-card-title">Sent Requests</h2>
                {sentMeetings.length > 0 && (
                  <span className="mrp-count-badge">{sentMeetings.length}</span>
                )}
              </div>

              {loadingSent ? (
                <div className="mrp-list-msg">Loading…</div>
              ) : sentMeetings.length === 0 ? (
                <div className="mrp-empty-msg">
                  <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" style={{ marginBottom: '0.75rem', opacity: 0.3 }}>
                    <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                  </svg>
                  <p>No meeting requests sent yet.</p>
                </div>
              ) : (
                <div className="mrp-sent-list">
                  {sentMeetings.map(m => {
                    const st = STATUS_LABELS[m.status] || STATUS_LABELS.PENDING;
                    return (
                      <div key={m.id} className="mrp-sent-item">
                        <div className="mrp-sent-top">
                          <span className="mrp-sent-subject">{m.meetingSubject}</span>
                          <span
                            className="mrp-status-pill"
                            style={{ color: st.color, background: st.bg, borderColor: st.border }}
                          >
                            {st.label}
                          </span>
                        </div>
                        <div className="mrp-sent-meta">
                          <span>To: <strong>{m.recipientName || m.recipientEmail}</strong></span>
                          <span className="mrp-meta-sep">·</span>
                          <span>{typeLabel(m.meetingType)}</span>
                        </div>
                        {m.proposedDateTime && (
                          <div className="mrp-sent-dt">
                            {new Date(m.proposedDateTime).toLocaleString('en-RW', {
                              year: 'numeric', month: 'short', day: 'numeric',
                              hour: '2-digit', minute: '2-digit',
                            })}
                          </div>
                        )}
                        {m.meetingDescription && (
                          <div className="mrp-sent-desc">{m.meetingDescription}</div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </Navbar>
  );
};

export default MeetingRequestPage;
