import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { backupService } from '../services/api';
import { canAccessAdminFeatures, getUserRole } from '../utils/roleUtils';
import NotificationBell from './NotificationBell';
import Toast, { useToast } from './Toast';
import Navbar from './Navbar';
import ActionMenu from './ActionMenu';
import { actionIcons } from './actionIcons';
import './BackupManagement.css';

const BackupManagement = () => {
  const navigate = useNavigate();
  const { toasts, showToast, removeToast } = useToast();
  const [confirm, setConfirm] = useState(null); // { message, onConfirm }
  const [backups, setBackups] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [userRole, setUserRole] = useState(null);
  const [userEmail, setUserEmail] = useState('');
  const [creatingBackup, setCreatingBackup] = useState(false);
  const [restoringBackupId, setRestoringBackupId] = useState(null);
  const [backupDescription, setBackupDescription] = useState('');
  const [bSortField, setBSortField] = useState('createdAt');
  const [bSortDir,   setBSortDir]   = useState('desc');

  const handleBSort = (field) => {
    setBSortDir(d => bSortField === field ? (d === 'asc' ? 'desc' : 'asc') : 'asc');
    setBSortField(field);
  };
  const BSortIcon = ({ field }) => {
    if (bSortField !== field) return <span style={{ marginLeft: 4, opacity: 0.35 }}>↕</span>;
    return <span style={{ marginLeft: 4, color: 'var(--color-primary)' }}>{bSortDir === 'asc' ? '↑' : '↓'}</span>;
  };

  // Helper: show a custom confirmation dialog instead of window.confirm()
  const showConfirm = (message, onConfirm) => setConfirm({ message, onConfirm });
  const resolveConfirm = (yes) => {
    if (yes && confirm?.onConfirm) confirm.onConfirm();
    setConfirm(null);
  };

  useEffect(() => {
    const role = getUserRole();
    const email = localStorage.getItem('userEmail');
    setUserRole(role);
    setUserEmail(email || '');

    if (role && !canAccessAdminFeatures(role)) {
      navigate('/home');
    } else if (role) {
      fetchBackups();
    }
  }, [navigate]);

  const fetchBackups = async () => {
    try {
      setLoading(true);
      setError('');
      const data = await backupService.getAllBackups();
      setBackups(data);
    } catch (err) {
      setError(err.message || 'Failed to load backups');
      console.error('Error fetching backups:', err);
    } finally {
      setLoading(false);
    }
  };

  const handleCreateBackup = () => {
    showConfirm('Create a new manual backup? This may take a few moments.', async () => {
      try {
        setCreatingBackup(true);
        setError('');
        await backupService.createBackup('MANUAL', backupDescription);
        setBackupDescription('');
        showToast({ type: 'success', message: 'Backup created successfully!', subMessage: 'Your data has been backed up.' });
        fetchBackups();
      } catch (err) {
        setError(err.message || 'Failed to create backup');
        showToast({ type: 'error', message: 'Backup failed', subMessage: err.message || 'Please try again.' });
      } finally {
        setCreatingBackup(false);
      }
    });
  };

  const handleDownloadBackup = async (id, fileName) => {
    try {
      await backupService.downloadBackup(id);
    } catch (err) {
      setError(err.message || 'Failed to download backup');
      console.error('Error downloading backup:', err);
    }
  };

  const handleRestoreBackup = (id) => {
    showConfirm('⚠️ WARNING: Restoring this backup will replace ALL current data. This cannot be undone. Are you absolutely sure?', async () => {
      try {
        setRestoringBackupId(id);
        setError('');
        await backupService.restoreBackup(id);
        showToast({ type: 'success', message: 'Backup restored!', subMessage: 'The system may need to restart to apply all changes.' });
        fetchBackups();
      } catch (err) {
        setError(err.message || 'Failed to restore backup');
        showToast({ type: 'error', message: 'Restore failed', subMessage: err.message || 'Please try again.' });
      } finally {
        setRestoringBackupId(null);
      }
    });
  };

  const handleDeleteBackup = (id) => {
    showConfirm('Delete this backup? This action cannot be undone.', async () => {
      try {
        setError('');
        await backupService.deleteBackup(id);
        showToast({ type: 'success', message: 'Backup deleted', subMessage: 'The backup has been removed.' });
        fetchBackups();
      } catch (err) {
        setError(err.message || 'Failed to delete backup');
        showToast({ type: 'error', message: 'Delete failed', subMessage: err.message || 'Please try again.' });
      }
    });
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

  const getStatusBadgeClass = (status) => {
    switch (status) {
      case 'COMPLETED':
        return 'status-completed';
      case 'IN_PROGRESS':
        return 'status-in-progress';
      case 'FAILED':
        return 'status-failed';
      case 'RESTORED':
        return 'status-restored';
      default:
        return 'status-unknown';
    }
  };

  const sortedBackups = useMemo(() => {
    const dir = bSortDir === 'asc' ? 1 : -1;
    return [...backups].sort((a, b) => {
      switch (bSortField) {
        case 'backupFileName': return dir * (a.backupFileName || '').localeCompare(b.backupFileName || '');
        case 'backupType':     return dir * (a.backupType || '').localeCompare(b.backupType || '');
        case 'status':         return dir * (a.status || '').localeCompare(b.status || '');
        default:               return dir * ((a.createdAt || '') < (b.createdAt || '') ? -1 : 1);
      }
    });
  }, [backups, bSortField, bSortDir]);

  const getBackupTypeLabel = (type) => {
    switch (type) {
      case 'SCHEDULED':
        return 'Scheduled';
      case 'MANUAL':
        return 'Manual';
      case 'FULL':
        return 'Full';
      case 'INCREMENTAL':
        return 'Incremental';
      default:
        return type;
    }
  };

  // Surface failure reasons + live progress: a backup stuck IN_PROGRESS means
  // pg_dump is still running (or wedged) — poll until it flips to a final state.
  const hasInProgress = backups.some((b) => b.status === 'IN_PROGRESS');
  const failedCount = useMemo(() => backups.filter((b) => b.status === 'FAILED').length, [backups]);

  useEffect(() => {
    if (!hasInProgress) return undefined;
    const interval = setInterval(() => { fetchBackups(); }, 5000);
    return () => clearInterval(interval);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hasInProgress]);

  if (!userRole) {
    return <div className="backup-container"><div className="loading">Loading...</div></div>;
  }

  if (!canAccessAdminFeatures(userRole)) {
    return (
      <div className="backup-container">
        <div className="permission-denied">
          <h2>Access Denied</h2>
          <p>Only ADMIN can access backup management.</p>
          <button className="btn-primary" onClick={() => navigate('/home')}>
            Go to Home
          </button>
        </div>
      </div>
    );
  }

  return (
    <Navbar activePage="backup">
    <div className="backup-container">
      <Toast toasts={toasts} remove={removeToast} />

      {/* Custom Confirm Dialog */}
      {confirm && (
        <div className="confirm-overlay">
          <div className="confirm-dialog">
            <p className="confirm-message">{confirm.message}</p>
            <div className="confirm-actions">
              <button className="confirm-btn confirm-cancel" onClick={() => resolveConfirm(false)}>Cancel</button>
              <button className="confirm-btn confirm-ok" onClick={() => resolveConfirm(true)}>Confirm</button>
            </div>
          </div>
        </div>
      )}

      <header className="backup-header">
        <div className="header-content">
          <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
          <div className="header-title">
            <h1>Backup Management</h1>
            <p>Rwanda Revenue Authority - Database Backup & Recovery</p>
          </div>
          <div className="header-actions">
            <NotificationBell userEmail={userEmail} />
            <button className="btn-secondary" onClick={() => navigate('/home')}>
              Back to Home
            </button>
          </div>
        </div>
      </header>

      <main className="backup-main">
        {error && (
          <div className="alert alert-error">
            {error}
          </div>
        )}

        {/* Create Backup Section */}
        <section className="backup-section">
          <h2 className="section-title">Create New Backup</h2>
          <div className="create-backup-form">
            <div className="form-group">
              <label htmlFor="backupDescription">Description (Optional)</label>
              <textarea
                id="backupDescription"
                value={backupDescription}
                onChange={(e) => setBackupDescription(e.target.value)}
                rows="2"
                placeholder="Enter a description for this backup..."
              />
            </div>
            <button
              className="btn-primary"
              onClick={handleCreateBackup}
              disabled={creatingBackup}
            >
              {creatingBackup ? 'Creating Backup...' : 'Create Backup'}
            </button>
          </div>
        </section>

        {/* Backup List Section */}
        <section className="backup-section">
          <div className="section-header">
            <h2 className="section-title">
              Backup History
              {failedCount > 0 && (
                <span className="backup-failed-count" title={`${failedCount} backup(s) failed recently`}>
                  {failedCount} failed
                </span>
              )}
              {hasInProgress && (
                <span className="backup-progress-note" title="A backup is running — this list refreshes automatically">
                  refreshing while a backup is running…
                </span>
              )}
            </h2>
            <button className="btn-secondary" onClick={fetchBackups} disabled={loading}>
              Refresh
            </button>
          </div>

          {loading ? (
            <div className="loading">Loading backups...</div>
          ) : backups.length === 0 ? (
            <div className="no-backups">No backups found.</div>
          ) : (
            <div className="backup-table-container table-scrollbar-safe">
              <table className="backup-table">
                <thead>
                  <tr>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleBSort('backupFileName')}>File Name<BSortIcon field="backupFileName"/></th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleBSort('backupType')}>Type<BSortIcon field="backupType"/></th>
                    <th>Size</th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleBSort('status')}>Status<BSortIcon field="status"/></th>
                    <th style={{ cursor: 'pointer' }} onClick={() => handleBSort('createdAt')}>Created At<BSortIcon field="createdAt"/></th>
                    <th>Created By</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {sortedBackups.map((backup) => (
                    <tr key={backup.id}>
                      <td className="file-name">{backup.backupFileName}</td>
                      <td>{getBackupTypeLabel(backup.backupType)}</td>
                      <td>{backup.fileSizeFormatted || 'N/A'}</td>
                      <td>
                        <span
                          className={`status-badge ${getStatusBadgeClass(backup.status)}`}
                          title={backup.status === 'FAILED' && backup.errorMessage ? backup.errorMessage : undefined}
                        >
                          {backup.status}
                        </span>
                        {backup.status === 'FAILED' && backup.errorMessage && (
                          <div className="backup-error-note" title={backup.errorMessage}>
                            {backup.errorMessage}
                          </div>
                        )}
                      </td>
                      <td>{formatDate(backup.createdAt)}</td>
                      <td>{backup.createdBy || 'SYSTEM'}</td>
                      <td className="actions-cell">
                        <ActionMenu actions={(() => {
                          const acts = [];
                          if (backup.status === 'COMPLETED') {
                            acts.push({
                              key: 'download',
                              label: 'Download',
                              icon: actionIcons.download,
                              onClick: () => handleDownloadBackup(backup.id, backup.backupFileName),
                            });
                            acts.push({
                              key: 'restore',
                              label: restoringBackupId === backup.id ? 'Restoring…' : 'Restore',
                              icon: actionIcons.reset,
                              disabled: restoringBackupId === backup.id,
                              onClick: () => handleRestoreBackup(backup.id),
                            });
                          }
                          if (backup.status !== 'RESTORED') {
                            acts.push({
                              key: 'delete',
                              label: 'Delete',
                              icon: actionIcons.trash,
                              divider: true,
                              danger: true,
                              onClick: () => handleDeleteBackup(backup.id),
                            });
                          }
                          return acts;
                        })()} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Information Section */}
        <section className="backup-section info-section">
          <h2 className="section-title">Backup Policy Information</h2>
          <div className="info-content">
            <div className="info-item">
              <strong>Automatic Backups:</strong> Daily backups are automatically created at 2:00 AM.
            </div>
            <div className="info-item">
              <strong>Retention Period:</strong> Backups are retained for 30 days, after which they are automatically deleted.
            </div>
            <div className="info-item">
              <strong>Storage Location:</strong> Backups are stored in the configured backup directory on the server.
            </div>
            <div className="info-item">
              <strong>Disaster Recovery:</strong> Use the Restore function to recover from a backup. This will replace all current data.
            </div>
          </div>
        </section>
      </main>

      <footer className="backup-footer">
        <p>&copy; 2026 Rwanda Revenue Authority - Internal Audit and Integrity Department</p>
      </footer>
    </div>
    </Navbar>
  );
};

export default BackupManagement;

