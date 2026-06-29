import React, { useState, useEffect, useCallback } from 'react';
import { meetingRequestService, userManagementService } from '../services/api';
import Navbar from './Navbar';
import Toast, { useToast } from './Toast';
import { getUserEmail, getUserRole, canRequestMeetings } from '../utils/roleUtils';
import { useNavigate } from 'react-router-dom';
import './MeetingRequestPage.css';

const STATUS_LABELS = {
  PENDING: { label: 'Pending', color: '#d97706', bg: '#fef3c7' },
  ACCEPTED: { label: 'Accepted', color: '#16a34a', bg: '#dcfce7' },
  REJECTED: { label: 'Rejected', color: '#dc2626', bg: '#fee2e2' },
  RESCHEDULED: { label: 'Rescheduled', color: '#7c3aed', bg: '#ede9fe' },
  COMPLETED: { label: 'Completed', color: '#0369a1', bg: '#e0f2fe' },
  CANCELLED: { label: 'Cancelled', color: '#64748b', bg: '#f1f5f9' },
};

const MeetingRequestPage = () => {
  const navigate = useNavigate();
  const userEmail = getUserEmail();
  const userRole = getUserRole();

  const [users, setUsers] = useState([]);
  const [sentMeetings, setSentMeetings] = useState([]);
  const [loadingUsers, setLoadingUsers] = useState(false);
  const [loadingSent, setLoadingSent] = useState(false);

  const [selectedEmails, setSelectedEmails] = useState([]);
  const [subject, setSubject] = useState('');
  const [description, setDescription] = useState('');
  const [meetingType, setMeetingType] = useState('PHYSICAL');
  const [proposedDateTime, setProposedDateTime] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [recipientTab, setRecipientTab] = useState('users');
  const [customEmail, setCustomEmail] = useState('');
  const [customName, setCustomName] = useState('');
  const [deptFilter, setDeptFilter] = useState('');

  const { toasts, showToast, removeToast } = useToast();

  useEffect(() => {
    if (!userRole || !canRequestMeetings(userRole)) {
      navigate('/home');
      return;
    }
    loadUsers();
    loadSentMeetings();
  }, [userRole, navigate]);

  const loadUsers = async () => {
    try {
      setLoadingUsers(true);
      const data = await userManagementService.getAllUsers();
      setUsers(Array.isArray(data) ? data : (data.users || data.content || []));
    } catch {
      // silently ignore
    } finally {
      setLoadingUsers(false);
    }
  };

  const loadSentMeetings = useCallback(async () => {
    if (!userEmail) return;
    try {
      setLoadingSent(true);
      const data = await meetingRequestService.getMeetingRequestsByRequester(userEmail);
      setSentMeetings(Array.isArray(data) ? data : []);
    } catch {
      setSentMeetings([]);
    } finally {
      setLoadingSent(false);
    }
  }, [userEmail]);

  const departments = [...new Set(users.map((u) => u.department).filter(Boolean))].sort();
  const filteredUsers = users.filter((u) => {
    if (!deptFilter) return true;
    return u.department === deptFilter;
  });

  const toggleEmail = (email) => {
    setSelectedEmails((prev) =>
      prev.includes(email) ? prev.filter((e) => e !== email) : [...prev, email]
    );
  };

  const addCustomRecipient = () => {
    const email = customEmail.trim();
    if (!email || !email.includes('@')) {
      showToast({ type: 'warning', message: 'Enter a valid email address' });
      return;
    }
    if (!selectedEmails.includes(email)) {
      setSelectedEmails((prev) => [...prev, email]);
    }
    setCustomEmail('');
    setCustomName('');
  };

  const removeRecipient = (email) => {
    setSelectedEmails((prev) => prev.filter((e) => e !== email));
  };

  const getUserName = (email) => {
    const u = users.find((x) => x.email === email);
    return u ? `${u.firstName || ''} ${u.lastName || ''}`.trim() || email : email;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (selectedEmails.length === 0) {
      showToast({ type: 'warning', message: 'Select at least one recipient' });
      return;
    }
    if (!subject.trim()) {
      showToast({ type: 'warning', message: 'Subject is required' });
      return;
    }
    if (!proposedDateTime) {
      showToast({ type: 'warning', message: 'Proposed date & time is required' });
      return;
    }

    setSubmitting(true);
    let successCount = 0;
    const errors = [];

    for (const email of selectedEmails) {
      try {
        await meetingRequestService.createMeetingRequest({
          recipientEmail: email,
          recipientName: getUserName(email),
          meetingSubject: subject.trim(),
          meetingDescription: description.trim(),
          meetingType,
          proposedDateTime: new Date(proposedDateTime).toISOString().slice(0, 19),
        });
        successCount++;
      } catch (err) {
        errors.push(`${email}: ${err.message}`);
      }
    }

    setSubmitting(false);

    if (successCount > 0) {
      showToast({
        type: 'success',
        message: `Meeting request sent to ${successCount} recipient${successCount > 1 ? 's' : ''}`,
        subMessage: 'They will be notified by email.',
      });
      setSubject('');
      setDescription('');
      setProposedDateTime('');
      setSelectedEmails([]);
      setMeetingType('PHYSICAL');
      await loadSentMeetings();
    }
    if (errors.length > 0) {
      showToast({ type: 'error', message: `${errors.length} request(s) failed`, subMessage: errors[0] });
    }
  };

  const minDateTime = new Date();
  minDateTime.setMinutes(minDateTime.getMinutes() + 30);
  const minStr = minDateTime.toISOString().slice(0, 16);

  return (
    <Navbar activePage="meeting-requests">
      <div className="mrp-container">
        <Toast toasts={toasts} remove={removeToast} />

        <div className="mrp-header">
          <h1 className="mrp-title">Meeting Requests</h1>
          <p className="mrp-subtitle">Schedule a meeting with one or multiple departments and notify them via email.</p>
        </div>

        <div className="mrp-layout">
          {/* ── Form ── */}
          <form className="mrp-form" onSubmit={handleSubmit}>
            <div className="mrp-card">
              <h2 className="mrp-card-title">New Meeting Request</h2>

              {/* Recipients */}
              <div className="mrp-section">
                <label className="mrp-label">Recipients <span className="mrp-required">*</span></label>

                <div className="mrp-tabs">
                  <button type="button" className={`mrp-tab ${recipientTab === 'users' ? 'mrp-tab--active' : ''}`} onClick={() => setRecipientTab('users')}>
                    From User List
                  </button>
                  <button type="button" className={`mrp-tab ${recipientTab === 'custom' ? 'mrp-tab--active' : ''}`} onClick={() => setRecipientTab('custom')}>
                    Add by Email
                  </button>
                </div>

                {recipientTab === 'users' && (
                  <div className="mrp-user-picker">
                    <select className="mrp-select" value={deptFilter} onChange={(e) => setDeptFilter(e.target.value)}>
                      <option value="">All departments</option>
                      {departments.map((d) => <option key={d} value={d}>{d}</option>)}
                    </select>
                    <div className="mrp-user-list">
                      {loadingUsers ? (
                        <div className="mrp-loading">Loading users…</div>
                      ) : filteredUsers.length === 0 ? (
                        <div className="mrp-empty">No users found</div>
                      ) : (
                        filteredUsers.map((u) => (
                          <label key={u.email} className={`mrp-user-row ${selectedEmails.includes(u.email) ? 'mrp-user-row--selected' : ''}`}>
                            <input
                              type="checkbox"
                              checked={selectedEmails.includes(u.email)}
                              onChange={() => toggleEmail(u.email)}
                              className="mrp-checkbox"
                            />
                            <div className="mrp-user-info">
                              <span className="mrp-user-name">{u.firstName || ''} {u.lastName || ''}</span>
                              <span className="mrp-user-email">{u.email}</span>
                            </div>
                            {u.department && <span className="mrp-dept-badge">{u.department}</span>}
                          </label>
                        ))
                      )}
                    </div>
                  </div>
                )}

                {recipientTab === 'custom' && (
                  <div className="mrp-custom-email">
                    <div className="mrp-input-row">
                      <input
                        type="email"
                        className="mrp-input"
                        placeholder="recipient@example.com"
                        value={customEmail}
                        onChange={(e) => setCustomEmail(e.target.value)}
                        onKeyDown={(e) => e.key === 'Enter' && (e.preventDefault(), addCustomRecipient())}
                      />
                      <input
                        type="text"
                        className="mrp-input"
                        placeholder="Name (optional)"
                        value={customName}
                        onChange={(e) => setCustomName(e.target.value)}
                      />
                      <button type="button" className="mrp-btn-add" onClick={addCustomRecipient}>Add</button>
                    </div>
                  </div>
                )}

                {selectedEmails.length > 0 && (
                  <div className="mrp-selected-recipients">
                    <span className="mrp-selected-label">{selectedEmails.length} selected:</span>
                    <div className="mrp-chips">
                      {selectedEmails.map((email) => (
                        <span key={email} className="mrp-chip">
                          {getUserName(email)}
                          <button type="button" className="mrp-chip-remove" onClick={() => removeRecipient(email)}>×</button>
                        </span>
                      ))}
                    </div>
                  </div>
                )}
              </div>

              {/* Subject */}
              <div className="mrp-section">
                <label className="mrp-label" htmlFor="mrp-subject">
                  Meeting Subject <span className="mrp-required">*</span>
                </label>
                <input
                  id="mrp-subject"
                  type="text"
                  className="mrp-input"
                  placeholder="e.g. Follow-up on audit recommendation #REF-001"
                  value={subject}
                  onChange={(e) => setSubject(e.target.value)}
                />
              </div>

              {/* Description */}
              <div className="mrp-section">
                <label className="mrp-label" htmlFor="mrp-desc">Agenda / Description</label>
                <textarea
                  id="mrp-desc"
                  className="mrp-textarea"
                  rows={4}
                  placeholder="Describe what will be discussed in the meeting…"
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                />
              </div>

              {/* Type + DateTime side by side */}
              <div className="mrp-row-2">
                <div className="mrp-section">
                  <label className="mrp-label">Meeting Type</label>
                  <div className="mrp-type-toggle">
                    {['PHYSICAL', 'VIRTUAL'].map((t) => (
                      <button
                        key={t}
                        type="button"
                        className={`mrp-type-btn ${meetingType === t ? 'mrp-type-btn--active' : ''}`}
                        onClick={() => setMeetingType(t)}
                      >
                        {t === 'PHYSICAL' ? '🏢 In-Person' : '💻 Virtual'}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="mrp-section">
                  <label className="mrp-label" htmlFor="mrp-dt">
                    Proposed Date &amp; Time <span className="mrp-required">*</span>
                  </label>
                  <input
                    id="mrp-dt"
                    type="datetime-local"
                    className="mrp-input"
                    min={minStr}
                    value={proposedDateTime}
                    onChange={(e) => setProposedDateTime(e.target.value)}
                  />
                </div>
              </div>

              <div className="mrp-actions">
                <button type="submit" className="mrp-btn-submit" disabled={submitting}>
                  {submitting ? 'Sending…' : `Send Meeting Request${selectedEmails.length > 1 ? ` to ${selectedEmails.length} recipients` : ''}`}
                </button>
              </div>
            </div>
          </form>

          {/* ── Sent Meetings ── */}
          <div className="mrp-sent">
            <div className="mrp-card">
              <h2 className="mrp-card-title">Sent Requests</h2>
              {loadingSent ? (
                <div className="mrp-loading">Loading…</div>
              ) : sentMeetings.length === 0 ? (
                <div className="mrp-empty-sent">No meeting requests sent yet.</div>
              ) : (
                <div className="mrp-sent-list">
                  {sentMeetings.map((m) => {
                    const st = STATUS_LABELS[m.status] || STATUS_LABELS.PENDING;
                    return (
                      <div key={m.id} className="mrp-sent-card">
                        <div className="mrp-sent-top">
                          <span className="mrp-sent-subject">{m.meetingSubject}</span>
                          <span className="mrp-status-badge" style={{ color: st.color, background: st.bg }}>
                            {st.label}
                          </span>
                        </div>
                        <div className="mrp-sent-meta">
                          <span>To: <strong>{m.recipientName || m.recipientEmail}</strong></span>
                          <span>{m.meetingType === 'VIRTUAL' ? '💻 Virtual' : '🏢 In-Person'}</span>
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
