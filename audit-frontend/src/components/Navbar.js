import React, { useState, useEffect, useRef } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import {
  getUserRole, getUserEmail, getUserDepartment, isDepartmentalLeader, logout,
  canUploadRecommendations, isAuditor, canAccessSummaryMatrix,
  canAccessAdminFeatures, canAccessUserManagement, canManageExistingUsers, canSubmitDepartmentEvidence,
  getSignupApprovalDelegated, isManagementRole, canRequestMeetings,
} from '../utils/roleUtils';
import { userManagementService } from '../services/api';
import { useDepartmentContext } from '../utils/departmentContext';
import './Home.css';

const Navbar = ({ children, activePage, onReportsFilterClick, pendingCounts = {} }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarHidden, setSidebarHidden] = useState(true);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const userMenuRef = useRef(null);
  const onReportsRoute = location.pathname === '/reports' || location.pathname.startsWith('/reports/action');
  const [reportsOpen, setReportsOpen] = useState(onReportsRoute);
  const [contextDept, , clearContextDept] = useDepartmentContext();

  const goToReports = (status) => {
    if (onReportsFilterClick) onReportsFilterClick(status);
    navigate(`/reports?status=${status}`);
  };

  const userRole = getUserRole();
  const userEmail = getUserEmail();
  const [signupApprovalDelegated, setSignupApprovalDelegated] = useState(getSignupApprovalDelegated());

  const departmentMonitoring = canSubmitDepartmentEvidence(userRole);
  const departmentScoped = departmentMonitoring || isDepartmentalLeader(userRole);
  const directorMonitoring = isManagementRole(userRole);
  const monitoringOn = activePage === 'auditor-monitoring' || activePage === 'department-monitoring' || activePage === 'director-monitoring';
  const monitoringBase = directorMonitoring ? '/director/monitoring' : departmentMonitoring ? '/department/monitoring' : '/audit/monitoring';
  const firstMonitoringView = departmentMonitoring ? 'validation' : 'submission';
  const [monitoringOpen, setMonitoringOpen] = useState(monitoringOn);
  const monitoringView = new URLSearchParams(location.search).get('view');
  const subActive = (view) => (monitoringOn && monitoringView === view ? ' active' : '');

  useEffect(() => {
    if (monitoringOn) setMonitoringOpen(true);
  }, [monitoringOn]);

  useEffect(() => {
    if (onReportsRoute) setReportsOpen(true);
  }, [onReportsRoute]);

  useEffect(() => {
    if (!userEmail || !isAuditor(userRole)) return undefined;

    let activeRequest = true;
    const refreshDelegation = async () => {
      try {
        const currentUser = await userManagementService.getUserByEmail(userEmail);
        if (!activeRequest) return;
        const delegated = currentUser.signupApprovalDelegated === true;
        localStorage.setItem('signupApprovalDelegated', String(delegated));
        setSignupApprovalDelegated(delegated);
        window.dispatchEvent(new CustomEvent('signup-delegation-changed', { detail: delegated }));
      } catch (_) {
        // Keep the last known value during a transient network failure.
      }
    };

    refreshDelegation();
    const intervalId = window.setInterval(refreshDelegation, 15000);
    window.addEventListener('focus', refreshDelegation);
    return () => {
      activeRequest = false;
      window.clearInterval(intervalId);
      window.removeEventListener('focus', refreshDelegation);
    };
  }, [userEmail, userRole]);

  const handleLogout = () => logout(navigate);
  const active = (page) => (activePage === page ? ' active' : '');
  const statusParam = new URLSearchParams(location.search).get('status') || 'ALL';

  const toggleUserMenu = () => setUserMenuOpen((open) => !open);

  const handleUserMenuKeyDown = (e) => {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      toggleUserMenu();
    }
  };

  const handleUserMenuAction = (action) => {
    setUserMenuOpen(false);
    if (action === 'settings') navigate('/settings');
    else if (action === 'logout') handleLogout();
  };

  useEffect(() => {
    if (!userMenuOpen) return undefined;
    const onPointerDown = (e) => {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target)) setUserMenuOpen(false);
    };
    const onKey = (e) => {
      if (e.key === 'Escape') setUserMenuOpen(false);
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKey);
    };
  }, [userMenuOpen]);

  return (
    <div className="home-container-with-sidebar">
      {/* Mobile overlay — closes sidebar when clicked */}
      {!sidebarHidden && (
        <div className="sidebar-overlay" onClick={() => setSidebarHidden(true)} aria-hidden="true" />
      )}

      {/* ── Sidebar ── */}
      <aside className={`home-sidebar${sidebarHidden ? ' hidden' : ''}`}>
        <div className="sidebar-header">
          <div className="sidebar-logo">
            <img
              src="/Logo.jpeg"
              alt="RRA"
              style={{ width: '36px', height: '36px', borderRadius: '50%', objectFit: 'cover' }}
            />
            <div className="sidebar-logo-text">
              <div style={{ fontWeight: 700, fontSize: '0.95rem', color: '#ffffff' }}>ARTS</div>
              <div style={{ fontSize: '0.75rem', color: 'rgba(255,255,255,0.65)' }}>Internal Audit</div>
            </div>
          </div>
          <button
            className="sidebar-toggle"
            onClick={() => setSidebarHidden((hidden) => !hidden)}
            title={sidebarHidden ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-expanded={!sidebarHidden}
            aria-label={sidebarHidden ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M15 18l-6-6 6-6" />
            </svg>
          </button>
        </div>

        <nav className="sidebar-nav">
          {/* Homepage */}
          <button className={`nav-item${active('home')}`} onClick={() => navigate('/home')} title="Homepage">
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="3" y="3" width="7" height="7" /><rect x="14" y="3" width="7" height="7" />
              <rect x="14" y="14" width="7" height="7" /><rect x="3" y="14" width="7" height="7" />
            </svg>
            <span className="nav-label">Homepage</span>
          </button>

          {/* Dashboard */}
          <button className={`nav-item${active('dashboard')}`} onClick={() => navigate('/dashboard')} title="Dashboard">
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/>
            </svg>
            <span className="nav-label">Dashboard</span>
          </button>

          {(isAuditor(userRole) || ['DIRECTOR_IA', 'TEAM_LEADER_QMS'].includes(userRole)) && (
            <button className={`nav-item${active('workflow-activity')}`} onClick={() => navigate('/audit/activity')} title="Workflow Activity">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" />
                <path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" />
              </svg>
              <span className="nav-label">Workflow Activity</span>
            </button>
          )}

          {(canAccessAdminFeatures(userRole) || userRole === 'DIRECTOR_IA') && (
            <>
              <div className="nav-section-label"><span>Administration</span></div>
              {canAccessAdminFeatures(userRole) && (
                <button className={`nav-item${active('department-auditors')}`} onClick={() => navigate('/department-auditors')} title="Department Auditors">
                  <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <circle cx="9" cy="8" r="3" />
                    <path d="M3 20v-1a6 6 0 0 1 12 0v1" />
                    <path d="M16 5.5a3 3 0 0 1 0 5.8M18 14a5 5 0 0 1 3 4.6V20" />
                  </svg>
                  <span className="nav-label">Department Auditors</span>
                </button>
              )}
              {userRole === 'DIRECTOR_IA' && (
                <button className={`nav-item${active('ia-delegations')}`} onClick={() => navigate('/ia-delegations')} title="IA Delegations">
                  <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <circle cx="8" cy="8" r="3" />
                    <path d="M2.5 20v-1a5.5 5.5 0 0 1 11 0v1" />
                    <path d="M16 11h6m-3-3v6" />
                    <path d="M16 4h5v5" />
                  </svg>
                  <span className="nav-label">IA Delegations</span>
                </button>
              )}
            </>
          )}

          {/* ── Reports dropdown ── */}
          <div
            className="nav-reports"
            onMouseEnter={() => { setSidebarHidden(false); setReportsOpen(true); setMonitoringOpen(false); }}
            onMouseLeave={() => setReportsOpen(false)}
            onFocusCapture={() => { setSidebarHidden(false); setReportsOpen(true); setMonitoringOpen(false); }}
            onBlurCapture={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setReportsOpen(false); }}
          >
            <button
              className={`nav-reports-btn${reportsOpen ? ' open' : ''}`}
              onClick={() => {
                // Touch devices do not have hover; retain a tap fallback there.
                if (window.matchMedia('(hover: none)').matches) {
                  setSidebarHidden(false);
                  setReportsOpen((open) => !open);
                  setMonitoringOpen(false);
                }
              }}
              aria-expanded={reportsOpen}
              title="Reports"
            >
              <svg className="nav-reports-btn-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="18" y1="20" x2="18" y2="10" /><line x1="12" y1="20" x2="12" y2="4" /><line x1="6" y1="20" x2="6" y2="14" />
              </svg>
              <span className="nav-reports-btn-label">Reports</span>
              <svg className={`nav-reports-caret${reportsOpen ? ' open' : ''}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="9 18 15 12 9 6" />
              </svg>
            </button>

            <div className={`nav-reports-card${reportsOpen ? ' open' : ''}`} aria-hidden={!reportsOpen}>
              <div className="nav-reports-card-inner">
                {departmentScoped ? (
                  <div className="nav-reports-context">
                    <span className="nav-reports-context-label">Department:</span>
                    <span className="nav-reports-context-name" title={getUserDepartment() || ''}>{getUserDepartment() || 'Not assigned'}</span>
                  </div>
                ) : contextDept && (
                  <div className="nav-reports-context">
                    <span className="nav-reports-context-label">Context:</span>
                    <span className="nav-reports-context-name" title={contextDept}>{contextDept}</span>
                    <button
                      type="button"
                      className="nav-reports-context-clear"
                      onClick={() => clearContextDept()}
                      title="Clear context — All Departments"
                    >×</button>
                  </div>
                )}

                <button
                  className={`nav-reports-row nav-reports-row--all${statusParam === 'ALL' ? ' active' : ''}`}
                  onClick={() => goToReports('ALL')}
                >
                  <span className="nav-reports-chip">
                    <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <circle cx="12" cy="12" r="10" /><line x1="2" y1="12" x2="22" y2="12" /><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
                    </svg>
                  </span>
                  <span className="nav-reports-row-label">All recommendations</span>
                </button>

                <button
                  className={`nav-reports-row nav-reports-row--not-implemented${statusParam === 'NOT_IMPLEMENTED' ? ' active' : ''}`}
                  onClick={() => goToReports('NOT_IMPLEMENTED')}
                >
                  <span className="nav-reports-chip">
                    <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
                    </svg>
                  </span>
                  <span className="nav-reports-row-label">Not Implemented</span>
                </button>

                <button
                  className={`nav-reports-row nav-reports-row--partially-implemented${statusParam === 'PARTIALLY_IMPLEMENTED' ? ' active' : ''}`}
                  onClick={() => goToReports('PARTIALLY_IMPLEMENTED')}
                >
                  <span className="nav-reports-chip">
                    <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
                    </svg>
                  </span>
                  <span className="nav-reports-row-label">Partially Implemented</span>
                </button>

                <button
                  className={`nav-reports-row nav-reports-row--fully-implemented${statusParam === 'FULLY_IMPLEMENTED' ? ' active' : ''}`}
                  onClick={() => goToReports('FULLY_IMPLEMENTED')}
                >
                  <span className="nav-reports-chip">
                    <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
                    </svg>
                  </span>
                  <span className="nav-reports-row-label">Fully Implemented</span>
                </button>

                <button
                  className={`nav-reports-row nav-reports-row--beyond-control${statusParam === 'BEYOND_RRA_MANAGEMENT_CONTROL' ? ' active' : ''}`}
                  onClick={() => goToReports('BEYOND_RRA_MANAGEMENT_CONTROL')}
                >
                  <span className="nav-reports-chip">
                    <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
                    </svg>
                  </span>
                  <span className="nav-reports-row-label">Beyond RRA Management Control</span>
                </button>

                {userRole && isManagementRole(userRole) && (
                  <button
                    className={`nav-reports-row nav-reports-row--progress${location.pathname.startsWith('/reports/action') ? ' active' : ''}`}
                    onClick={() => navigate('/reports/action')}
                  >
                    <span className="nav-reports-chip">
                      <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <path d="M9 11l3 3L22 4" />
                        <path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11" />
                      </svg>
                    </span>
                    <span className="nav-reports-row-label">Action</span>
                  </button>
                )}
                {userRole && canAccessSummaryMatrix(userRole) && (
                  <button
                    className={`nav-reports-row nav-reports-row--progress${location.pathname.startsWith('/reports/summary-matrix') ? ' active' : ''}`}
                    onClick={() => navigate('/reports/summary-matrix')}
                  >
                    <span className="nav-reports-chip">
                      <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <rect x="3" y="3" width="18" height="18" rx="2" />
                        <line x1="3" y1="9" x2="21" y2="9" />
                        <line x1="9" y1="21" x2="9" y2="9" />
                      </svg>
                    </span>
                    <span className="nav-reports-row-label">Summary Matrix</span>
                  </button>
                )}
                </div>
              </div>
          </div>

          {/* New Entry */}
          {userRole && canUploadRecommendations(userRole) && (
            <button className={`nav-item${active('audit-entry')}`} onClick={() => navigate('/audit-entry')} title="New Entry">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
                <polyline points="14 2 14 8 20 8" />
                <line x1="12" y1="18" x2="12" y2="12" /><line x1="9" y1="15" x2="15" y2="15" />
              </svg>
              <span className="nav-label">New Entry</span>
            </button>
          )}

          {/* Saved Drafts */}
          {userRole && canUploadRecommendations(userRole) && (
            <button className={`nav-item${active('drafts')}`} onClick={() => navigate('/audit/drafts')} title="Saved Drafts">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
                <polyline points="17 21 17 13 7 13 7 21" /><polyline points="7 3 7 8 15 8" />
              </svg>
              <span className="nav-label">Saved Drafts</span>
            </button>
          )}

          {/* Validation — auditors only */}
          {userRole && isAuditor(userRole) && (
            <button className={`nav-item${active('validation')}`} onClick={() => navigate('/audit/validation')} title="Validation">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="20 6 9 17 4 12" />
              </svg>
              <span className="nav-label">Validation</span>
              {pendingCounts.validation > 0 && <span className="nav-badge">{pendingCounts.validation}</span>}
            </button>
          )}

          {/* Monitoring — auditors, departmental staff, and directors */}
          {userRole && (isAuditor(userRole) || departmentMonitoring || directorMonitoring) && (
            <div
              className="nav-reports"
              onMouseEnter={() => { setSidebarHidden(false); setMonitoringOpen(true); setReportsOpen(false); }}
              onMouseLeave={() => setMonitoringOpen(false)}
              onFocusCapture={() => { setSidebarHidden(false); setMonitoringOpen(true); setReportsOpen(false); }}
              onBlurCapture={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setMonitoringOpen(false); }}
            >
              <button
                className={`nav-reports-btn${monitoringOpen ? ' open' : ''}`}
                onClick={() => {
                  // Tap is the fallback for devices without a hover pointer.
                  if (window.matchMedia('(hover: none)').matches) {
                    setSidebarHidden(false);
                    setMonitoringOpen((open) => !open);
                    setReportsOpen(false);
                  }
                }}
                aria-expanded={monitoringOpen}
                title={departmentMonitoring ? 'Audit Monitoring' : 'Monitoring'}
              >
                <svg className="nav-reports-btn-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <line x1="18" y1="20" x2="18" y2="10" /><line x1="12" y1="20" x2="12" y2="4" /><line x1="6" y1="20" x2="6" y2="14" />
                </svg>
                <span className="nav-reports-btn-label">{departmentMonitoring ? 'Audit Monitoring' : 'Monitoring'}</span>
                <svg className={`nav-reports-caret${monitoringOpen ? ' open' : ''}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                  <polyline points="9 18 15 12 9 6" />
                </svg>
              </button>

              <div className={`nav-reports-card${monitoringOpen ? ' open' : ''}`} aria-hidden={!monitoringOpen}>
                <div className="nav-reports-card-inner">
                  <button
                    className={`nav-reports-row nav-reports-row--submission${subActive(firstMonitoringView)}`}
                    onClick={() => navigate(`${monitoringBase}?view=${firstMonitoringView}`)}
                  >
                    <span className="nav-reports-chip">
                      <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
                        <polyline points="17 8 12 3 7 8" />
                        <line x1="12" y1="3" x2="12" y2="15" />
                      </svg>
                    </span>
                    <span className="nav-reports-row-label">
                      {departmentMonitoring ? 'Submission for validation' : 'Under submission'}
                    </span>
                    {subActive(firstMonitoringView) && (
                      <svg className="nav-chevron" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                        <polyline points="9 18 15 12 9 6" />
                      </svg>
                    )}
                  </button>

                  <button
                    className={`nav-reports-row nav-reports-row--open${subActive('open')}`}
                    onClick={() => navigate(`${monitoringBase}?view=open`)}
                  >
                    <span className="nav-reports-chip">
                      <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                        <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
                      </svg>
                    </span>
                    <span className="nav-reports-row-label">
                      {departmentMonitoring ? 'Open after dispatch' : 'Open audit recommendations'}
                    </span>
                    {subActive('open') && (
                      <svg className="nav-chevron" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                        <polyline points="9 18 15 12 9 6" />
                      </svg>
                    )}
                  </button>

                  <button
                    className={`nav-reports-row nav-reports-row--closed${subActive('closed')}`}
                    onClick={() => navigate(`${monitoringBase}?view=closed`)}
                  >
                    <span className="nav-reports-chip">
                      <svg className="nav-reports-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                        <polyline points="20 6 9 17 4 12" />
                      </svg>
                    </span>
                    <span className="nav-reports-row-label">
                      {departmentMonitoring ? 'Closed' : 'Closed audit recommendations'}
                    </span>
                    {subActive('closed') && (
                      <svg className="nav-chevron" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                        <polyline points="9 18 15 12 9 6" />
                      </svg>
                    )}
                  </button>
                  </div>
                </div>
              </div>
            )}

          {/* Sent Evidence — auditors only (not directors) */}
          {userRole && canUploadRecommendations(userRole) && !isManagementRole(userRole) && (
            <button className={`nav-item${active('sent-evidence')}`} onClick={() => navigate('/audit/sent-evidence')} title="Sent Evidence">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" />
              </svg>
              <span className="nav-label">Sent Evidence</span>
              {pendingCounts['sent-evidence'] > 0 && <span className="nav-badge">{pendingCounts['sent-evidence']}</span>}
            </button>
          )}

          {/* Dispatch — directors only */}
          {userRole && isManagementRole(userRole) && (
            <button className={`nav-item${active('dispatch')}`} onClick={() => navigate('/director-review?view=dispatch')} title="Dispatch">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" />
              </svg>
              <span className="nav-label">Dispatch</span>
            </button>
          )}

          {/* Validate & Review — directors only */}
          {userRole && isManagementRole(userRole) && (
            <button className={`nav-item${active('director-review')}`} onClick={() => navigate('/director-review')} title="Validate &amp; Review">
              <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" />
                <rect x="8" y="2" width="8" height="4" rx="1" ry="1" />
                <line x1="9" y1="12" x2="15" y2="12" /><line x1="9" y1="16" x2="13" y2="16" />
              </svg>
              <span className="nav-label">Validate &amp; Review</span>
            </button>
          )}

          {/* Meeting Requests — directors only */}
          {userRole && canRequestMeetings(userRole) && (
            <React.Fragment>
              <div className="nav-divider" />
              <button className={`nav-item${active('meeting-requests')}`} onClick={() => navigate('/meeting-requests')} title="Meeting Requests">
                <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
                  <line x1="16" y1="2" x2="16" y2="6" /><line x1="8" y1="2" x2="8" y2="6" /><line x1="3" y1="10" x2="21" y2="10" />
                  <circle cx="12" cy="16" r="1" />
                </svg>
                <span className="nav-label">Meeting Requests</span>
              </button>
            </React.Fragment>
          )}

          {/* Submit Evidence — department staff only */}
          {userRole && canSubmitDepartmentEvidence(userRole) && (
            <React.Fragment>
              <div className="nav-divider" />
              <button className={`nav-item${active('department-evidence')}`} onClick={() => navigate('/department/evidence')} title="Submit Evidence">
                <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
                  <polyline points="17 8 12 3 7 8" /><line x1="12" y1="3" x2="12" y2="15" />
                </svg>
                <span className="nav-label">Submit Evidence</span>
              </button>

              <button className={`nav-item${active('department-sent')}`} onClick={() => navigate('/department/sent-evidence')} title="Sent Evidence">
                <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" /><polyline points="22 4 12 14.01 9 11.01" />
                </svg>
                <span className="nav-label">Sent Evidence</span>
                {pendingCounts['department-sent'] > 0 && <span className="nav-badge">{pendingCounts['department-sent']}</span>}
              </button>
            </React.Fragment>
          )}

          {/* Users + Backup — admin only */}
          {userRole && (canAccessUserManagement(userRole, signupApprovalDelegated) || canAccessAdminFeatures(userRole)) && (
            <React.Fragment>
              <div className="nav-divider" />
              {userRole && canAccessUserManagement(userRole, signupApprovalDelegated) && (
                <button className={`nav-item${active('users')}`} onClick={() => navigate('/user-management')} title={canManageExistingUsers(userRole) ? 'Users' : 'Signup Requests'}>
                  <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
                    <circle cx="9" cy="7" r="4" />
                    <path d="M23 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" />
                  </svg>
                  <span className="nav-label">{canManageExistingUsers(userRole) ? 'Users' : 'Signup Requests'}</span>
                </button>
              )}

              {userRole && canAccessAdminFeatures(userRole) && (
                <button className={`nav-item${active('backup')}`} onClick={() => navigate('/backup-management')} title="Backup">
                  <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <ellipse cx="12" cy="5" rx="9" ry="3" />
                    <path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3" />
                    <path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5" />
                  </svg>
                  <span className="nav-label">Backup</span>
                </button>
              )}
            </React.Fragment>
          )}

          <div className="nav-section-label"><span>Support</span></div>

          {/* Help */}
          <button className={`nav-item${active('help')}`} onClick={() => navigate('/help')} title="Help">
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="10" />
              <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3" />
              <line x1="12" y1="17" x2="12.01" y2="17" />
            </svg>
            <span className="nav-label">Help</span>
          </button>

          {/* Settings */}
          <button className={`nav-item${active('settings')}`} onClick={() => navigate('/settings')} title="Settings">
            <svg className="nav-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="3" />
              <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z" />
            </svg>
            <span className="nav-label">Settings</span>
          </button>
        </nav>

        {/* User card / dropdown */}
        <div className="sidebar-footer">
          <div className="sidebar-user-wrap" ref={userMenuRef}>
            <div
              className={`sidebar-user-card${userMenuOpen ? ' open' : ''}`}
              onClick={toggleUserMenu}
              onKeyDown={handleUserMenuKeyDown}
              role="button"
              tabIndex={0}
              aria-haspopup="menu"
              aria-expanded={userMenuOpen}
              title="Account menu"
            >
              <div className="sidebar-user-avatar">
                <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                  <circle cx="12" cy="7" r="4" />
                </svg>
              </div>
              <div className="sidebar-user-info">
                <span className="sidebar-user-name">{(userEmail || '').split('@')[0] || 'User'}</span>
                <span className="sidebar-user-role">{(userRole || '').replace(/_/g, ' ')}</span>
              </div>
              <svg className="sidebar-user-chevron" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                <polyline points="9 18 15 12 9 6" />
              </svg>
            </div>

            {userMenuOpen && (
              <div className="sidebar-user-menu" role="menu">
                <div className="sidebar-user-menu-header">
                  <span className="sidebar-user-menu-name">{(userEmail || '').split('@')[0] || 'User'}</span>
                  <span className="sidebar-user-menu-email">{userEmail}</span>
                </div>
                <button className="sidebar-user-menu-item" role="menuitem" onClick={() => handleUserMenuAction('settings')}>
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="12" cy="12" r="3" />
                    <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z" />
                  </svg>
                  Settings
                </button>
                <button className="sidebar-user-menu-item sidebar-user-menu-item--danger" role="menuitem" onClick={() => handleUserMenuAction('logout')}>
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                    <polyline points="16 17 21 12 16 7" /><line x1="21" y1="12" x2="9" y2="12" />
                  </svg>
                  Log out
                </button>
              </div>
            )}
          </div>
        </div>
      </aside>

      {/* ── Content area ── */}
      <div className={`home-content-wrapper${sidebarHidden ? ' sidebar-hidden' : ''}`}>
        {sidebarHidden && (
          <button className="sidebar-show-btn" onMouseEnter={() => setSidebarHidden(false)} onClick={() => setSidebarHidden(false)} title="Show sidebar">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M9 18l6-6-6-6" />
            </svg>
          </button>
        )}
        {children}
      </div>
    </div>
  );
};

export default Navbar;
