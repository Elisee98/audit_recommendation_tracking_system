import React, { useState, useEffect, useCallback } from 'react';
import { meetingRequestService } from '../services/api';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import NotificationBell from './NotificationBell';
import { getUserEmail } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import './MeetingInboxPage.css';

const STATUS_CFG = {
  PENDING:     { label: 'Pending',     cls: 'mib-pill--pending'     },
  ACCEPTED:    { label: 'Accepted',    cls: 'mib-pill--accepted'    },
  REJECTED:    { label: 'Rejected',    cls: 'mib-pill--rejected'    },
  RESCHEDULED: { label: 'Rescheduled by you', cls: 'mib-pill--reschedule' },
  COMPLETED:   { label: 'Completed',   cls: 'mib-pill--completed'   },
  CANCELLED:   { label: 'Cancelled',   cls: 'mib-pill--cancelled'   },
};

const STATUS_BORDER = {
  PENDING:     '#f59e0b',
  ACCEPTED:    '#22c55e',
  REJECTED:    '#ef4444',
  RESCHEDULED: '#8b5cf6',
  COMPLETED:   '#0ea5e9',
  CANCELLED:   '#94a3b8',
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

const TABS = [
  { key: 'pending',  label: 'Action Required' },
  { key: 'all',     label: 'All Requests'    },
];

const MeetingInboxPage = () => {
  const navigate   = useNavigate();
  const userEmail  = getUserEmail();

  const [meetings, setMeetings]   = useState([]);
  const [loading,  setLoading]    = useState(false);
  const [tab, setTab]             = useState('pending');
  const [acting,   setActing]     = useState({});       // { [id]: true }
  const [rescheduleId, setRescheduleId] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState('');
  const [rescheduleErr, setRescheduleErr]   = useState('');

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

  const pendingCount = meetings.filter(m => m.status === 'PENDING').length;

  const displayed = tab === 'pending'
    ? meetings.filter(m => m.status === 'PENDING')
    : meetings;

  const respond = async (id, status, counterDt) => {
    setActing(a => ({ ...a, [id]: true }));
    try {
      const body = { status };
      if (status === 'RESCHEDULED') body.counterProposedDateTime = counterDt;
      await meetingRequestService.respondToMeeting(id, body);
      showToast({ type: 'success', message: `Meeting marked as ${status.toLowerCase()}`, subMessage: 'The requester has been notified by email.' });
      await loadMeetings();
      if (status === 'RESCHEDULED') { setRescheduleId(null); setRescheduleDate(''); }
    } catch (err) {
      showToast({ type: 'error', message: 'Action failed', subMessage: err.message });
    } finally {
      setActing(a => ({ ...a, [id]: false }));
    }
  };

  const openReschedule = (id) => {
    setRescheduleId(id);
    setRescheduleDate('');
    setRescheduleErr('');
  };

  const submitReschedule = (id) => {
    if (!rescheduleDate) { setRescheduleErr('Please pick a date and time.'); return; }
    const dt = new Date(rescheduleDate);
    if (dt <= new Date()) { setRescheduleErr('Must be a future date and time.'); return; }
    const isoLocal = dt.toISOString().slice(0, 19);
    respond(id, 'RESCHEDULED', isoLocal);
  };

  const minDateTime = () => {
    const d = new Date();
    d.setMinutes(d.getMinutes() + 30);
    return d.toISOString().slice(0, 16);
  };

  return (
    <Navbar activePage="meeting-inbox">
      <div className="mib-page">
        <Toast toasts={toasts} remove={removeToast} />

        {/* Header */}
        <header className="mib-header">
          <div className="mib-header-inner">
            <img src="/Logo.jpeg" alt="RRA Logo" className="mib-logo" onClick={() => navigate('/home')} />
            <div>
              <h1 className="mib-header-title">Meeting Inbox</h1>
              <p className="mib-header-sub">Rwanda Revenue Authority — Respond to meeting requests sent to you</p>
            </div>
            <div className="mib-header-right">
              <NotificationBell userEmail={userEmail} />
              <button className="mib-btn-home" onClick={() => navigate('/home')}>← Home</button>
            </div>
          </div>
        </header>

        <div className="mib-body">
          {/* Tab bar */}
          <div className="mib-tabs-bar">
            {TABS.map(t => (
              <button
                key={t.key}
                className={`mib-tab${tab === t.key ? ' mib-tab--active' : ''}`}
                onClick={() => setTab(t.key)}
              >
                {t.label}
                {t.key === 'pending' && pendingCount > 0 && (
                  <span className="mib-tab-badge">{pendingCount}</span>
                )}
              </button>
            ))}
            <div className="mib-tabs-spacer" />
            <button className="mib-btn-refresh" onClick={loadMeetings} disabled={loading} title="Refresh">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" style={{ animation: loading ? 'mib-spin 0.8s linear infinite' : 'none' }}>
                <polyline points="23 4 23 10 17 10"/>
                <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
              </svg>
            </button>
          </div>

          {/* List */}
          {loading ? (
            <div className="mib-empty"><p className="mib-empty-title">Loading…</p></div>
          ) : displayed.length === 0 ? (
            <div className="mib-empty">
              <svg width="44" height="44" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.2" strokeLinecap="round" strokeLinejoin="round" className="mib-empty-icon">
                <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
              </svg>
              <p className="mib-empty-title">{tab === 'pending' ? 'No pending requests' : 'No meeting requests'}</p>
              <p className="mib-empty-sub">{tab === 'pending' ? 'You\'re all caught up — no meetings need your response.' : 'No one has sent you a meeting request yet.'}</p>
            </div>
          ) : (
            <div className="mib-list">
              {displayed.map(m => {
                const st = STATUS_CFG[m.status] || STATUS_CFG.PENDING;
                const borderColor = STATUS_BORDER[m.status] || '#94a3b8';
                const isActing = !!acting[m.id];
                const isPending = m.status === 'PENDING';
                const isReschedulingThis = rescheduleId === m.id;
                const requesterName = m.requesterName || m.requestedBy || 'Unknown';
                const avatarBg = avatarColor(m.requestedBy || '');
                const avi = initials(m.requesterName || '', m.requestedBy || '');

                return (
                  <div key={m.id} className="mib-item" style={{ borderLeftColor: borderColor }}>
                    {/* Top row */}
                    <div className="mib-item-top">
                      <div className="mib-requester">
                        <div className="mib-avatar" style={{ background: avatarBg }}>{avi}</div>
                        <div>
                          <span className="mib-requester-name">{requesterName}</span>
                          <span className="mib-requester-email">{m.requestedBy}</span>
                        </div>
                      </div>
                      <span className={`mib-status-pill ${st.cls}`}>{st.label}</span>
                    </div>

                    {/* Subject */}
                    <p className="mib-subject">{m.meetingSubject}</p>

                    {/* Meta row */}
                    <div className="mib-meta">
                      <span className="mib-meta-item">
                        {m.meetingType === 'PHYSICAL' ? <PhysicalIcon /> : <VirtualIcon />}
                        {m.meetingType === 'PHYSICAL' ? 'In-Person' : 'Virtual'}
                      </span>
                      <span className="mib-meta-sep">·</span>
                      <span className="mib-meta-item">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                        </svg>
                        Proposed: {fmtDt(m.proposedDateTime)}
                      </span>
                      <span className="mib-meta-sep">·</span>
                      <span className="mib-meta-item">Received {fmtDt(m.createdAt)}</span>
                    </div>

                    {/* Description */}
                    {m.meetingDescription && (
                      <p className="mib-desc">{m.meetingDescription}</p>
                    )}

                    {/* Counter-proposed time (when the requester sent back a new time after our reschedule) */}
                    {m.status === 'RESCHEDULED' && m.counterProposedDateTime && (
                      <div className="mib-counter-info">
                        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>
                        </svg>
                        You proposed: <strong>{fmtDt(m.counterProposedDateTime)}</strong> — waiting for requester's response
                      </div>
                    )}

                    {/* Action buttons — only for PENDING */}
                    {isPending && (
                      <div className="mib-actions">
                        <button
                          className="mib-btn mib-btn--accept"
                          disabled={isActing}
                          onClick={() => respond(m.id, 'ACCEPTED')}
                        >
                          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                            <polyline points="20 6 9 17 4 12"/>
                          </svg>
                          Accept
                        </button>

                        <button
                          className="mib-btn mib-btn--reschedule"
                          disabled={isActing}
                          onClick={() => isReschedulingThis ? setRescheduleId(null) : openReschedule(m.id)}
                        >
                          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                            <polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
                          </svg>
                          {isReschedulingThis ? 'Cancel' : 'Reschedule'}
                        </button>

                        <button
                          className="mib-btn mib-btn--reject"
                          disabled={isActing}
                          onClick={() => respond(m.id, 'REJECTED')}
                        >
                          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
                          </svg>
                          Reject
                        </button>
                      </div>
                    )}

                    {/* Reschedule date picker */}
                    {isPending && isReschedulingThis && (
                      <div className="mib-reschedule-panel">
                        <p className="mib-reschedule-label">Propose a new date &amp; time</p>
                        <div className="mib-reschedule-row">
                          <input
                            type="datetime-local"
                            className="mib-dt-input"
                            min={minDateTime()}
                            value={rescheduleDate}
                            onChange={e => { setRescheduleDate(e.target.value); setRescheduleErr(''); }}
                          />
                          <button
                            className="mib-btn mib-btn--confirm"
                            disabled={isActing || !rescheduleDate}
                            onClick={() => submitReschedule(m.id)}
                          >
                            {isActing ? 'Sending…' : 'Propose Time'}
                          </button>
                        </div>
                        {rescheduleErr && <p className="mib-reschedule-err">{rescheduleErr}</p>}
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
