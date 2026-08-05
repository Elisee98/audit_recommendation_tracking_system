import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardService } from '../services/api';
import NotificationBell from './NotificationBell';
import { isManagementRole, getDirectorTitle, getUserRole, getUserDepartment, canAccessAdminFeatures, canSubmitDepartmentEvidence, canUploadRecommendations, isAuditor, logout, canRequestMeetings } from '../utils/roleUtils';
import './Home.css';

const DEPARTMENT_DISPLAY_NAME = 'Internal Audit and Integrity Dept';

const LEGACY_DEPARTMENT_NAMES = [
  'Internal Audit and Integrity Department',
  'Internal audit and Integrity Department (IAID)',
  'Internal Audit & Integrity Department',
  'Internal Audit Department',
];

const mapDepartmentName = (name) => {
  if (!name) return name;
  const trimmed = String(name).trim();
  const isLegacy = LEGACY_DEPARTMENT_NAMES.some(
    (old) => trimmed.toLowerCase() === old.toLowerCase(),
  );
  return isLegacy ? DEPARTMENT_DISPLAY_NAME : trimmed;
};

const Home = () => {
  const navigate = useNavigate();
  const [selectedDepartment, setSelectedDepartment] = useState('');
  const [dashboardStats, setDashboardStats] = useState({
    totalRecommendations: 0, pending: 0, inProgress: 0,
    completed: 0, overdue: 0, uploaded: 0, submitted: 0, validated: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');
  const [userEmail, setUserEmail]       = useState('');
  const [userRole, setUserRole]         = useState(null);
  const [userDepartment, setUserDepartment] = useState('');

  useEffect(() => {
    const email      = localStorage.getItem('userEmail');
    const role       = getUserRole();
    const department = getUserDepartment();
    setUserEmail(email || '');
    setUserRole(role);
    setUserDepartment(department || '');
    if (role && canSubmitDepartmentEvidence(role) && department) setSelectedDepartment(department);
  }, []);

  useEffect(() => {
    fetchDashboardStats();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedDepartment]);

  const fetchDashboardStats = async () => {
    try {
      setLoading(true); setError('');
      const stats = await dashboardService.getDashboardStats(selectedDepartment || null);
      setDashboardStats(stats);
    } catch (err) {
      setError(err.message || 'Failed to load dashboard statistics');
    } finally {
      setLoading(false);
    }
  };

  const [sidebarHidden, setSidebarHidden] = React.useState(true);
  const handleLogout = () => { logout(navigate); };

  const activityStatus = [
    { label: 'Recommendations Uploaded',  count: dashboardStats.uploaded,  total: dashboardStats.totalRecommendations, color: 'var(--success)',        iconType: 'upload'   },
    { label: 'Submissions by Departments', count: dashboardStats.submitted, total: dashboardStats.totalRecommendations, color: 'var(--color-primary)',  iconType: 'building' },
    { label: 'Validated by Auditors',     count: dashboardStats.validated, total: dashboardStats.totalRecommendations, color: 'var(--warning)',        iconType: 'check'    },
  ];

  const renderIcon = (iconType, color = 'currentColor') => {
    const p = { width: '22', height: '22', viewBox: '0 0 24 24', fill: 'none', stroke: color, strokeWidth: '2', strokeLinecap: 'round', strokeLinejoin: 'round' };
    switch (iconType) {
      case 'chart':    return <svg {...p}><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>;
      case 'clock':    return <svg {...p}><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>;
      case 'check':    return <svg {...p}><polyline points="20 6 9 17 4 12"/></svg>;
      case 'warning':  return <svg {...p}><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>;
      case 'upload':   return <svg {...p}><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>;
      case 'building': return <svg {...p}><rect x="4" y="2" width="16" height="20" rx="2"/><line x1="9" y1="22" x2="9" y2="12"/><line x1="15" y1="22" x2="15" y2="12"/><line x1="4" y1="12" x2="20" y2="12"/><line x1="4" y1="6" x2="20" y2="6"/></svg>;
      case 'plus':     return <svg {...p}><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="12" y1="18" x2="12" y2="12"/><line x1="9" y1="15" x2="15" y2="15"/></svg>;
      case 'dispatch': return <svg {...p}><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>;
      case 'validate': return <svg {...p}><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>;
      case 'draft':    return <svg {...p}><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/><polyline points="17 21 17 13 7 13 7 21"/><polyline points="7 3 7 8 15 8"/></svg>;
      case 'reports':  return <svg {...p}><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>;
      case 'grid':     return <svg {...p}><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>;
      case 'users':    return <svg {...p}><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>;
      case 'help':     return <svg {...p}><circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>;
      case 'shield':   return <svg {...p}><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>;
      default:         return null;
    }
  };

  const isDirectorUser = userRole && isManagementRole(userRole);
  const isDeptStaff    = userRole && canSubmitDepartmentEvidence(userRole);
  const directorTitle  = userRole ? getDirectorTitle(userRole) : '';

  const getPageTitle = () => {
    if (isDirectorUser) return directorTitle;
    if (isDeptStaff) return 'Department Homepage';
    return 'Homepage';
  };

  const getPageSubtitle = () => {
    if (isDirectorUser) return 'Audit Recommendation Validation';
    if (isDeptStaff) return `Rwanda Revenue Authority${userDepartment ? ` — ${mapDepartmentName(userDepartment)}` : ''}`;
    return `Rwanda Revenue Authority — ${DEPARTMENT_DISPLAY_NAME}`;
  };

  const pct = (part, total) => (total > 0 ? Math.round((part / total) * 100) : 0);

  const getActionCards = () => {
    const cards = [];
    if (isDirectorUser) {
      cards.push({ label: 'Dispatch',        sub: 'Send to departments',  iconType: 'dispatch',  onClick: () => navigate('/director-review?view=dispatch') });
      cards.push({ label: 'Validate',         sub: 'Review evidence',      iconType: 'validate',  onClick: () => navigate('/director-review') });
    }
    if (userRole && canUploadRecommendations(userRole)) {
      cards.push({ label: 'New Entry',        sub: 'Create recommendation', iconType: 'plus',     onClick: () => navigate('/audit-entry') });
      cards.push({ label: 'Saved Drafts',     sub: 'Continue later',        iconType: 'draft',    onClick: () => navigate('/audit/drafts') });
    }
    if (userRole && isAuditor(userRole)) {
      cards.push({ label: 'Validate Evidence', sub: 'Review submissions',   iconType: 'validate', onClick: () => navigate('/audit/validation') });
    }
    if (isDeptStaff) {
      cards.push({ label: 'Submit Evidence',  sub: 'Upload files',          iconType: 'upload',   onClick: () => navigate('/department/evidence') });
    }
    cards.push({ label: 'Reports',           sub: 'View analytics',        iconType: 'reports',  onClick: () => navigate('/reports') });
    cards.push({ label: 'Analytics',         sub: 'Full dashboard',        iconType: 'grid',     onClick: () => navigate('/dashboard') });
    if (userRole && canAccessAdminFeatures(userRole)) {
      cards.push({ label: 'Manage Users',    sub: 'User accounts',         iconType: 'users',    onClick: () => navigate('/user-management') });
    }
    cards.push({ label: 'Help',              sub: 'Get support',           iconType: 'help',     onClick: () => navigate('/help') });
    return cards;
  };

  const ChevronIcon = () => (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="13 17 18 12 13 7"/><polyline points="6 17 11 12 6 7"/>
    </svg>
  );

  /* ── Donut + pipeline analytics ── */
  const AnalyticsChart = () => {
    const total = Math.max(dashboardStats.totalRecommendations, 1);
    const r     = 56; const circ = 2 * Math.PI * r;
    const segs  = [
      { val: dashboardStats.completed, color: '#10b981' },
      { val: dashboardStats.pending,   color: '#f59e0b' },
      { val: dashboardStats.overdue,   color: '#ef4444' },
    ];
    const usedFrac = segs.reduce((s, x) => s + x.val / total, 0);
    const allSegs  = [...segs, { val: Math.max((1 - usedFrac) * total, 0), color: null }];
    let angle = -90;

    return (
      <section className="h-section h-analytics-section">
        <div className="h-eyebrow"><ChevronIcon /> ANALYTICS</div>
        <h2 className="h-section-title">Completion Analytics</h2>
        <div className="h-analytics-layout">

          {/* Donut card */}
          <div className="h-donut-card">
            <div className="h-donut-wrap">
              <svg viewBox="0 0 160 160" width="160" height="160">
                <circle cx="80" cy="80" r={r} fill="none" stroke="var(--color-surface-alt)" strokeWidth="20"/>
                {allSegs.map((seg, i) => {
                  if (seg.val <= 0) return null;
                  const frac = seg.val / total;
                  const dash = frac * circ;
                  const rot  = angle;
                  angle += frac * 360;
                  if (!seg.color) return null;
                  return (
                    <circle key={i} cx="80" cy="80" r={r} fill="none"
                      stroke={seg.color} strokeWidth="20"
                      strokeDasharray={`${dash} ${circ - dash}`}
                      strokeLinecap="butt"
                      transform={`rotate(${rot} 80 80)`}
                    />
                  );
                })}
                <circle cx="80" cy="80" r="40" fill="var(--color-surface)"/>
                <text x="80" y="76" textAnchor="middle" fill="var(--color-heading)" fontSize="22" fontWeight="800">
                  {pct(dashboardStats.completed, dashboardStats.totalRecommendations)}%
                </text>
                <text x="80" y="94" textAnchor="middle" fill="var(--color-text-muted)" fontSize="10">
                  Complete
                </text>
              </svg>
            </div>
            <div className="h-donut-legend">
              {[
                { label: 'Completed', val: dashboardStats.completed, color: '#10b981' },
                { label: 'Pending',   val: dashboardStats.pending,   color: '#f59e0b' },
                { label: 'Overdue',   val: dashboardStats.overdue,   color: '#ef4444' },
              ].map(l => (
                <div key={l.label} className="h-leg-item">
                  <span className="h-leg-dot" style={{ background: l.color }}/>
                  <span className="h-leg-label">{l.label}</span>
                  <span className="h-leg-val">{l.val}</span>
                </div>
              ))}
            </div>
          </div>

          {/* Pipeline bars */}
          <div className="h-pipeline-card">
            <h3 className="h-pipeline-title">Implementation Pipeline</h3>
            <div className="h-pipeline-bars">
              {[
                { label: 'Uploaded by Auditors',      val: dashboardStats.uploaded,   color: '#1976d2' },
                { label: 'Submitted by Departments',  val: dashboardStats.submitted,  color: '#8b5cf6' },
                { label: 'Validated by Auditors',     val: dashboardStats.validated,  color: '#f59e0b' },
                { label: 'Completed',                 val: dashboardStats.completed,  color: '#10b981' },
                { label: 'Overdue',                   val: dashboardStats.overdue,    color: '#ef4444' },
              ].map(stage => {
                const p = pct(stage.val, dashboardStats.totalRecommendations);
                return (
                  <div key={stage.label} className="h-pipe-row">
                    <div className="h-pipe-meta">
                      <span className="h-pipe-label">{stage.label}</span>
                      <span className="h-pipe-nums">
                        <span style={{ color: stage.color, fontWeight: 700 }}>{stage.val}</span>
                        <span className="h-pipe-pct"> — {p}%</span>
                      </span>
                    </div>
                    <div className="h-pipe-track">
                      <div className="h-pipe-fill" style={{ width: `${p}%`, background: stage.color }}/>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

        </div>
      </section>
    );
  };

  return (
    <div className="home-container-with-sidebar">
      {/* Sidebar */}
      <aside className={`home-sidebar${sidebarHidden ? ' hidden' : ''}`}>
        <div className="sidebar-header">
          <div className="sidebar-logo">
            <img src="/Logo.jpeg" alt="RRA" style={{ width: '36px', height: '36px', borderRadius: '50%', objectFit: 'cover' }} />
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.95rem', color: 'var(--color-text)' }}>ARTS</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-muted)' }}>Internal Audit</div>
            </div>
          </div>
          <button className="sidebar-toggle" onClick={() => setSidebarHidden(true)} title="Hide sidebar">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"><path d="M15 18l-6-6 6-6"/></svg>
          </button>
        </div>

        <nav className="sidebar-nav">
          <button className="nav-item active" onClick={() => navigate('/home')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/>
            </svg>
            <span className="nav-label">Homepage</span>
          </button>
          <button className="nav-item" onClick={() => navigate('/dashboard')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/>
            </svg>
            <span className="nav-label">Dashboard</span>
          </button>
          <button className="nav-item" onClick={() => navigate('/reports')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/>
            </svg>
            <span className="nav-label">Reports</span>
          </button>
          {userRole && canUploadRecommendations(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit-entry')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="12" y1="18" x2="12" y2="12"/><line x1="9" y1="15" x2="15" y2="15"/>
              </svg>
              <span className="nav-label">New Entry</span>
            </button>
          )}
          {userRole && canUploadRecommendations(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit/drafts')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/><polyline points="17 21 17 13 7 13 7 21"/><polyline points="7 3 7 8 15 8"/>
              </svg>
              <span className="nav-label">Saved Drafts</span>
            </button>
          )}
          {userRole && isAuditor(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit/validation')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="20 6 9 17 4 12"/>
              </svg>
              <span className="nav-label">Validation</span>
            </button>
          )}
          {userRole && canUploadRecommendations(userRole) && !isManagementRole(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit/sent-evidence')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>
              </svg>
              <span className="nav-label">Sent Evidence</span>
            </button>
          )}
          {userRole && isManagementRole(userRole) && (
            <button className="nav-item" onClick={() => navigate('/director-review?view=dispatch')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>
              </svg>
              <span className="nav-label">Dispatch</span>
            </button>
          )}
          {userRole && isManagementRole(userRole) && (
            <button className="nav-item" onClick={() => navigate('/director-review')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><rect x="8" y="2" width="8" height="4" rx="1"/><line x1="9" y1="12" x2="15" y2="12"/><line x1="9" y1="16" x2="13" y2="16"/>
              </svg>
              <span className="nav-label">Validate &amp; Review</span>
            </button>
          )}
          {userRole && canRequestMeetings(userRole) && (
            <button className="nav-item" onClick={() => navigate('/meeting-requests')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/><circle cx="12" cy="16" r="1"/>
              </svg>
              <span className="nav-label">Meeting Requests</span>
            </button>
          )}
          {userRole && !canRequestMeetings(userRole) && (
            <button className="nav-item" onClick={() => navigate('/meeting-inbox')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="22 12 16 12 14 15 10 15 8 12 2 12"/><path d="M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"/>
              </svg>
              <span className="nav-label">Meeting Inbox</span>
            </button>
          )}
          {userRole && canSubmitDepartmentEvidence(userRole) && (
            <button className="nav-item" onClick={() => navigate('/department/evidence')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/>
              </svg>
              <span className="nav-label">Submit Evidence</span>
            </button>
          )}
          {userRole && canSubmitDepartmentEvidence(userRole) && (
            <button className="nav-item" onClick={() => navigate('/department/sent-evidence')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/>
              </svg>
              <span className="nav-label">Sent Evidence</span>
            </button>
          )}
          <div className="nav-divider" />
          {userRole && canAccessAdminFeatures(userRole) && (
            <button className="nav-item" onClick={() => navigate('/user-management')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>
              </svg>
              <span className="nav-label">Users</span>
            </button>
          )}
          {userRole && canAccessAdminFeatures(userRole) && (
            <button className="nav-item" onClick={() => navigate('/backup-management')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/>
              </svg>
              <span className="nav-label">Backup</span>
            </button>
          )}
          <button className="nav-item" onClick={() => navigate('/help')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><line x1="12" y1="17" x2="12.01" y2="17"/>
            </svg>
            <span className="nav-label">Help</span>
          </button>
          <button className="nav-item" onClick={() => navigate('/settings')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="3"/>
              <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/>
            </svg>
            <span className="nav-label">Settings</span>
          </button>
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-user-card" onClick={handleLogout} title="Click to logout">
            <div className="sidebar-user-avatar">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>
              </svg>
            </div>
            <div className="sidebar-user-info">
              <span className="sidebar-user-name">{(userEmail || '').split('@')[0] || 'User'}</span>
              <span className="sidebar-user-role">{(userRole || '').replace(/_/g, ' ')}</span>
            </div>
            <svg className="sidebar-user-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="9 18 15 12 9 6"/>
            </svg>
          </div>
        </div>
      </aside>

      {/* Right content area */}
      <div className={`home-content-wrapper${sidebarHidden ? ' sidebar-hidden' : ''}`}>
        {sidebarHidden && (
          <button className="sidebar-show-btn" onClick={() => setSidebarHidden(false)} title="Show sidebar">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M9 18l6-6-6-6"/>
            </svg>
          </button>
        )}

        <header className="home-header-compact">
          <div className="header-content-compact">
            <div className="header-brand-left">
              <img src="/Logo.jpeg" alt="RRA" className="home-header-logo" onClick={() => navigate('/home')} title="Homepage" />
              <div className="header-title-compact">
                <h1>{getPageTitle()}</h1>
                <p>{getPageSubtitle()}</p>
              </div>
            </div>
            <div className="header-actions-compact">
              <NotificationBell userEmail={userEmail} />
              <button className="home-header-logout-btn logout-orb" onClick={handleLogout} title="Logout" aria-label="Logout">
                <svg className="logout-orb__icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5z" />
                  <path d="M4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z" />
                </svg>
                <span className="logout-orb__label">Logout</span>
              </button>
            </div>
          </div>
        </header>

        <main className="home-main-with-sidebar">
          {error && (
            <div className="error-message">
              {error}
              <button onClick={fetchDashboardStats} className="retry-btn">Retry</button>
            </div>
          )}
          {loading && !error && (
            <div className="loading-message">Loading dashboard statistics...</div>
          )}

          {!loading && (
            <>
              {/* ── Hero Banner with mini chart ── */}
              <div className="h-hero">
                <div className="h-hero-shapes">
                  <div className="h-shape h-shape-1" />
                  <div className="h-shape h-shape-2" />
                  <div className="h-shape h-shape-3" />
                </div>
                <div className="h-hero-layout">
                  {/* Left: role-specific content */}
                  <div className="h-hero-inner">
                    <p className="h-hero-eyebrow">
                      {isDirectorUser ? 'Director — Internal Audit & Integrity'
                        : isAuditor(userRole) ? DEPARTMENT_DISPLAY_NAME
                        : isDeptStaff ? mapDepartmentName(userDepartment) || 'Department Staff'
                        : 'Rwanda Revenue Authority — ARTS'}
                    </p>
                    <h1 className="h-hero-title">
                      {isDirectorUser ? (<>Validate &amp; Dispatch<br />Audit Recommendations</>)
                        : isAuditor(userRole) ? (<>Track &amp; Manage<br />Audit Recommendations</>)
                        : isDeptStaff ? (<>Submit Evidence for<br />Audit Recommendations</>)
                        : (<>Audit Recommendation<br />Tracking System</>)}
                    </h1>
                    <p className="h-hero-desc">
                      {isDirectorUser
                        ? 'Review department evidence, classify implementation statuses, and dispatch recommendations across Rwanda Revenue Authority.'
                        : isAuditor(userRole)
                        ? 'Create recommendations, validate department responses, and track implementation progress across all RRA departments.'
                        : isDeptStaff
                        ? `Upload implementation evidence for recommendations assigned to ${mapDepartmentName(userDepartment) || 'your department'} and monitor compliance status.`
                        : 'Manage users, generate reports, and oversee audit recommendation compliance across all RRA departments.'}
                    </p>
                    <div className="h-hero-btns">
                      {isDirectorUser && (<>
                        <button className="h-btn-primary" onClick={() => navigate('/director-review')}>Validate &amp; Review <span className="h-btn-arrow">→</span></button>
                        <button className="h-btn-outline" onClick={() => navigate('/director-review?view=dispatch')}>Dispatch to Departments</button>
                      </>)}
                      {!isDirectorUser && isAuditor(userRole) && (<>
                        <button className="h-btn-primary" onClick={() => navigate('/audit-entry')}>New Recommendation <span className="h-btn-arrow">→</span></button>
                        <button className="h-btn-outline" onClick={() => navigate('/audit/validation')}>Validate Evidence</button>
                      </>)}
                      {isDeptStaff && (<>
                        <button className="h-btn-primary" onClick={() => navigate('/department/evidence')}>Submit Evidence <span className="h-btn-arrow">→</span></button>
                        <button className="h-btn-outline" onClick={() => navigate('/reports')}>View Reports</button>
                      </>)}
                      {!isDirectorUser && !isAuditor(userRole) && !isDeptStaff && (<>
                        <button className="h-btn-primary" onClick={() => navigate('/audit-entry')}>New Entry <span className="h-btn-arrow">→</span></button>
                        <button className="h-btn-outline" onClick={() => navigate('/reports')}>View Reports</button>
                      </>)}
                    </div>
                  </div>
                </div>
              </div>

              {/* ── Floating Stats Bar ── */}
              <div className="h-statsbar-wrap">
                <div className="h-statsbar">
                  {[
                    { label: 'Total Recs', value: dashboardStats.totalRecommendations, color: 'var(--color-primary)' },
                    { label: 'Completed',  value: dashboardStats.completed,            color: '#10b981' },
                    { label: 'Pending',    value: dashboardStats.pending,              color: '#f59e0b' },
                    { label: 'Overdue',    value: dashboardStats.overdue,              color: '#ef4444' },
                  ].map((s, i) => (
                    <React.Fragment key={s.label}>
                      {i > 0 && <div className="h-stat-div" />}
                      <div className="h-stat-item">
                        <span className="h-stat-val" style={{ color: s.color }}>{s.value}</span>
                        <span className="h-stat-lbl">{s.label}</span>
                      </div>
                    </React.Fragment>
                  ))}
                  <button className="h-stats-btn" onClick={() => navigate('/reports')}>View Full Report →</button>
                </div>
              </div>

              {/* ── About ARTS ── */}
              <section className="h-section h-about-section">
                <div className="h-eyebrow"><ChevronIcon /> ABOUT ARTS</div>
                <h2 className="h-section-title">Built for Internal Audit Compliance</h2>
                <div className="h-about-grid">
                  {[
                    { iconType: 'plus',     color: '#1976d2', bg: 'rgba(25,118,210,0.1)',  title: 'Create & Track',    desc: 'Auditors create detailed recommendations with activities, findings, and responsible teams — all tracked from a single platform.' },
                    { iconType: 'upload',   color: '#10b981', bg: 'rgba(16,185,129,0.1)',  title: 'Submit Evidence',   desc: 'Departments upload implementation evidence directly, creating a verifiable audit trail for every recommendation.' },
                    { iconType: 'chart',    color: '#f59e0b', bg: 'rgba(245,158,11,0.1)',  title: 'Analyse & Report',  desc: 'Real-time dashboards show completion rates, overdue items, and compliance status across all RRA departments.' },
                    { iconType: 'shield',   color: '#8b5cf6', bg: 'rgba(139,92,246,0.1)',  title: 'Ensure Compliance', desc: 'Automated tracking of deadlines and escalation paths keeps every recommendation moving toward full implementation.' },
                  ].map(card => (
                    <div key={card.title} className="h-about-card">
                      <div className="h-about-icon" style={{ background: card.bg }}>
                        {renderIcon(card.iconType, card.color)}
                      </div>
                      <h3 className="h-about-title">{card.title}</h3>
                      <p className="h-about-desc">{card.desc}</p>
                    </div>
                  ))}
                </div>
              </section>

              {/* ── Quick Actions ── */}
              <section className="h-section">
                <div className="h-eyebrow"><ChevronIcon /> QUICK ACTIONS</div>
                <h2 className="h-section-title">What would you like to do?</h2>
                <div className="h-actions-row">
                  {getActionCards().map((card, idx) => (
                    <button key={idx} className="h-action-card" onClick={card.onClick}>
                      <div className="h-action-icon-wrap">{renderIcon(card.iconType, '#fff')}</div>
                      <span className="h-action-lbl">{card.label}</span>
                      <span className="h-action-sub">{card.sub}</span>
                    </button>
                  ))}
                </div>
              </section>

              {/* ── KPI Feature Cards ── */}
              <section className="h-section h-featured-section">
                <div className="h-eyebrow"><ChevronIcon /> PERFORMANCE</div>
                <h2 className="h-section-title">Implementation Overview</h2>
                <div className="h-featured-grid">
                  {[
                    { label: 'Total Recommendations', value: dashboardStats.totalRecommendations, sub: 'All audit recommendations tracked',   color: '#1976d2', bg: 'linear-gradient(135deg,#1565c0,#1976d2)', iconType: 'chart'   },
                    { label: 'Completed',              value: dashboardStats.completed,            sub: `${pct(dashboardStats.completed, dashboardStats.totalRecommendations)}% completion rate`, color: '#10b981', bg: 'linear-gradient(135deg,#059669,#10b981)', iconType: 'check'   },
                    { label: 'Pending Review',         value: dashboardStats.pending,              sub: 'Awaiting implementation',             color: '#f59e0b', bg: 'linear-gradient(135deg,#d97706,#f59e0b)', iconType: 'clock'   },
                    { label: 'Overdue',                value: dashboardStats.overdue,              sub: 'Past implementation deadline',        color: '#ef4444', bg: 'linear-gradient(135deg,#dc2626,#ef4444)', iconType: 'warning' },
                  ].map(card => (
                    <div key={card.label} className="h-feat-card">
                      <div className="h-feat-top" style={{ background: card.bg }}>
                        <div className="h-feat-icon">{renderIcon(card.iconType, '#fff')}</div>
                        <div className="h-feat-val">{card.value}</div>
                      </div>
                      <div className="h-feat-body">
                        <h3 className="h-feat-title">{card.label}</h3>
                        <p className="h-feat-sub">{card.sub}</p>
                        <button className="h-feat-btn" onClick={() => navigate('/reports')}>
                          View Details →
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              </section>

              {/* ── Completion Analytics ── */}
              <AnalyticsChart />

              {/* ── Workflow Progress ── */}
              <section className="h-section">
                <div className="h-eyebrow"><ChevronIcon /> WORKFLOW</div>
                <h2 className="h-section-title">Implementation Progress</h2>
                <div className="h-workflow-grid">
                  {activityStatus.map((activity, index) => {
                    const percentage = activity.total > 0 ? Math.round((activity.count / activity.total) * 100) : 0;
                    return (
                      <div key={index} className="h-workflow-card">
                        <div className="h-wf-icon" style={{ background: `color-mix(in srgb, ${activity.color} 12%, var(--color-surface))` }}>
                          {renderIcon(activity.iconType, activity.color)}
                        </div>
                        <div className="h-wf-content">
                          <div className="h-wf-label">{activity.label}</div>
                          <div className="h-wf-count">
                            <span style={{ color: activity.color, fontWeight: 700 }}>{activity.count}</span>
                            <span className="h-wf-total"> / {activity.total}</span>
                          </div>
                          <div className="h-wf-bar">
                            <div className="h-wf-fill" style={{ width: `${percentage}%`, background: activity.color }} />
                          </div>
                          <div className="h-wf-pct" style={{ color: activity.color }}>{percentage}%</div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </section>
            </>
          )}
        </main>

        <footer className="home-footer-compact">
          <p>&copy; 2026 Rwanda Revenue Authority — {DEPARTMENT_DISPLAY_NAME}</p>
        </footer>
      </div>
    </div>
  );
};

export default Home;
