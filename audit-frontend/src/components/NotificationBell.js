import React, { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { notificationService } from '../services/api';
import { isManagementRole, getUserRole, canSubmitDepartmentEvidence, canUploadRecommendations } from '../utils/roleUtils';
import './NotificationBell.css';

const NotificationBell = ({ userEmail }) => {
  const navigate = useNavigate();
  const [unreadCount, setUnreadCount] = useState(0);
  const [notifications, setNotifications] = useState([]);
  const [isOpen, setIsOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const dropdownRef = useRef(null);

  const fetchUnreadCount = React.useCallback(async () => {
    if (!userEmail) return;
    try {
      const count = await notificationService.getUnreadCount(userEmail);
      setUnreadCount(count || 0);
    } catch {
      // Keep last known value during transient failures
    }
  }, [userEmail]);

  const fetchNotifications = React.useCallback(async () => {
    if (!userEmail) return;
    try {
      setLoading(true);
      const data = await notificationService.getUnreadNotifications(userEmail);
      setNotifications(data || []);
    } catch {
      // Keep last known list during transient failures
    } finally {
      setLoading(false);
    }
  }, [userEmail]);

  useEffect(() => {
    if (userEmail) {
      fetchUnreadCount();
      if (isOpen) {
        fetchNotifications();
      }
    }
  }, [userEmail, isOpen, fetchUnreadCount, fetchNotifications]);

  useEffect(() => {
    // Close dropdown when clicking outside
    const handleClickOutside = (event) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setIsOpen(false);
      }
    };

    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }

    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  // Poll for new notifications every 30 seconds
  useEffect(() => {
    if (!userEmail) return;

    const interval = setInterval(() => {
      fetchUnreadCount();
      if (isOpen) {
        fetchNotifications();
      }
    }, 30000);

    return () => clearInterval(interval);
  }, [userEmail, isOpen, fetchUnreadCount, fetchNotifications]);

  const handleToggle = () => {
    setIsOpen(!isOpen);
  };

  const handleMarkAsRead = async (notificationId) => {
    try {
      await notificationService.markAsRead(notificationId);
      setNotifications(notifications.filter(n => n.id !== notificationId));
      setUnreadCount(Math.max(0, unreadCount - 1));
    } catch {
      // Optimistic UI — retry will fix on next poll
    }
  };

  const handleNotificationClick = async (notification) => {
    handleMarkAsRead(notification.id);
    setIsOpen(false);

    const role = getUserRole();
    const { evidenceId, recommendationId } = notification;
    // Backend serializes the field as `type` (NotificationResponse); keep
    // `notificationType` as a fallback for payloads that still carry it.
    const notificationType = notification.notificationType || notification.type;
    const isDeptStaff = canSubmitDepartmentEvidence(role);
    const isDirector  = isManagementRole(role);
    const isAuditor   = canUploadRecommendations(role) && !isDeptStaff;

    // ── Evidence notifications ──────────────────────────────────
    if (evidenceId) {
      if (isDeptStaff) {
        // Dept staff: see their own sent evidence
        navigate('/department/sent-evidence');
      } else if (isAuditor || isDirector) {
        // Auditors / directors: open audit-entry to link the evidence to a recommendation
        navigate(`/audit-entry?standaloneEvidenceId=${evidenceId}`);
      }
      return;
    }

    // ── Recommendation notifications ────────────────────────────
    if (recommendationId) {
      if (isDirector) {
        // Directors go straight to the recommendation in the review page
        navigate(`/director-review/${recommendationId}`);
      } else if (isAuditor && notificationType === 'RECOMMENDATION_SUBMITTED') {
        // A submitted response can only be reviewed on the validation screen —
        // the department's answer and its attached evidence render nowhere else,
        // so the Reports list would show the auditor nothing to act on.
        navigate(`/audit/validation?id=${recommendationId}`);
      } else {
        // Auditors and dept staff: Reports page highlights the row
        navigate(`/reports?highlight=${recommendationId}`);
      }
      return;
    }

    // ── No specific ID — route by type + role ───────────────────
    if (notificationType === 'MEETING_REQUESTED') {
      // Recipient of a meeting request answers in the Meeting Inbox.
      navigate('/meeting-inbox');
    } else if (notificationType === 'MEETING_RESPONDED') {
      // Requester sees accept/reject/reschedule outcomes in Meeting Requests.
      navigate('/meeting-requests');
    } else if (notificationType === 'SIGNUP_REQUEST_RECEIVED') {
      navigate('/user-management');
    } else if (notificationType === 'STANDALONE_EVIDENCE_SUBMITTED') {
      navigate(isDeptStaff ? '/department/sent-evidence' : '/audit/sent-evidence');
    } else if (notificationType === 'RECOMMENDATION_DISPATCHED') {
      navigate(isDeptStaff ? '/reports' : '/director-review');
    } else if (isDirector) {
      navigate('/director-review');
    } else {
      navigate('/reports');
    }
  };

  const handleMarkAllAsRead = async () => {
    if (!userEmail) return;
    try {
      await notificationService.markAllAsRead(userEmail);
      setNotifications([]);
      setUnreadCount(0);
    } catch {
      // Will be corrected on next poll cycle
    }
  };

  const formatDate = (dateString) => {
    const date = new Date(dateString);
    const now = new Date();
    const diffMs = now - date;
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMs / 3600000);
    const diffDays = Math.floor(diffMs / 86400000);

    if (diffMins < 1) return 'Just now';
    if (diffMins < 60) return `${diffMins}m ago`;
    if (diffHours < 24) return `${diffHours}h ago`;
    if (diffDays < 7) return `${diffDays}d ago`;
    return date.toLocaleDateString();
  };

  const getNotificationTypeLabel = (type) => {
    const labels = {
      SIGNUP_REQUEST_RECEIVED: 'New Signup Request',
      SIGNUP_REQUEST_DECIDED: 'Signup Request Decision',
      RECOMMENDATION_UPLOADED: 'New Recommendation',
      RECOMMENDATION_SUBMITTED: 'Submitted for Validation',
  RECOMMENDATION_ASSIGNED_TO_AUDITED_DEPARTMENT: 'Assigned to an Audited Department',
      RECOMMENDATION_UPDATED: 'Updated by Audit Team',
      RECOMMENDATION_VALIDATED: 'Validated by Director',
      WORKFLOW_STATUS_CHANGED: 'Workflow Status Changed',
      STANDALONE_EVIDENCE_SUBMITTED: 'Department evidence submitted',
      EVIDENCE_UPLOADED: 'Evidence Uploaded',
      MEETING_REQUESTED: 'Meeting Request',
      MEETING_RESPONDED: 'Meeting Update',
    };
    return labels[type] || type;
  };

  if (!userEmail) return null;

  return (
    <div className="notification-bell-container" ref={dropdownRef}>
      <button className="notification-bell-button" onClick={handleToggle}>
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
          <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path>
          <path d="M13.73 21a2 2 0 0 1-3.46 0"></path>
        </svg>
        {unreadCount > 0 && (
          <span className="notification-badge">{unreadCount > 99 ? '99+' : unreadCount}</span>
        )}
      </button>

      {isOpen && (
        <div className="notification-dropdown">
          <div className="notification-header">
            <h3>Notifications</h3>
            {notifications.length > 0 && (
              <button className="mark-all-read-btn" onClick={handleMarkAllAsRead}>
                Mark all as read
              </button>
            )}
          </div>

          <div className="notification-list">
            {loading ? (
              <div className="notification-loading">Loading...</div>
            ) : notifications.length === 0 ? (
              <div className="notification-empty">No new notifications</div>
            ) : (
              notifications.map((notification) => (
                <div
                  key={notification.id}
                  className="notification-item notification-item--clickable"
                  onClick={() => handleNotificationClick(notification)}
                  style={{ cursor: 'pointer' }}
                  title="Click to go to the related task"
                >
                  <div className="notification-content">
                    <div className="notification-item-header">
                      <div className="notification-type">{getNotificationTypeLabel(notification.notificationType || notification.type)}</div>
                      <span className="notification-nav-arrow" aria-hidden="true">→</span>
                    </div>
                    {notification.recommendationNumber && (
                      <div className="notification-rec-number">#{notification.recommendationNumber}</div>
                    )}
                    {notification.fileName && (
                      <div className="notification-file-name">{notification.fileName}</div>
                    )}
                    <div className="notification-message">{notification.message}</div>
                    <div className="notification-time">{formatDate(notification.createdAt)}</div>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
};

export default NotificationBell;