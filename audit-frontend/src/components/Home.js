import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardService } from '../services/api';
import NotificationBell from './NotificationBell';
import { isSystemAdministrator, isManagementRole, getDirectorTitle, getUserRole, getUserDepartment, canCreateRecommendation, canAccessAdminFeatures, canSubmitDepartmentEvidence, canUploadRecommendations, isAuditor, logout } from '../utils/roleUtils';
import './Home.css';

const Home = () => {
  const navigate = useNavigate();
  const [selectedDepartment, setSelectedDepartment] = useState('');
  const [dashboardStats, setDashboardStats] = useState({
    totalRecommendations: 0,
    pending: 0,
    inProgress: 0,
    completed: 0,
    overdue: 0,
    uploaded: 0,
    submitted: 0,
    validated: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [userEmail, setUserEmail] = useState('');
  const [userRole, setUserRole] = useState(null);
  const [userDepartment, setUserDepartment] = useState('');

  useEffect(() => {
    // Get user email, role, and department from localStorage
    const email = localStorage.getItem('userEmail');
    const role = getUserRole();
    const department = getUserDepartment();
    setUserEmail(email || '');
    setUserRole(role);
    setUserDepartment(department || '');

    // Only departmental staff are scoped to their own department on the dashboard.
    // Auditors, directors and QMS leaders see the full (track-scoped) picture.
    if (role && canSubmitDepartmentEvidence(role) && department) {
      setSelectedDepartment(department);
    }
  }, []);

  const departments = [
    '',
    'Commissioner General Office (CG Office)',
    'Domestic Taxes Department (DTD)',
    'Customs Services Department (CSD)',
    'Finance Department (FIND)',
    'Information Technology & Digital Transformation Department (ITDTD)',
    'Legal Services and Board Affairs Department (LSBAD)',
    'Strategy and Risk Analysis Department (SRAD)',
    'Internal audit and Integrity Department (IAID)',
    'Administration and Logistics Division (ALD)',
    'Human Resource (HR)',
    'Strategic Intelligence and Investigation Division (SIID)',
    'Taxpayer Service and Communication Division (TPS)',
    'Taxpayer Audit Division (TAD)',
    'Provincial and Decentralized Revenue Division (PDRD)',
    'Debt Management Division (DMD)',
    'Registration, filing and Payment Division (RFPD)',
    'Tax Control and Operational Support Division (TCOSD)',
    'Customs Operations Divisions (COD)',
    'Customs Operations Support Division (COSD)',
    'Single Project Implementation Unit (SPIU)',
    'Compliance Risk Analysis and Data Analytics Division (CRADAD)',
    'Planning, Research and Statistics Division (PRSD)',
    'Revenue Accounting Division (RAD)',
  ];

  useEffect(() => {
    fetchDashboardStats();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedDepartment]);

  const fetchDashboardStats = async () => {
    try {
      setLoading(true);
      setError('');
      const stats = await dashboardService.getDashboardStats(selectedDepartment || null);
      setDashboardStats(stats);
    } catch (err) {
      setError(err.message || 'Failed to load dashboard statistics');
      console.error('Error fetching dashboard stats:', err);
    } finally {
      setLoading(false);
    }
  };

  const [sidebarHidden, setSidebarHidden] = React.useState(true);

  const handleLogout = () => {
    logout(navigate);
  };

  const activityStatus = [
    { label: 'Recommendations Uploaded', count: dashboardStats.uploaded, total: dashboardStats.totalRecommendations, color: 'var(--success)', iconType: 'upload' },
    { label: 'Submissions by Departments', count: dashboardStats.submitted, total: dashboardStats.totalRecommendations, color: 'var(--color-primary)', iconType: 'building' },
    { label: 'Validated by Auditors', count: dashboardStats.validated, total: dashboardStats.totalRecommendations, color: 'var(--warning)', iconType: 'check' },
  ];

  const statusCards = [
    { label: 'Total Recommendations', value: dashboardStats.totalRecommendations, color: 'var(--color-primary)', iconType: 'chart' },
    { label: 'Pending', value: dashboardStats.pending, color: 'var(--warning)', iconType: 'clock' },
    { label: 'Completed', value: dashboardStats.completed, color: 'var(--success)', iconType: 'check' },
    { label: 'Overdue', value: dashboardStats.overdue, color: 'var(--danger)', iconType: 'warning' },
  ];

  const renderIcon = (iconType, color = 'currentColor') => {
    const iconProps = { width: '32', height: '32', viewBox: '0 0 24 24', fill: 'none', stroke: color, strokeWidth: '2', strokeLinecap: 'round', strokeLinejoin: 'round' };

    switch(iconType) {
      case 'chart':
        return <svg {...iconProps}><line x1="18" y1="20" x2="18" y2="10"></line><line x1="12" y1="20" x2="12" y2="4"></line><line x1="6" y1="20" x2="6" y2="14"></line></svg>;
      case 'clock':
        return <svg {...iconProps}><circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline></svg>;
      case 'refresh':
        return <svg {...iconProps}><polyline points="23 4 23 10 17 10"></polyline><polyline points="1 20 1 14 7 14"></polyline><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path></svg>;
      case 'check':
        return <svg {...iconProps}><polyline points="20 6 9 17 4 12"></polyline></svg>;
      case 'warning':
        return <svg {...iconProps}><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path><line x1="12" y1="9" x2="12" y2="13"></line><line x1="12" y1="17" x2="12.01" y2="17"></line></svg>;
      case 'upload':
        return <svg {...iconProps}><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="17 8 12 3 7 8"></polyline><line x1="12" y1="3" x2="12" y2="15"></line></svg>;
      case 'building':
        return <svg {...iconProps}><rect x="4" y="2" width="16" height="20" rx="2" ry="2"></rect><line x1="9" y1="22" x2="9" y2="12"></line><line x1="15" y1="22" x2="15" y2="12"></line><line x1="4" y1="12" x2="20" y2="12"></line><line x1="4" y1="6" x2="20" y2="6"></line><line x1="4" y1="18" x2="20" y2="18"></line></svg>;
      default:
        return null;
    }
  };

  // Auditors (admin-capable, non-departmental) get the system-wide hero, not the per-department one.
  const isAdmin = userRole && canAccessAdminFeatures(userRole) && !canSubmitDepartmentEvidence(userRole);
  const isDirectorUser = userRole && isManagementRole(userRole);
  const directorTitle = userRole ? getDirectorTitle(userRole) : '';

  // Determine compact header title and subtitle based on role
  const getPageTitle = () => {
    if (isDirectorUser) return directorTitle;
    if (userRole && canSubmitDepartmentEvidence(userRole)) return 'Department Homepage';
    return 'Homepage';
  };

  const getPageSubtitle = () => {
    if (isDirectorUser) return 'Audit Recommendation Validation';
    if (userRole && canSubmitDepartmentEvidence(userRole)) return `Rwanda Revenue Authority${userDepartment ? ` — ${userDepartment}` : ''}`;
    return 'Rwanda Revenue Authority — Internal Audit and Integrity Department';
  };

  return (
    <div className="home-container-with-sidebar">
      {/* Sidebar */}
      <aside className={`home-sidebar${sidebarHidden ? ' hidden' : ''}`}>
        <div className="sidebar-header">
          <div className="sidebar-logo">
            <img
              src="/Logo.jpeg"
              alt="RRA"
              style={{ width: '36px', height: '36px', borderRadius: '50%', objectFit: 'cover' }}
            />
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.95rem', color: 'var(--color-text)' }}>ARTS</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--color-text-muted)' }}>Internal Audit</div>
            </div>
          </div>
          <button className="sidebar-toggle" onClick={() => setSidebarHidden(true)} title="Hide sidebar">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M15 18l-6-6 6-6"></path>
            </svg>
          </button>
        </div>

        <nav className="sidebar-nav">
          {/* Dashboard */}
          <button className="nav-item active" onClick={() => navigate('/home')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="3" y="3" width="7" height="7"></rect>
              <rect x="14" y="3" width="7" height="7"></rect>
              <rect x="14" y="14" width="7" height="7"></rect>
              <rect x="3" y="14" width="7" height="7"></rect>
            </svg>
            <span className="nav-label">Homepage</span>
          </button>

          {/* Reports */}
          <button className="nav-item" onClick={() => navigate('/reports')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <line x1="18" y1="20" x2="18" y2="10"></line>
              <line x1="12" y1="20" x2="12" y2="4"></line>
              <line x1="6" y1="20" x2="6" y2="14"></line>
            </svg>
            <span className="nav-label">Reports</span>
          </button>

          {/* New Entry - auditors only (canUploadRecommendations) */}
          {userRole && canUploadRecommendations(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit-entry')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
                <line x1="12" y1="18" x2="12" y2="12"></line>
                <line x1="9" y1="15" x2="15" y2="15"></line>
              </svg>
              <span className="nav-label">New Entry</span>
            </button>
          )}

          {/* Drafts - auditors only */}
          {userRole && canUploadRecommendations(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit/drafts')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"></path>
                <polyline points="17 21 17 13 7 13 7 21"></polyline>
                <polyline points="7 3 7 8 15 8"></polyline>
              </svg>
              <span className="nav-label">Saved Drafts</span>
            </button>
          )}

          {/* Validation Queue - isAuditor only */}
          {userRole && isAuditor(userRole) && (
            <button className="nav-item" onClick={() => navigate('/audit/validation')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="20 6 9 17 4 12"></polyline>
              </svg>
              <span className="nav-label">Validation</span>
            </button>
          )}

          {/* Dispatch to Departments - directors / QMS leader only (isManagementRole) */}
          {userRole && isManagementRole(userRole) && (
            <button className="nav-item" onClick={() => navigate('/director-review?view=dispatch')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="22" y1="2" x2="11" y2="13"></line>
                <polygon points="22 2 15 22 11 13 2 9 22 2"></polygon>
              </svg>
              <span className="nav-label">Dispatch</span>
            </button>
          )}

          {/* Director Review / Validation - directors only (isManagementRole) */}
          {userRole && isManagementRole(userRole) && (
            <button className="nav-item" onClick={() => navigate('/director-review')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"></path>
                <rect x="8" y="2" width="8" height="4" rx="1" ry="1"></rect>
                <line x1="9" y1="12" x2="15" y2="12"></line>
                <line x1="9" y1="16" x2="13" y2="16"></line>
              </svg>
              <span className="nav-label">Validate &amp; Review</span>
            </button>
          )}

          {/* Submit Evidence - dept staff only (canSubmitDepartmentEvidence) */}
          {userRole && canSubmitDepartmentEvidence(userRole) && (
            <button className="nav-item" onClick={() => navigate('/department/evidence')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                <polyline points="17 8 12 3 7 8"></polyline>
                <line x1="12" y1="3" x2="12" y2="15"></line>
              </svg>
              <span className="nav-label">Submit Evidence</span>
            </button>
          )}

          <div className="nav-divider" />

          {/* Users - admin features */}
          {userRole && canAccessAdminFeatures(userRole) && (
            <button className="nav-item" onClick={() => navigate('/user-management')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path>
                <circle cx="9" cy="7" r="4"></circle>
                <path d="M23 21v-2a4 4 0 0 0-3-3.87"></path>
                <path d="M16 3.13a4 4 0 0 1 0 7.75"></path>
              </svg>
              <span className="nav-label">Users</span>
            </button>
          )}

          {/* Backup - admin features */}
          {userRole && canAccessAdminFeatures(userRole) && (
            <button className="nav-item" onClick={() => navigate('/backup-management')}>
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <ellipse cx="12" cy="5" rx="9" ry="3"></ellipse>
                <path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"></path>
                <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"></path>
              </svg>
              <span className="nav-label">Backup</span>
            </button>
          )}

          {/* Help */}
          <button className="nav-item" onClick={() => navigate('/help')}>
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="10"></circle>
              <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
              <line x1="12" y1="17" x2="12.01" y2="17"></line>
            </svg>
            <span className="nav-label">Help</span>
          </button>
        </nav>

        {/* User profile card at bottom */}
        <div className="sidebar-footer">
          <div className="sidebar-user-card" onClick={handleLogout} title="Click to logout">
            <div className="sidebar-user-avatar">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
                <circle cx="12" cy="7" r="4"></circle>
              </svg>
            </div>
            <div className="sidebar-user-info">
              <span className="sidebar-user-name">{(userEmail || '').split('@')[0] || 'User'}</span>
              <span className="sidebar-user-role">{(userRole || '').replace(/_/g, ' ')}</span>
            </div>
            <svg className="sidebar-user-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="9 18 15 12 9 6"></polyline>
            </svg>
          </div>
        </div>
      </aside>

      {/* Right content area */}
      <div className={`home-content-wrapper${sidebarHidden ? ' sidebar-hidden' : ''}`}>
        {sidebarHidden && (
          <button className="sidebar-show-btn" onClick={() => setSidebarHidden(false)} title="Show sidebar">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M9 18l6-6-6-6"></path>
            </svg>
          </button>
        )}
        {/* Compact header */}
        <header className="home-header-compact">
          <div className="header-content-compact">
            <div className="header-brand-left">
              <img
                src="/Logo.jpeg"
                alt="RRA"
                className="home-header-logo"
                onClick={() => navigate('/home')}
                title="Homepage"
              />
              <div className="header-title-compact">
                <h1>{getPageTitle()}</h1>
                <p>{getPageSubtitle()}</p>
              </div>
            </div>
            <div className="header-actions-compact">
              <NotificationBell userEmail={userEmail} />
              <button className="home-header-logout-btn" onClick={handleLogout} title="Logout">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
                  <polyline points="16 17 21 12 16 7"></polyline>
                  <line x1="21" y1="12" x2="9" y2="12"></line>
                </svg>
                Logout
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

          {/* ── Director / Management view ── */}
          {!loading && isDirectorUser && (
            <>
              {/* Director Hero — title above the grid, stats left / chart right aligned */}
              <div className="hero-title-section" style={{ padding: '1.5rem 2rem 0' }}>
                <h1 className="hero-main-title">DIRECTOR DASHBOARD</h1>
                <p className="hero-subtitle">Audit Recommendation Validation</p>
                <p className="hero-description">
                  As <strong>{directorTitle}</strong>, you validate implementation status and classify
                  recommendations as <em>Fully Implemented, Partially Implemented, Not Applicable,</em> or
                  <em> Beyond RRA Management Control</em>.
                </p>
              </div>

              <section className="hero-section" style={{ paddingTop: '1rem' }}>
                {/* Left: stat cards + action buttons — starts at same level as chart */}
                <div className="hero-content-left">
                  <div className="hero-stats-grid">
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--color-primary) 8%, var(--color-surface))' }}>
                        {renderIcon('chart', 'var(--color-primary)')}
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value">{dashboardStats.totalRecommendations}</div>
                        <div className="hero-stat-label">Total Recommendations</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--warning) 8%, var(--color-surface))' }}>
                        {renderIcon('clock', 'var(--warning)')}
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--warning)' }}>{dashboardStats.pending}</div>
                        <div className="hero-stat-label">Pending Review</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--success) 8%, var(--color-surface))' }}>
                        {renderIcon('check', 'var(--success)')}
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--success)' }}>{dashboardStats.completed}</div>
                        <div className="hero-stat-label">Validated</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--danger) 8%, var(--color-surface))' }}>
                        {renderIcon('warning', 'var(--danger)')}
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--danger)' }}>{dashboardStats.overdue}</div>
                        <div className="hero-stat-label">Overdue</div>
                      </div>
                    </div>
                  </div>

                  <button className="hero-cta-button" onClick={() => navigate('/director-review?view=dispatch')}>
                    <span>Dispatch Recommendations to Departments</span>
                    <span className="cta-arrow">→</span>
                  </button>
                  <button
                    className="hero-cta-button"
                    style={{ marginTop: '0.5rem', background: 'var(--neutral-status)' }}
                    onClick={() => navigate('/director-review')}
                  >
                    <span>Review &amp; Validate Recommendations</span>
                    <span className="cta-arrow">→</span>
                  </button>
                </div>

                {/* Right: chart aligned with the stat cards */}
                <div className="hero-visual-right">
                  <div className="dashboard-screen">
                    <div className="screen-header">
                      <div className="screen-dots"><span></span><span></span><span></span></div>
                      <div className="screen-title">Director Validation</div>
                    </div>
                    <div className="screen-content">
                      <div className="visual-pie-chart-wrapper">
                        <svg className="visual-pie-svg" viewBox="0 0 200 200">
                          <circle cx="100" cy="100" r="80" fill="none" stroke="var(--color-border)" strokeWidth="20" />
                          {dashboardStats.totalRecommendations > 0 && (
                            <circle cx="100" cy="100" r="80" fill="none" stroke="var(--success)" strokeWidth="20"
                              strokeDasharray={`${(dashboardStats.completed / dashboardStats.totalRecommendations) * 502.4} 502.4`}
                              strokeDashoffset="125.6" transform="rotate(-90 100 100)" className="pie-segment" />
                          )}
                        </svg>
                        <div className="pie-center">
                          <div className="pie-percentage">
                            {dashboardStats.totalRecommendations > 0
                              ? Math.round((dashboardStats.completed / dashboardStats.totalRecommendations) * 100)
                              : 0}%
                          </div>
                          <div className="pie-label">Validated</div>
                        </div>
                      </div>
                      <div className="visual-bar-chart">
                        {(() => {
                          const bars = [
                            { value: dashboardStats.pending   || 0, color: 'var(--warning)' },
                            { value: dashboardStats.completed || 0, color: 'var(--success)' },
                            { value: dashboardStats.overdue   || 0, color: 'var(--danger)'  },
                          ];
                          const maxBar = Math.max(...bars.map(b => b.value), 1);
                          return bars.map((bar, i) => (
                            <div key={i} className="visual-bar" style={{ height: `${Math.round((bar.value / maxBar) * 100)}%`, backgroundColor: bar.color }}>
                              <span className="bar-value">{bar.value}</span>
                            </div>
                          ));
                        })()}
                      </div>
                    </div>
                  </div>
                </div>
              </section>

              {/* About Section — same layout as auditor view */}
              <section className="background-section">
                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#eff6ff', color: '#3b82f6' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
                    </svg>
                  </div>
                  <h2>About ARTS</h2>
                  <p>
                    The Audit Recommendation Tracking System (ARTS) is a web-based platform designed to
                    streamline and enhance the efficiency of the follow-up process for audit recommendations
                    within the Rwanda Revenue Authority (RRA). The system automates the tracking, submission,
                    and validation of audit recommendations from various sources, ensuring timely implementation
                    and improved accountability.
                  </p>
                </div>

                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#ecfdf5', color: '#10b981' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
                    </svg>
                  </div>
                  <h2>Internal Audit Unit</h2>
                  <p>
                    The Internal Audit and Integrity Department of RRA plays an essential role in ensuring
                    the implementation of audit recommendations. The department conducts internal audits,
                    coordinates with external auditors (including the Office of the Auditor General - OAG),
                    and oversees the Quality Management System (QMS) audit processes. The Internal Audit Unit
                    is responsible for monitoring compliance, identifying risks, and ensuring that audit
                    recommendations are properly implemented across all RRA departments and divisions.
                  </p>
                </div>

                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#fff7ed', color: '#f97316' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
                    </svg>
                  </div>
                  <h2>Quality Management System (QMS)</h2>
                  <p>
                    The Quality Management System team works alongside the Internal Audit Unit to ensure
                    quality standards are maintained throughout RRA operations. QMS conducts both internal
                    and external audits, generating recommendations that are tracked through ARTS. The system
                    supports QMS internal and external audit recommendations, ensuring that quality
                    improvements are systematically implemented and monitored.
                  </p>
                </div>
              </section>

              {/* Validation Status Legend */}
              <section className="quick-actions-section">
                <h3 className="quick-actions-title">Validation Status Guide</h3>
                <div className="quick-actions-grid">
                  {[
                    { label: 'Fully Implemented', desc: 'All corrective actions have been completed and evidence confirmed.', color: 'var(--success)', icon: 'check' },
                    { label: 'Partially Implemented', desc: 'Some corrective actions completed but further work remains.', color: 'var(--warning)', icon: 'refresh' },
                    { label: 'Not Applicable', desc: 'The recommendation no longer applies to current operations.', color: 'var(--brand-400)', icon: 'building' },
                    { label: 'Beyond RRA Management Control', desc: 'Implementation is outside the authority of RRA management.', color: 'var(--danger)', icon: 'warning' },
                  ].map((item, i) => (
                    <div key={i} className="quick-action-card" style={{ cursor: 'default' }}>
                      <div className="quick-action-icon" style={{ background: `color-mix(in srgb, ${item.color} 12%, var(--color-surface))` }}>
                        {renderIcon(item.icon, item.color)}
                      </div>
                      <div className="quick-action-content">
                        <h4 style={{ color: item.color }}>{item.label}</h4>
                        <p>{item.desc}</p>
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            </>
          )}

          {/* ── Default view (admin, auditor, dept staff) ── */}
          {!loading && !isDirectorUser && (
            <>
              {/* Hero — title above the grid, stats left / chart right aligned */}
              <div className="hero-title-section" style={{ padding: '1.5rem 2rem 0' }}>
                <h1 className="hero-main-title">
                  {isAdmin ? 'AUDIT RECOMMENDATION' : isAuditor(userRole) ? 'AUDITOR DASHBOARD' : 'DEPARTMENT DASHBOARD'}
                </h1>
                <p className="hero-subtitle">
                  {isAdmin ? 'Tracking System (ARTS)' : isAuditor(userRole) ? 'Recommendation Tracking System' : 'Audit Recommendation Tracking'}
                </p>
                {!isAdmin && isAuditor(userRole) && (
                  <p className="hero-description">
                    Validate department evidence, manage audit findings, and track implementation across all recommendations.
                  </p>
                )}
                {!isAdmin && !isAuditor(userRole) && (
                  <p className="hero-description">
                    Track and manage audit recommendations for <strong>{userDepartment || 'your department'}</strong>.
                    Monitor implementation status and ensure timely compliance.
                  </p>
                )}
                {isAdmin && (
                  <p className="hero-description">
                    Comprehensive platform for tracking and managing audit recommendations across all RRA departments.
                  </p>
                )}
              </div>

              <section className="hero-section" style={{ paddingTop: '1rem' }}>
                {/* Left: stat cards + action buttons — starts at same level as chart */}
                <div className="hero-content-left">
                  <div className="hero-stats-grid">
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--color-primary) 8%, var(--color-surface))' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--color-primary)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <line x1="18" y1="20" x2="18" y2="10"></line><line x1="12" y1="20" x2="12" y2="4"></line><line x1="6" y1="20" x2="6" y2="14"></line>
                        </svg>
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value">{dashboardStats.totalRecommendations}</div>
                        <div className="hero-stat-label">Total Recommendations</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--success) 8%, var(--color-surface))' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--success)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <polyline points="20 6 9 17 4 12"></polyline>
                        </svg>
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--success)' }}>{dashboardStats.completed}</div>
                        <div className="hero-stat-label">Completed</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--warning) 8%, var(--color-surface))' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--warning)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <circle cx="12" cy="12" r="10"></circle><polyline points="12 6 12 12 16 14"></polyline>
                        </svg>
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--warning)' }}>{dashboardStats.pending}</div>
                        <div className="hero-stat-label">Pending</div>
                      </div>
                    </div>
                    <div className="hero-stat-card">
                      <div className="hero-stat-icon" style={{ backgroundColor: 'color-mix(in srgb, var(--danger) 8%, var(--color-surface))' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--danger)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path>
                          <line x1="12" y1="9" x2="12" y2="13"></line><line x1="12" y1="17" x2="12.01" y2="17"></line>
                        </svg>
                      </div>
                      <div className="hero-stat-content">
                        <div className="hero-stat-value" style={{ color: 'var(--danger)' }}>{dashboardStats.overdue}</div>
                        <div className="hero-stat-label">Overdue</div>
                      </div>
                    </div>
                  </div>

                  {userRole && isAuditor(userRole) && (
                    <button className="hero-cta-button" onClick={() => navigate('/audit/validation')}>
                      <span>Validate Department Responses</span>
                      <span className="cta-arrow">→</span>
                    </button>
                  )}
                  {userRole && canCreateRecommendation(userRole) && (
                    <button
                      className="hero-cta-button"
                      style={userRole && isAuditor(userRole) ? { marginTop: '0.5rem' } : undefined}
                      onClick={() => navigate('/audit-entry')}
                    >
                      <span>Create New Recommendation</span>
                      <span className="cta-arrow">→</span>
                    </button>
                  )}
                  {userRole && canUploadRecommendations(userRole) && (
                    <button
                      type="button"
                      className="hero-cta-button"
                      style={{ marginTop: '0.5rem', background: 'var(--neutral-status)' }}
                      onClick={() => navigate('/audit/drafts')}
                    >
                      <span>Saved drafts</span>
                      <span className="cta-arrow">→</span>
                    </button>
                  )}
                </div>

                {/* Right: chart aligned with the stat cards */}
                <div className="hero-visual-right">
                  <div className="dashboard-screen">
                    <div className="screen-header">
                      <div className="screen-dots"><span></span><span></span><span></span></div>
                      <div className="screen-title">Audit Overview</div>
                    </div>
                    <div className="screen-content">
                      <div className="visual-pie-chart-wrapper">
                        <svg className="visual-pie-svg" viewBox="0 0 200 200">
                          <circle cx="100" cy="100" r="80" fill="none" stroke="var(--color-border)" strokeWidth="20" />
                          {dashboardStats.totalRecommendations > 0 && (
                            <>
                              <circle cx="100" cy="100" r="80" fill="none" stroke="var(--success)" strokeWidth="20"
                                strokeDasharray={`${(dashboardStats.completed / dashboardStats.totalRecommendations) * 502.4} 502.4`}
                                strokeDashoffset="125.6" transform="rotate(-90 100 100)" className="pie-segment" />
                              <circle cx="100" cy="100" r="80" fill="none" stroke="var(--warning)" strokeWidth="20"
                                strokeDasharray={`${(dashboardStats.pending / dashboardStats.totalRecommendations) * 502.4} 502.4`}
                                strokeDashoffset={`${125.6 - (dashboardStats.completed / dashboardStats.totalRecommendations) * 502.4}`}
                                transform="rotate(-90 100 100)" className="pie-segment" />
                            </>
                          )}
                        </svg>
                        <div className="pie-center">
                          <div className="pie-percentage">
                            {dashboardStats.totalRecommendations > 0
                              ? Math.round((dashboardStats.completed / dashboardStats.totalRecommendations) * 100)
                              : 0}%
                          </div>
                          <div className="pie-label">Complete</div>
                        </div>
                      </div>
                      <div className="visual-bar-chart">
                        {(() => {
                          const bars = [
                            { value: dashboardStats.pending   || 0, color: 'var(--warning)' },
                            { value: dashboardStats.completed || 0, color: 'var(--success)' },
                            { value: dashboardStats.overdue   || 0, color: 'var(--danger)'  },
                          ];
                          const maxBar = Math.max(...bars.map(b => b.value), 1);
                          return bars.map((bar, i) => (
                            <div key={i} className="visual-bar" style={{ height: `${Math.round((bar.value / maxBar) * 100)}%`, backgroundColor: bar.color }}>
                              <span className="bar-value">{bar.value}</span>
                            </div>
                          ));
                        })()}
                      </div>
                    </div>
                  </div>
                </div>
              </section>

              {/* Background Section */}
              <section className="background-section">
                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#eff6ff', color: '#3b82f6' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
                    </svg>
                  </div>
                  <h2>About ARTS</h2>
                  <p>
                    The Audit Recommendation Tracking System (ARTS) is a web-based platform designed to
                    streamline and enhance the efficiency of the follow-up process for audit recommendations
                    within the Rwanda Revenue Authority (RRA). The system automates the tracking, submission,
                    and validation of audit recommendations from various sources, ensuring timely implementation
                    and improved accountability.
                  </p>
                </div>

                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#ecfdf5', color: '#10b981' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
                    </svg>
                  </div>
                  <h2>Internal Audit Unit</h2>
                  <p>
                    The Internal Audit and Integrity Department of RRA plays an essential role in ensuring
                    the implementation of audit recommendations. The department conducts internal audits,
                    coordinates with external auditors (including the Office of the Auditor General - OAG),
                    and oversees the Quality Management System (QMS) audit processes. The Internal Audit Unit
                    is responsible for monitoring compliance, identifying risks, and ensuring that audit
                    recommendations are properly implemented across all RRA departments and divisions.
                  </p>
                </div>

                <div className="section-card">
                  <div className="section-card-icon" style={{ background: '#fff7ed', color: '#f97316' }}>
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
                    </svg>
                  </div>
                  <h2>Quality Management System (QMS)</h2>
                  <p>
                    The Quality Management System team works alongside the Internal Audit Unit to ensure
                    quality standards are maintained throughout RRA operations. QMS conducts both internal
                    and external audits, generating recommendations that are tracked through ARTS. The system
                    supports QMS internal and external audit recommendations, ensuring that quality
                    improvements are systematically implemented and monitored.
                  </p>
                </div>
              </section>

              {/* Quick Actions Section */}
              <section className="quick-actions-section">
                <h3 className="quick-actions-title">Quick Actions</h3>
                <div className="quick-actions-grid">
                  <button className="quick-action-card" onClick={() => navigate('/reports')}>
                    <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                      <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <polyline points="22 6 13.5 15.5 8.5 10.5 2 17"></polyline>
                        <polyline points="16 6 22 6 22 12"></polyline>
                      </svg>
                    </div>
                    <div className="quick-action-content">
                      <h4>View Reports</h4>
                      <p>Generate and export audit reports</p>
                    </div>
                    <div className="quick-action-arrow">→</div>
                  </button>
                  {userRole && canSubmitDepartmentEvidence(userRole) && (
                    <button className="quick-action-card" onClick={() => navigate('/department/evidence')}>
                      <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                          <polyline points="17 8 12 3 7 8"></polyline>
                          <line x1="12" y1="3" x2="12" y2="15"></line>
                        </svg>
                      </div>
                      <div className="quick-action-content">
                        <h4>Submit recommendation evidence</h4>
                        <p>Upload evidence and send to Internal Audit for review</p>
                      </div>
                      <div className="quick-action-arrow">→</div>
                    </button>
                  )}
                  {userRole && isAuditor(userRole) && (
                    <button className="quick-action-card" onClick={() => navigate('/audit/validation')}>
                      <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M9 11l3 3L22 4"></path>
                          <path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"></path>
                        </svg>
                      </div>
                      <div className="quick-action-content">
                        <h4>Validate Department Responses</h4>
                        <p>Review evidence the departments submitted, then send to the director or back</p>
                      </div>
                      <div className="quick-action-arrow">→</div>
                    </button>
                  )}
                  {userRole && canCreateRecommendation(userRole) && (
                    <button className="quick-action-card" onClick={() => navigate('/audit-entry')}>
                      <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <line x1="12" y1="5" x2="12" y2="19"></line>
                          <line x1="5" y1="12" x2="19" y2="12"></line>
                        </svg>
                      </div>
                      <div className="quick-action-content">
                        <h4>Create Recommendation</h4>
                        <p>Add a new audit recommendation</p>
                      </div>
                      <div className="quick-action-arrow">→</div>
                    </button>
                  )}
                  {userRole && canUploadRecommendations(userRole) && (
                    <button className="quick-action-card" onClick={() => navigate('/audit/drafts')}>
                      <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                        <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"></path>
                          <polyline points="17 21 17 13 7 13 7 21"></polyline>
                          <polyline points="7 3 7 8 15 8"></polyline>
                        </svg>
                      </div>
                      <div className="quick-action-content">
                        <h4>Saved drafts</h4>
                        <p>Continue recommendations you saved before submitting</p>
                      </div>
                      <div className="quick-action-arrow">→</div>
                    </button>
                  )}
                  <button className="quick-action-card" onClick={() => navigate('/help')}>
                    <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                      <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <circle cx="12" cy="12" r="10"></circle>
                        <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
                        <line x1="12" y1="17" x2="12.01" y2="17"></line>
                      </svg>
                    </div>
                    <div className="quick-action-content">
                      <h4>Help &amp; Support</h4>
                      <p>Get assistance and documentation</p>
                    </div>
                    <div className="quick-action-arrow">→</div>
                  </button>
                  {userRole && canAccessAdminFeatures(userRole) && (
                    <>
                      <button className="quick-action-card" onClick={() => navigate('/user-management')}>
                        <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                            <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path>
                            <circle cx="9" cy="7" r="4"></circle>
                            <path d="M23 21v-2a4 4 0 0 0-3-3.87"></path>
                            <path d="M16 3.13a4 4 0 0 1 0 7.75"></path>
                          </svg>
                        </div>
                        <div className="quick-action-content">
                          <h4>Manage Users</h4>
                          <p>Create and manage user accounts</p>
                        </div>
                        <div className="quick-action-arrow">→</div>
                      </button>
                      <button className="quick-action-card" onClick={() => navigate('/backup-management')}>
                        <div className="quick-action-icon" style={{ background: 'var(--brand-50)' }}>
                          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="var(--brand-700)" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                            <ellipse cx="12" cy="5" rx="9" ry="3"></ellipse>
                            <path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"></path>
                            <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"></path>
                          </svg>
                        </div>
                        <div className="quick-action-content">
                          <h4>Backup Management</h4>
                          <p>Create and restore backups</p>
                        </div>
                        <div className="quick-action-arrow">→</div>
                      </button>
                    </>
                  )}
                </div>
              </section>

              {/* Dashboard Section */}
              <section className="dashboard-section">
                <div className="dashboard-header-with-filter">
                  <h2 className="section-title">Performance Overview</h2>
                  {userRole && isSystemAdministrator(userRole) && (
                    <div className="department-filter">
                      <label htmlFor="departmentFilter">Filter by Department:</label>
                      <select
                        id="departmentFilter"
                        value={selectedDepartment}
                        onChange={(e) => setSelectedDepartment(e.target.value)}
                        className="department-select"
                      >
                        {departments.map((dept) => (
                          <option key={dept} value={dept}>
                            {dept || 'All Departments'}
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                  {userRole && !isSystemAdministrator(userRole) && userDepartment && (
                    <div className="department-info">
                      <span className="department-badge">Viewing: {userDepartment}</span>
                    </div>
                  )}
                </div>

                {/* Key Performance Indicators */}
                <div className="kpi-section">
                  <div className="kpi-grid">
                    {statusCards.slice(1).map((card, index) => {
                      const percentage = dashboardStats.totalRecommendations > 0
                        ? Math.round((card.value / dashboardStats.totalRecommendations) * 100)
                        : 0;
                      return (
                        <div key={index} className="kpi-card">
                          <div className="kpi-icon-wrapper" style={{ backgroundColor: `color-mix(in srgb, ${card.color} 8%, var(--color-surface))` }}>
                            <span className="kpi-icon">{renderIcon(card.iconType, card.color)}</span>
                          </div>
                          <div className="kpi-content">
                            <div className="kpi-label">{card.label}</div>
                            <div className="kpi-value" style={{ color: card.color }}>
                              {card.value}
                            </div>
                            <div className="kpi-percentage">{percentage}%</div>
                          </div>
                        </div>
                      );
                    })}
                  </div>

                  {/* Overall Performance Card */}
                  <div className="overall-kpi-card">
                    <div className="overall-label">Overall Performance</div>
                    <div className="overall-percentage-container">
                      <div className="overall-percentage-circle">
                        <svg className="donut-chart" viewBox="0 0 120 120">
                          <circle
                            className="donut-ring"
                            cx="60"
                            cy="60"
                            r="50"
                            fill="none"
                            stroke="var(--color-border)"
                            strokeWidth="10"
                          />
                          <circle
                            className="donut-segment"
                            cx="60"
                            cy="60"
                            r="50"
                            fill="none"
                            stroke="var(--success)"
                            strokeWidth="10"
                            strokeDasharray={`${(dashboardStats.completed / dashboardStats.totalRecommendations) * 314} 314`}
                            strokeDashoffset="78.5"
                            transform="rotate(-90 60 60)"
                          />
                        </svg>
                        <div className="overall-percentage-value">
                          {dashboardStats.totalRecommendations > 0
                            ? Math.round((dashboardStats.completed / dashboardStats.totalRecommendations) * 100)
                            : 0}%
                        </div>
                      </div>
                    </div>
                    <div className="overall-total">
                      {dashboardStats.completed} of {dashboardStats.totalRecommendations} Completed
                    </div>
                  </div>
                </div>

                {/* Activity Status with Charts */}
                <div className="activity-status-enhanced">
                  <div className="activity-header-enhanced">
                    <h3 className="activity-title-enhanced">Workflow Progress</h3>
                    <div className="activity-summary-enhanced">
                      Track recommendations through implementation stages
                    </div>
                  </div>
                  <div className="activity-grid-enhanced">
                    {activityStatus.map((activity, index) => {
                      const percentage = activity.total > 0 ? Math.round((activity.count / activity.total) * 100) : 0;
                      return (
                        <div key={index} className="activity-card-modern">
                          <div className="activity-card-top">
                            <div className="activity-icon-modern" style={{ backgroundColor: `color-mix(in srgb, ${activity.color} 12%, var(--color-surface))` }}>
                              {renderIcon(activity.iconType, activity.color)}
                            </div>
                            <div className="activity-content-modern">
                              <div className="activity-label-modern">{activity.label}</div>
                              <div className="activity-count-modern">
                                <span className="activity-count-value" style={{ color: activity.color }}>
                                  {activity.count}
                                </span>
                                <span className="activity-count-total">/ {activity.total}</span>
                              </div>
                            </div>
                          </div>
                          <div className="activity-progress-modern">
                            <div className="progress-bar-modern">
                              <div
                                className="progress-fill-modern"
                                style={{
                                  width: `${percentage}%`,
                                  backgroundColor: activity.color
                                }}
                              />
                            </div>
                            <div className="progress-text-modern">
                              <span className="progress-percentage" style={{ color: activity.color }}>
                                {percentage}%
                              </span>
                            </div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              </section>
            </>
          )}
        </main>

        <footer className="home-footer-compact">
          <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
        </footer>
      </div>
    </div>
  );
};

export default Home;
