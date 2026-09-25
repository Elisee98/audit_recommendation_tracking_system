import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import './HelpSupport.css';

const HelpSupport = () => {
  const navigate = useNavigate();
  const [openSections, setOpenSections] = useState({ 'getting-started': true });
  const [openItems, setOpenItems] = useState({});
  const [search, setSearch] = useState('');
  const userEmail = localStorage.getItem('userEmail') || '';

  const toggleSection = (id) => setOpenSections(prev => ({ ...prev, [id]: !prev[id] }));
  const toggleItem = (key) => setOpenItems(prev => ({ ...prev, [key]: !prev[key] }));

  const faqSections = [
    {
      id: 'getting-started',
      title: 'Getting Started',
      content: [
        {
          question: 'How do I log in to the system?',
          answer: 'Use your registered email and password. If you don\'t have an account, contact your system administrator to create one for you.'
        },
        {
          question: 'What are the different user roles?',
          answer: 'System Administrator (full access), Internal Auditor/QMS Auditor (upload and manage recommendations), Director IA / Team Leader QMS (validate and dispatch), and Departmental Staff (submit evidence for their department).'
        },
        {
          question: 'How do I navigate the system?',
          answer: 'Use the sidebar navigation to access Home, Reports, Audit Entry, Validation Queue, User Management, Meeting Requests, and Settings. The Help page is always accessible from the sidebar.'
        }
      ]
    },
    {
      id: 'recommendations',
      title: 'Managing Recommendations',
      content: [
        {
          question: 'How do I create a new audit recommendation?',
          answer: 'Navigate to Audit Entry in the sidebar. Fill in all required fields marked with (*) including Audit Team, Audit Type, Report Title, Finding Title, Description, and Responsible Department, then click "Save Recommendation". A unique Finding ID is generated automatically.'
        },
        {
          question: 'What happens after I create a recommendation?',
          answer: 'The recommendation enters Draft status. A director will review it and dispatch it to the responsible department. The department focal person then assigns it to staff for evidence submission.'
        },
        {
          question: 'How do I search for recommendations?',
          answer: 'Use the search bar to find by Finding ID, title, or department name. Use the filter dropdowns to narrow by workflow status, department, or implementation status.'
        },
        {
          question: 'What is a Finding ID?',
          answer: 'A Finding ID is a unique identifier automatically generated for each recommendation (format: AR-{timestamp}). Use it to quickly locate a specific recommendation.'
        }
      ]
    },
    {
      id: 'workflow',
      title: 'Workflow & Status',
      content: [
        {
          question: 'What are the workflow stages?',
          answer: 'Draft → Assigned to Focal Person → Assigned to Staff → Submitted for Validation → Auditor Validation → Proposed to Director → Director Validation (Fully Implemented, Partially Implemented, Not Applicable, or Beyond RRA Management Control).'
        },
        {
          question: 'What happens when a director returns a recommendation to the auditor?',
          answer: 'If the director returns a recommendation that was already dispatched, the auditor is taken back to the Validation Queue — not the full entry form. This ensures step-by-step workflow: you only go one step back, not all the way to the beginning.'
        },
        {
          question: 'How do I submit evidence as department staff?',
          answer: 'Open your assigned recommendation, add your implementation evidence (description and file), then click Submit. The auditor will review your evidence and either validate it or return it for corrections.'
        },
        {
          question: 'Can I edit a recommendation after submission?',
          answer: 'Directors, Team Leaders, and System Administrators can edit any recommendation. Auditors can edit recommendations in early stages. Once dispatched to a department, further edits follow the return-and-resubmit workflow.'
        }
      ]
    },
    {
      id: 'evidence',
      title: 'Evidence & Files',
      content: [
        {
          question: 'How do I upload evidence?',
          answer: 'Open a recommendation, scroll to the Evidence section, choose a file, provide a description explaining what the evidence demonstrates, and click Upload.'
        },
        {
          question: 'What file types are supported?',
          answer: 'PDF, Word (.docx), Excel (.xlsx), images (PNG, JPG, GIF), and most common document formats. Maximum file size is 10MB per file.'
        },
        {
          question: 'Who can see uploaded evidence?',
          answer: 'Evidence is visible to the assigned auditor, director, and system administrators. Department staff can see and manage their own submissions.'
        },
        {
          question: 'How do I add a comment?',
          answer: 'Use the comments section on a recommendation detail page to describe actions taken, explain evidence, or request clarification from the auditor.'
        }
      ]
    },
    {
      id: 'notifications',
      title: 'Notifications & Emails',
      content: [
        {
          question: 'How do notifications work?',
          answer: 'The system sends in-app and email notifications whenever a recommendation is dispatched, submitted for validation, returned, or validated by the director.'
        },
        {
          question: 'Who receives notifications?',
          answer: 'Notifications go to relevant stakeholders at each stage: the department focal person and staff (on dispatch), the auditor (on evidence submission), the director (on proposal), and management (on final validation).'
        },
        {
          question: 'How do I view my notifications?',
          answer: 'Click the bell icon in the top header bar. Unread notifications are highlighted. You can mark individual notifications as read or clear all at once.'
        }
      ]
    },
    {
      id: 'reports',
      title: 'Reports & Exports',
      content: [
        {
          question: 'What reports are available?',
          answer: 'The Reports page shows implementation statistics, department-wise breakdowns, status distributions, and a detailed recommendation table. Filter by department, date range, or status.'
        },
        {
          question: 'How do I export to Excel or PDF?',
          answer: 'On the Reports page, use the "Export Excel" or "Export PDF" buttons. The export includes all current filter settings, a formatted header with RRA branding, and a colour-coded summary table.'
        },
        {
          question: 'Can non-admin users see all reports?',
          answer: 'All users can access the Reports page, but department staff see only their own department\'s data. Auditors and administrators see all departments.'
        }
      ]
    },
    {
      id: 'meetings',
      title: 'Meeting Requests',
      content: [
        {
          question: 'Who can send meeting requests?',
          answer: 'Director IA and Team Leader QMS can send meeting requests to one or multiple departments using the Meeting Requests page in the sidebar.'
        },
        {
          question: 'How do I schedule a meeting?',
          answer: 'Go to Meeting Requests, select recipients from the user list (or enter a custom email), choose In-Person or Virtual format, add subject, description and proposed date/time, then click Send Request. Recipients receive an email notification.'
        },
        {
          question: 'How do I track sent meeting requests?',
          answer: 'The right column of the Meeting Requests page shows all sent requests with their current status (Pending, Accepted, Rejected, Rescheduled, Completed, or Cancelled).'
        }
      ]
    },
    {
      id: 'troubleshooting',
      title: 'Troubleshooting',
      content: [
        {
          question: 'I forgot my password. What should I do?',
          answer: 'Contact your system administrator who can reset your password and send you temporary credentials by email.'
        },
        {
          question: 'I can\'t access a feature I need.',
          answer: 'Access is role-based. If you believe you need additional permissions, contact your system administrator with a description of what you need.'
        },
        {
          question: 'The page is not loading correctly.',
          answer: 'Try a hard refresh (Ctrl+F5 or Cmd+Shift+R), clear your browser cache, or try a different browser. Chrome, Firefox, and Edge are fully supported.'
        },
        {
          question: 'I\'m getting an error when submitting.',
          answer: 'Check that all required fields are filled, file sizes are under 10MB, and your internet connection is stable. If the error persists, note the exact error message and contact support.'
        }
      ]
    }
  ];

  const filtered = search.trim()
    ? faqSections
        .map(s => ({
          ...s,
          content: s.content.filter(
            i =>
              i.question.toLowerCase().includes(search.toLowerCase()) ||
              i.answer.toLowerCase().includes(search.toLowerCase())
          )
        }))
        .filter(s => s.content.length > 0)
    : faqSections;

  return (
    <Navbar activePage="help">
      <div className="hs-page">
        <header className="hs-header">
          <div className="hs-header-inner">
            <img
              src="/Logo.jpeg"
              alt="RRA"
              className="hs-logo"
              onClick={() => navigate('/home')}
            />
            <div className="hs-header-text">
              <h1 className="hs-header-title">Help & Support</h1>
              <p className="hs-header-sub">Rwanda Revenue Authority — User Guide</p>
            </div>
            <div className="hs-header-right">
              <NotificationBell userEmail={userEmail} />
              <button className="hs-btn-home" onClick={() => navigate('/home')}>Home</button>
            </div>
          </div>
        </header>

        <main className="hs-main">
          <div className="hs-search-wrap">
            <svg className="hs-search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
            </svg>
            <input
              className="hs-search"
              type="text"
              placeholder="Search questions and answers…"
              value={search}
              onChange={e => setSearch(e.target.value)}
            />
            {search && (
              <button className="hs-search-clear" onClick={() => setSearch('')}>×</button>
            )}
          </div>

          <div className="hs-accordion">
            {filtered.length === 0 ? (
              <div className="hs-no-results">No results found for "{search}"</div>
            ) : (
              filtered.map(section => (
                <div key={section.id} className="hs-section">
                  <button
                    className={`hs-section-btn${openSections[section.id] ? ' hs-section-btn--open' : ''}`}
                    onClick={() => toggleSection(section.id)}
                  >
                    <span className="hs-section-title">{section.title}</span>
                    <span className="hs-section-count">{section.content.length} topics</span>
                    <svg
                      className={`hs-chevron${openSections[section.id] ? ' hs-chevron--up' : ''}`}
                      width="16" height="16" viewBox="0 0 24 24"
                      fill="none" stroke="currentColor" strokeWidth="2"
                    >
                      <polyline points="6 9 12 15 18 9"/>
                    </svg>
                  </button>

                  {openSections[section.id] && (
                    <div className="hs-items">
                      {section.content.map((item, idx) => {
                        const key = `${section.id}-${idx}`;
                        return (
                          <div key={key} className="hs-item">
                            <button
                              className={`hs-item-btn${openItems[key] ? ' hs-item-btn--open' : ''}`}
                              onClick={() => toggleItem(key)}
                            >
                              <svg className="hs-item-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                                <circle cx="12" cy="12" r="10"/>
                                <line x1="12" y1="8" x2="12" y2="12"/>
                                <line x1="12" y1="16" x2="12.01" y2="16"/>
                              </svg>
                              <span className="hs-item-q">{item.question}</span>
                              <svg
                                className={`hs-item-chevron${openItems[key] ? ' hs-item-chevron--up' : ''}`}
                                width="13" height="13" viewBox="0 0 24 24"
                                fill="none" stroke="currentColor" strokeWidth="2"
                              >
                                <polyline points="6 9 12 15 18 9"/>
                              </svg>
                            </button>
                            {openItems[key] && (
                              <div className="hs-item-answer">{item.answer}</div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              ))
            )}
          </div>

          <div className="hs-quick-wrap">
            <h2 className="hs-quick-title">Quick Navigation</h2>
            <div className="hs-quick-grid">
              {[
                {
                  label: 'Home',
                  path: '/home',
                  icon: (
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>
                      <polyline points="9 22 9 12 15 12 15 22"/>
                    </svg>
                  )
                },
                {
                  label: 'Reports',
                  path: '/reports',
                  icon: (
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <line x1="18" y1="20" x2="18" y2="10"/>
                      <line x1="12" y1="20" x2="12" y2="4"/>
                      <line x1="6" y1="20" x2="6" y2="14"/>
                    </svg>
                  )
                },
                {
                  label: 'New Recommendation',
                  path: '/audit-entry',
                  icon: (
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/>
                      <polyline points="14 2 14 8 20 8"/>
                      <line x1="12" y1="18" x2="12" y2="12"/>
                      <line x1="9" y1="15" x2="15" y2="15"/>
                    </svg>
                  )
                },
                {
                  label: 'Settings',
                  path: '/settings',
                  icon: (
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <circle cx="12" cy="12" r="3"/>
                      <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>
                    </svg>
                  )
                }
              ].map(({ label, path, icon }) => (
                <button key={label} className="hs-quick-card" onClick={() => navigate(path)}>
                  <span className="hs-quick-icon">{icon}</span>
                  <span className="hs-quick-label">{label}</span>
                </button>
              ))}
            </div>
          </div>

          <div className="hs-contact-wrap">
            <div className="hs-contact-icon">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/>
                <polyline points="22 6 12 13 2 6"/>
              </svg>
            </div>
            <div className="hs-contact-text">
              <p className="hs-contact-label">Need more help? Contact support</p>
              <p className="hs-contact-value">support@rra.gov.rw</p>
            </div>
          </div>
        </main>

        <footer className="hs-footer">
          <p>&copy; 2026 Rwanda Revenue Authority — Internal Audit and Integrity Department</p>
        </footer>
      </div>
    </Navbar>
  );
};

export default HelpSupport;
