import React, { useState, useEffect, useCallback } from 'react';
import { meetingRequestService } from '../services/api';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import NotificationBell from './NotificationBell';
import { getUserEmail } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import './MeetingInboxPage.css';

const STATUS_CFG = {
  PENDING:     { label: 'Awaiting Response', cls: 'mib-pill--pending'     },
  ACCEPTED:    { label: 'Accepted',          cls: 'mib-pill--accepted'    },
  REJECTED:    { label: 'Rejected',          cls: 'mib-pill--rejected'    },
  RESCHEDULED: { label: 'You Rescheduled',   cls: 'mib-pill--reschedule'  },
  COMPLETED:   { label: 'Completed',         cls: 'mib-pill--completed'   },
  CANCELLED:   { label: 'Cancelled',         cls: 'mib-pill--cancelled'   },
};

const avatarColor = (str = '') => {
  const palette = ['#3b82f6','#8b5cf6','#ec4899','#f59e0b','#10b981','#ef4444','#06b6d4'];
  let hash = 0;
  for (let i = 0; i < str.length; i++) hash = str.charCodeAt(i) + ((hash << 5) - hash);
  return palette[Math.abs(hash) % palette.length];
};

const initials = (name = '', email = '') => {
  if (name) return name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase();
  return (email[0] || '?').toUpperCase();
};

const fmtDt = (dt) => {
  if (!dt) return '—';
  return new Date(dt).toLocaleString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
};

const fmtDate = (dt) => {
  if (!dt) return '—';
  return new Date(dt).toLocaleDateString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
  });
};

const CalIcon = ({ size = 13 }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/>
    <line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
  </svg>
);

const ClockIcon = ({ size = 13 }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>
  </svg>
);

const PhysicalIcon = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>
    <polyline points="9 22 9 12 15 12 15 22"/>
  </svg>
);

const VirtualIcon = () => (
  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <polygon points="23 7 16 12 23 17 23 7"/>
    <rect x="1" y="5" width="15" height="14" rx="2" ry="2"/>
  </svg>
);

const CheckIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
    <polyline points="20 6 9 17 4 12"/>
  </svg>
);

const XIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
    <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
  </svg>
);

const RefreshIcon = ({ spinning }) => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"
    style={{ animation: spinning ? 'mib-spin 0.8s linear infinite' : 'none' }}>
    <polyline points="23 4 23 10 17 10"/>
    <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
  </svg>
);

const MeetingInboxPage = () => {
  const navigate  = useNavigate();
  const userEmail = getUserEmail();

  const [meetings,      setMeetings]      = useState([]);
  const [loading,       setLoading]       = useState(false);
  const [tab,           setTab]           = useState('pending');
  const [acting,        setActing]        = useState({});
  const [rescheduleId,  setRescheduleId]  = useState(null);
  const [rescheduleDate,setRescheduleDate]= useState('');
  const [rescheduleErr, setRescheduleErr] = useState('');

  const { toasts, showToast, removeToast } = useToast();

  const loadMeetings = useCallback(async () => {
    if (!userEmail) return;
    try {
      setLoading(true);
      const data = await meetingRequestService.getMeetingRequestsByRecipient(userEmail);
      setMeetings(Array.isArray(data) ? data : []);
    } catch { setMeetings([]); } finally { setLoading(false); }
  }, [userEmail]);

  useEffect(() => { loadMeetings(); }, [loadMeetings]);

  const stats = {
    total:    meetings.length,
    pending:  meetings.filter(m => m.status === 'PENDING').length,
    accepted: meetings.filter(m => m.status === 'ACCEPTED').length,
    rejected: meetings.filter(m => m.status === 'REJECTED').length,
  };

  const displayed = tab === 'pending'
    ? meetings.filter(m => m.status === 'PENDING')
    : meetings;

  const respond = async (id, status, counterDt) => {
    setActing(a => ({ ...a, [id]: true }));
    try {
      const body = { status };
      if (status === 'RESCHEDULED') body.counterProposedDateTime = counterDt;
      await meetingRequestService.respondToMeeting(id, body);
      const labels = { ACCEPTED: 'accepted', REJECTED: 'rejected', RESCHEDULED: 'rescheduled' };
      showToast({ type: 'success', message: `Meeting ${labels[status] || 'updated'}`, subMessage: 'The requester has been notified by email.' });
      await loadMeetings();
      if (status === 'RESCHEDULED') { setRescheduleId(null); setRescheduleDate(''); }
    } catch (err) {
      showToast({ type: 'error', message: 'Action failed', subMessage: err.message });
    } finally {
      setActing(a => ({ ...a, [id]: false }));
    }
  };

  const submitReschedule = (id) => {
    if (!rescheduleDate) { setRescheduleErr('Please select a date and time.'); return; }
    const dt = new Date(rescheduleDate);
    if (dt <= new Date()) { setRescheduleErr('Must be a future date and time.'); return; }
    respond(id, 'RESCHEDULED', dt.toISOString().slice(0, 19));
  };

  const minDt = () => {
    const d = new Date(); d.setMinutes(d.getMinutes() + 30);
    return d.toISOString().slice(0, 16);
  };

  return (
    <Navbar activePage="meeting-inbox">
      <div className="mib-page">
        <Toast toasts={toasts} remove={removeToast} />

        {/* ── Sticky header ── */}
        <header className="mib-header">
          <div className="mib-header-inner">
            <img src="/Logo.jpeg" alt="RRA Logo" className="mib-logo" onClick={() => navigate('/home')} />
            <div className="mib-header-text">
              <h1 className="mib-header-title">Meeting Inbox</h1>
              <p className="mib-header-sub">Review and respond to meeting requests sent to you</p>
            </div>
            <div className="mib-header-right">
              <NotificationBell userEmail={userEmail} />
              <button className="mib-btn-home" onClick={() => navigate('/home')}>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                  <line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/>
                </svg>
                Home
              </button>
            </div>
          </div>
        </header>

        {/* ── Stats banner ── */}
        <div className="mib-banner">
          <div className="mib-banner-inner">
            <div className="mib-stat-card mib-stat-card--total">
              <span className="mib-stat-n">{stats.total}</span>
              <span className="mib-stat-l">Total Received</span>
            </div>
            <div className="mib-stat-div" />
            <div className="mib-stat-card mib-stat-card--pending">
              <span className="mib-stat-n">{stats.pending}</span>
              <span className="mib-stat-l">Need Response</span>
            </div>
            <div className="mib-stat-div" />
            <div className="mib-stat-card mib-stat-card--accepted">
              <span className="mib-stat-n">{stats.accepted}</span>
              <span className="mib-stat-l">Accepted</span>
            </div>
            <div className="mib-stat-div" />
            <div className="mib-stat-card mib-stat-card--rejected">
              <span className="mib-stat-n">{stats.rejected}</span>
              <span className="mib-stat-l">Rejected</span>
            </div>
          </div>
        </div>

        {/* ── Body ── */}
        <div className="mib-body">

          {/* Tab row */}
          <div className="mib-toolbar">
            <div className="mib-seg">
              <button
                className={`mib-seg-btn${tab === 'pending' ? ' mib-seg-btn--on' : ''}`}
                onClick={() => setTab('pending')}
              >
                Action Required
                {stats.pending > 0 && (
                  <span className="mib-seg-badge">{stats.pending}</span>
                )}
              </button>
              <button
                className={`mib-seg-btn${tab === 'all' ? ' mib-seg-btn--on' : ''}`}
                onClick={() => setTab('all')}
              >
                All Requests
                {stats.total > 0 && (
                  <span className="mib-seg-count">{stats.total}</span>
                )}
              </button>
            </div>
            <button className="mib-refresh-btn" onClick={loadMeetings} disabled={loading} title="Refresh">
              <RefreshIcon spinning={loading} />
              Refresh
            </button>
          </div>

          {/* Pending alert bar */}
          {tab === 'pending' && stats.pending > 0 && (
            <div className="mib-alert-bar">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
              </svg>
              <span>You have <strong>{stats.pending}</strong> meeting request{stats.pending > 1 ? 's' : ''} waiting for your response.</span>
            </div>
          )}

          {/* List / empty */}
          {loading ? (
            <div className="mib-empty">
              <div className="mib-loading-ring" />
              <p className="mib-empty-sub">Loading your meeting requests…</p>
            </div>
          ) : displayed.length === 0 ? (
            <div className="mib-empty">
              <div className="mib-empty-icon-wrap">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round">
                  <polyline points="22 12 16 12 14 15 10 15 8 12 2 12"/>
                  <path d="M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"/>
                </svg>
              </div>
              <p className="mib-empty-title">
                {tab === 'pending' ? 'All caught up' : 'No meeting requests'}
              </p>
              <p className="mib-empty-sub">
                {tab === 'pending'
                  ? 'There are no meetings waiting for your response right now.'
                  : 'No one has sent you a meeting request yet.'}
              </p>
              {tab === 'pending' && stats.total > 0 && (
                <button className="mib-empty-link" onClick={() => setTab('all')}>
                  View all {stats.total} request{stats.total > 1 ? 's' : ''}
                </button>
              )}
            </div>
          ) : (
            <div className="mib-list">
              {displayed.map(m => {
                const st        = STATUS_CFG[m.status] || STATUS_CFG.PENDING;
                const isPending = m.status === 'PENDING';
                const isActing  = !!acting[m.id];
                const isThisReschedule = rescheduleId === m.id;
                const bg        = avatarColor(m.requestedBy || '');
                const avi       = initials(m.requesterName || '', m.requestedBy || '');

                return (
                  <div key={m.id} className={`mib-card${isPending ? ' mib-card--actionable' : ''}`}>

                    {/* Card header */}
                    <div className="mib-card-head">
                      <div className="mib-avatar" style={{ background: bg }}>{avi}</div>
                      <div className="mib-card-from">
                        <span className="mib-from-name">{m.requesterName || m.requestedBy}</span>
                        <span className="mib-from-email">{m.requestedBy}</span>
                      </div>
                      <span className={`mib-pill ${st.cls}`}>{st.label}</span>
                    </div>

                    {/* Subject line */}
                    <h3 className="mib-subject">{m.meetingSubject}</h3>

                    {/* Chips row */}
                    <div className="mib-chips">
                      <span className="mib-chip mib-chip--type">
                        {m.meetingType === 'PHYSICAL' ? <PhysicalIcon /> : <VirtualIcon />}
                        {m.meetingType === 'PHYSICAL' ? 'In-Person' : 'Virtual'}
                      </span>
                      <span className="mib-chip">
                        <CalIcon />
                        {fmtDate(m.proposedDateTime)}
                      </span>
                      <span className="mib-chip">
                        <ClockIcon />
                        {m.proposedDateTime
                          ? new Date(m.proposedDateTime).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })
                          : '—'}
                      </span>
                      <span className="mib-chip mib-chip--muted">
                        Received {fmtDate(m.createdAt)}
                      </span>
                    </div>

                    {/* Description */}
                    {m.meetingDescription && (
                      <div className="mib-desc-block">
                        <p className="mib-desc-label">Agenda</p>
                        <p className="mib-desc">{m.meetingDescription}</p>
                      </div>
                    )}

                    {/* Waiting-on-requester notice */}
                    {m.status === 'RESCHEDULED' && m.counterProposedDateTime && (
                      <div className="mib-waiting-notice">
                        <ClockIcon size={14} />
                        <span>You proposed <strong>{fmtDt(m.counterProposedDateTime)}</strong> — waiting for the requester to confirm.</span>
                      </div>
                    )}

                    {/* Action area */}
                    {isPending && (
                      <div className="mib-action-area">
                        <div className="mib-action-row">
                          <button
                            className="mib-act mib-act--accept"
                            disabled={isActing}
                            onClick={() => respond(m.id, 'ACCEPTED')}
                          >
                            <CheckIcon /> Accept
                          </button>
                          <button
                            className={`mib-act mib-act--reschedule${isThisReschedule ? ' mib-act--active' : ''}`}
                            disabled={isActing}
                            onClick={() => {
                              if (isThisReschedule) { setRescheduleId(null); setRescheduleDate(''); setRescheduleErr(''); }
                              else { setRescheduleId(m.id); setRescheduleDate(''); setRescheduleErr(''); }
                            }}
                          >
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                              <polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
                            </svg>
                            {isThisReschedule ? 'Cancel' : 'Propose New Time'}
                          </button>
                          <button
                            className="mib-act mib-act--reject"
                            disabled={isActing}
                            onClick={() => respond(m.id, 'REJECTED')}
                          >
                            <XIcon /> Reject
                          </button>
                        </div>

                        {isThisReschedule && (
                          <div className="mib-reschedule-form">
                            <p className="mib-rs-title">Select a new date and time to propose</p>
                            <div className="mib-rs-row">
                              <input
                                type="datetime-local"
                                className="mib-rs-input"
                                min={minDt()}
                                value={rescheduleDate}
                                onChange={e => { setRescheduleDate(e.target.value); setRescheduleErr(''); }}
                              />
                              <button
                                className="mib-rs-send"
                                disabled={isActing || !rescheduleDate}
                                onClick={() => submitReschedule(m.id)}
                              >
                                {isActing ? 'Sending…' : 'Send Proposal'}
                              </button>
                            </div>
                            {rescheduleErr && <p className="mib-rs-err">{rescheduleErr}</p>}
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
    </Navbar>
  );
};

export default MeetingInboxPage;
