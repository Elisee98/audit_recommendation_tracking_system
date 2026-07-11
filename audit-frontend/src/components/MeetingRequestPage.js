import React, { useState, useEffect, useCallback } from 'react';
import { meetingRequestService, userManagementService } from '../services/api';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import NotificationBell from './NotificationBell';
import { getUserEmail, getUserRole, canRequestMeetings } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import './MeetingRequestPage.css';

const STATUS_CFG = {
  PENDING:     { label: 'Pending',     cls: 'pill--pending'  },
  ACCEPTED:    { label: 'Accepted',    cls: 'pill--accepted' },
  REJECTED:    { label: 'Rejected',    cls: 'pill--rejected' },
  RESCHEDULED: { label: 'Rescheduled', cls: 'pill--reschedule' },
  COMPLETED:   { label: 'Completed',   cls: 'pill--completed' },
  CANCELLED:   { label: 'Cancelled',   cls: 'pill--cancelled' },
};

const STATUS_BORDER = {
  PENDING:     '#f59e0b',
  ACCEPTED:    '#22c55e',
  REJECTED:    '#ef4444',
  RESCHEDULED: '#8b5cf6',
  COMPLETED:   '#0ea5e9',
  CANCELLED:   '#94a3b8',
};

const initials = (u) => {
  if (!u) return '?';
  const name = `${u.firstName || ''} ${u.lastName || ''}`.trim();
  if (name) return name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase();
  return (u.email || '?')[0].toUpperCase();
};

const avatarColor = (str = '') => {
  const palette = ['#3b82f6','#8b5cf6','#ec4899','#f59e0b','#10b981','#ef4444','#06b6d4'];
  let hash = 0;
  for (let i = 0; i < str.length; i++) hash = str.charCodeAt(i) + ((hash << 5) - hash);
  return palette[Math.abs(hash) % palette.length];
};

const UserAvatar = ({ user, size = 32 }) => {
  const bg = avatarColor(user?.email || '');
  return (
    <div className="mrp-avatar" style={{ width: size, height: size, background: bg, fontSize: size * 0.38 }}>
      {initials(user)}
    </div>
  );
};

const PhysicalIcon = () => (
  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>
    <polyline points="9 22 9 12 15 12 15 22"/>
  </svg>
);

const VirtualIcon = () => (
  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <polygon points="23 7 16 12 23 17 23 7"/>
    <rect x="1" y="5" width="15" height="14" rx="2" ry="2"/>
  </svg>
);

const CalIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
  </svg>
);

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

  const [actingId,       setActingId]       = useState(null);
  const [proposeNewId,   setProposeNewId]   = useState(null);
  const [proposeNewDt,   setProposeNewDt]   = useState('');
  const [proposeNewErr,  setProposeNewErr]  = useState('');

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
    } catch { } finally { setLoadingUsers(false); }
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
      if (!`${u.firstName || ''} ${u.lastName || ''} ${u.email || ''}`.toLowerCase().includes(q)) return false;
    }
    return true;
  });

  const toggleEmail = email => setSelectedEmails(prev =>
    prev.includes(email) ? prev.filter(e => e !== email) : [...prev, email]
  );

  const addCustomRecipient = () => {
    const email = customEmail.trim();
    if (!email || !email.includes('@')) { showToast({ type: 'warning', message: 'Enter a valid email address' }); return; }
    if (!selectedEmails.includes(email)) setSelectedEmails(prev => [...prev, email]);
    setCustomEmail('');
  };

  const removeRecipient = email => setSelectedEmails(prev => prev.filter(e => e !== email));

  const getUserObj = email => users.find(x => x.email === email);

  const getUserDisplayName = email => {
    const u = getUserObj(email);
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
      showToast({ type: 'success', message: `Meeting request sent to ${ok} recipient${ok > 1 ? 's' : ''}`, subMessage: 'They will be notified by email.' });
      setSubject(''); setDescription(''); setProposedDateTime('');
      setSelectedEmails([]); setMeetingType('PHYSICAL');
      await loadSentMeetings();
    }
    if (errs.length > 0) showToast({ type: 'error', message: `${errs.length} request(s) failed`, subMessage: errs[0] });
  };

  const doRequesterAction = async (id, action, newDt) => {
    setActingId(id);
    try {
      const body = { action };
      if (action === 'PROPOSE_NEW_TIME') body.newProposedDateTime = newDt;
      await meetingRequestService.requesterAction(id, body);
      const msg = action === 'ACCEPT_RESCHEDULE'
        ? 'New time accepted — meeting is confirmed!'
        : 'New time proposed — recipient will be notified.';
      showToast({ type: 'success', message: msg });
      setProposeNewId(null); setProposeNewDt('');
      await loadSentMeetings();
    } catch (err) {
      showToast({ type: 'error', message: 'Action failed', subMessage: err.message });
    } finally { setActingId(null); }
  };

  const submitProposeNew = (id) => {
    if (!proposeNewDt) { setProposeNewErr('Please pick a date and time.'); return; }
    const dt = new Date(proposeNewDt);
    if (dt <= new Date()) { setProposeNewErr('Must be a future date and time.'); return; }
    doRequesterAction(id, 'PROPOSE_NEW_TIME', dt.toISOString().slice(0, 19));
  };

  const fmtDt = (dt) => dt ? new Date(dt).toLocaleString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
  }) : '—';

  const minDateTime = new Date();
  minDateTime.setMinutes(minDateTime.getMinutes() + 30);
  const minStr = minDateTime.toISOString().slice(0, 16);

  const typeLabel = t => t === 'PHYSICAL' ? 'In-Person' : 'Virtual';

  const sentStats = {
    pending:   sentMeetings.filter(m => m.status === 'PENDING').length,
    accepted:  sentMeetings.filter(m => m.status === 'ACCEPTED').length,
    completed: sentMeetings.filter(m => m.status === 'COMPLETED').length,
  };

  return (
    <Navbar activePage="meeting-requests">
      <div className="mrp-page">
        <Toast toasts={toasts} remove={removeToast} />

        {/* ── Page header ── */}
        <header className="mrp-header">
          <div className="mrp-header-inner">
            <img src="/Logo.jpeg" alt="RRA Logo" className="mrp-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="mrp-header-title">Meeting Requests</h1>
              <p className="mrp-header-sub">Rwanda Revenue Authority — Schedule meetings with departments</p>
            </div>
            <div className="mrp-header-right">
              <NotificationBell userEmail={userEmail} />
              <button className="mrp-btn-home" onClick={() => navigate('/home')}>← Home</button>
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
                      placeholder="Search name or email…"
                      value={userSearch}
                      onChange={e => setUserSearch(e.target.value)}
                    />
                  </div>
                  <div className="mrp-user-list">
                    {loadingUsers ? (
                      <div className="mrp-list-msg">Loading users…</div>
                    ) : filteredUsers.length === 0 ? (
                      <div className="mrp-list-msg">No users match the filter.</div>
                    ) : filteredUsers.map(u => {
                      const checked = selectedEmails.includes(u.email);
                      return (
                        <label key={u.email} className={`mrp-user-row${checked ? ' mrp-user-row--on' : ''}`}>
                          <input type="checkbox" className="mrp-checkbox" checked={checked} onChange={() => toggleEmail(u.email)} />
                          <UserAvatar user={u} size={32} />
                          <div className="mrp-user-info">
                            <span className="mrp-user-name">{`${u.firstName || ''} ${u.lastName || ''}`.trim() || u.email}</span>
                            <span className="mrp-user-email">{u.email}</span>
                          </div>
                          {u.department && <span className="mrp-dept-chip">{u.department}</span>}
                        </label>
                      );
                    })}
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
                  <button type="button" className="mrp-btn-add" onClick={addCustomRecipient}>+ Add</button>
                </div>
              )}

              {selectedEmails.length > 0 && (
                <div className="mrp-chips-wrap">
                  {selectedEmails.map(email => {
                    const u = getUserObj(email);
                    return (
                      <span key={email} className="mrp-chip">
                        <UserAvatar user={u || { email }} size={18} />
                        {getUserDisplayName(email)}
                        <button type="button" className="mrp-chip-x" onClick={() => removeRecipient(email)} aria-label="Remove">
                          <svg width="9" height="9" viewBox="0 0 10 10" fill="none" stroke="currentColor" strokeWidth="2.5">
                            <line x1="1" y1="1" x2="9" y2="9"/><line x1="9" y1="1" x2="1" y2="9"/>
                          </svg>
                        </button>
                      </span>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Meeting details card */}
            <div className="mrp-card">
              <div className="mrp-card-head">
                <span className="mrp-card-icon">
                  <CalIcon />
                </span>
                <h2 className="mrp-card-title">Meeting Details</h2>
              </div>

              <div className="mrp-field">
                <label className="mrp-label" htmlFor="mrp-subject">Subject <span className="mrp-req">*</span></label>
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
                    {[['PHYSICAL', <PhysicalIcon />], ['VIRTUAL', <VirtualIcon />]].map(([t, icon]) => (
                      <button
                        key={t}
                        type="button"
                        className={`mrp-toggle-btn${meetingType === t ? ' mrp-toggle-btn--on' : ''}`}
                        onClick={() => setMeetingType(t)}
                      >
                        {icon}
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
                {submitting ? (
                  'Sending…'
                ) : (
                  <>
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                      <line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>
                    </svg>
                    {selectedEmails.length > 1 ? `Send to ${selectedEmails.length} Recipients` : 'Send Meeting Request'}
                  </>
                )}
              </button>
            </div>
          </form>

          {/* ── Right: Sent meetings ── */}
          <div className="mrp-sent-col">
            {/* Stats row */}
            {sentMeetings.length > 0 && (
              <div className="mrp-stats-row">
                <div className="mrp-stat">
                  <span className="mrp-stat-num" style={{ color: '#f59e0b' }}>{sentStats.pending}</span>
                  <span className="mrp-stat-lbl">Pending</span>
                </div>
                <div className="mrp-stat-div" />
                <div className="mrp-stat">
                  <span className="mrp-stat-num" style={{ color: '#22c55e' }}>{sentStats.accepted}</span>
                  <span className="mrp-stat-lbl">Accepted</span>
                </div>
                <div className="mrp-stat-div" />
                <div className="mrp-stat">
                  <span className="mrp-stat-num" style={{ color: '#0ea5e9' }}>{sentStats.completed}</span>
                  <span className="mrp-stat-lbl">Completed</span>
                </div>
              </div>
            )}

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
                <button
                  type="button"
                  className="mrp-btn-refresh"
                  onClick={loadSentMeetings}
                  disabled={loadingSent}
                  title="Refresh status"
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" style={{ animation: loadingSent ? 'mrp-spin 0.8s linear infinite' : 'none' }}>
                    <polyline points="23 4 23 10 17 10"/>
                    <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
                  </svg>
                </button>
              </div>

              {loadingSent ? (
                <div className="mrp-list-msg">Loading…</div>
              ) : sentMeetings.length === 0 ? (
                <div className="mrp-empty-msg">
                  <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.25" strokeLinecap="round" strokeLinejoin="round" className="mrp-empty-icon">
                    <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                  </svg>
                  <p className="mrp-empty-title">No requests yet</p>
                  <p className="mrp-empty-sub">Fill in the form and send your first meeting request.</p>
                </div>
              ) : (
                <div className="mrp-sent-list">
                  {sentMeetings.map(m => {
                    const st = STATUS_CFG[m.status] || STATUS_CFG.PENDING;
                    const borderColor = STATUS_BORDER[m.status] || STATUS_BORDER.PENDING;
                    const recipientUser = users.find(u => u.email === m.recipientEmail);
                    const isRescheduled = m.status === 'RESCHEDULED';
                    const isProposingNew = proposeNewId === m.id;
                    const isActing = actingId === m.id;
                    return (
                      <div key={m.id} className="mrp-sent-item" style={{ borderLeftColor: borderColor }}>
                        <div className="mrp-sent-top">
                          <span className="mrp-sent-subject">{m.meetingSubject}</span>
                          <span className={`mrp-status-pill ${st.cls}`}>{st.label}</span>
                        </div>
                        <div className="mrp-sent-recipient">
                          <UserAvatar user={recipientUser || { email: m.recipientEmail, firstName: m.recipientName }} size={22} />
                          <span>{m.recipientName || m.recipientEmail}</span>
                        </div>
                        <div className="mrp-sent-footer">
                          <span className="mrp-sent-type">
                            {m.meetingType === 'PHYSICAL' ? <PhysicalIcon /> : <VirtualIcon />}
                            {typeLabel(m.meetingType)}
                          </span>
                          {m.proposedDateTime && (
                            <span className="mrp-sent-dt">
                              <CalIcon />
                              {fmtDt(m.proposedDateTime)}
                            </span>
                          )}
                        </div>
                        {m.meetingDescription && (
                          <div className="mrp-sent-desc">{m.meetingDescription}</div>
                        )}

                        {/* Counter-proposed time from recipient + requester action buttons */}
                        {isRescheduled && m.counterProposedDateTime && (
                          <div className="mrp-reschedule-panel">
                            <div className="mrp-reschedule-notice">
                              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                                <circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>
                              </svg>
                              <span>Recipient proposed a new time: <strong>{fmtDt(m.counterProposedDateTime)}</strong></span>
                            </div>
                            <div className="mrp-reschedule-actions">
                              <button
                                className="mrp-btn-action mrp-btn-action--accept"
                                disabled={isActing}
                                onClick={() => doRequesterAction(m.id, 'ACCEPT_RESCHEDULE')}
                              >
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                                  <polyline points="20 6 9 17 4 12"/>
                                </svg>
                                Accept New Time
                              </button>
                              <button
                                className="mrp-btn-action mrp-btn-action--propose"
                                disabled={isActing}
                                onClick={() => { setProposeNewId(isProposingNew ? null : m.id); setProposeNewDt(''); setProposeNewErr(''); }}
                              >
                                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                                  <polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
                                </svg>
                                {isProposingNew ? 'Cancel' : 'Propose Another Time'}
                              </button>
                            </div>
                            {isProposingNew && (
                              <div className="mrp-propose-row">
                                <input
                                  type="datetime-local"
                                  className="mrp-input"
                                  min={minStr}
                                  value={proposeNewDt}
                                  onChange={e => { setProposeNewDt(e.target.value); setProposeNewErr(''); }}
                                />
                                <button
                                  className="mrp-btn-action mrp-btn-action--send"
                                  disabled={isActing || !proposeNewDt}
                                  onClick={() => submitProposeNew(m.id)}
                                >
                                  {isActing ? 'Sending…' : 'Send'}
                                </button>
                                {proposeNewErr && <p className="mrp-propose-err">{proposeNewErr}</p>}
                              </div>
                            )}
                          </div>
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
