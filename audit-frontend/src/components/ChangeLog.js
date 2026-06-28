import React, { useState, useEffect } from 'react';
import { auditRecommendationService } from '../services/api';
import './ChangeLog.css';

const ChangeLog = ({ recommendationId }) => {
  const [changeLogs, setChangeLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (recommendationId) {
      fetchChangeLogs();
    }
  }, [recommendationId]);

  const fetchChangeLogs = async () => {
    try {
      setLoading(true);
      setError('');
      const logs = await auditRecommendationService.getChangeLogs(recommendationId);
      setChangeLogs(logs);
    } catch (err) {
      setError(err.message || 'Failed to load change logs');
      console.error('Error fetching change logs:', err);
    } finally {
      setLoading(false);
    }
  };

  const formatDate = (dateString) => {
    if (!dateString) return 'N/A';
    const date = new Date(dateString);
    return date.toLocaleString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  };

  const getChangeTypeLabel = (changeType) => {
    switch (changeType) {
      case 'CREATED':
        return 'Created';
      case 'UPDATED':
        return 'Updated';
      case 'IMPLEMENTATION_STATUS_CHANGED':
        return 'Implementation Status Changed';
      case 'WORKFLOW_STATUS_CHANGED':
        return 'Workflow Status Changed';
      default:
        return changeType;
    }
  };

  const getChangeTypeIcon = (changeType) => {
    switch (changeType) {
      case 'CREATED':
        return '✨';
      case 'UPDATED':
        return '✏️';
      case 'IMPLEMENTATION_STATUS_CHANGED':
        return '🔄';
      case 'WORKFLOW_STATUS_CHANGED':
        return '📋';
      default:
        return '📝';
    }
  };

  if (loading) {
    return (
      <div className="change-log-container">
        <div className="loading">Loading change logs...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="change-log-container">
        <div className="error-message">{error}</div>
      </div>
    );
  }

  if (changeLogs.length === 0) {
    return (
      <div className="change-log-container">
        <div className="no-changes">No change history available.</div>
      </div>
    );
  }

  return (
    <div className="change-log-container">
      <h3 className="change-log-title">Change History</h3>
      <div className="change-log-list">
        {changeLogs.map((log) => (
          <div key={log.id} className="change-log-item">
            <div className="change-log-header">
              <span className="change-type-icon">{getChangeTypeIcon(log.changeType)}</span>
              <div className="change-log-info">
                <span className="change-type">{getChangeTypeLabel(log.changeType)}</span>
                <span className="change-date">{formatDate(log.changedAt)}</span>
              </div>
            </div>
            <div className="change-log-details">
              <div className="changed-by">
                Changed by: <strong>{log.changedByName || log.changedByEmail}</strong>
              </div>
              {log.fieldName && (
                <div className="field-change">
                  <span className="field-name">{log.fieldName}:</span>
                  {log.oldValue && (
                    <span className="old-value"> {log.oldValue}</span>
                  )}
                  {log.oldValue && log.newValue && (
                    <span className="arrow"> → </span>
                  )}
                  {log.newValue && (
                    <span className="new-value">{log.newValue}</span>
                  )}
                </div>
              )}
              {log.justification && (
                <div className="justification">
                  <strong>Justification:</strong> {log.justification}
                </div>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

export default ChangeLog;

