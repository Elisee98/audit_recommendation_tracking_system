import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import NotificationBell from './NotificationBell';
import Navbar from './Navbar';
import './HelpSupport.css';

const HelpSupport = () => {
  const navigate = useNavigate();
  const [activeSection, setActiveSection] = useState('getting-started');
  const userEmail = localStorage.getItem('userEmail') || '';

  const faqSections = [
    {
      id: 'getting-started',
      title: 'Getting Started',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10"></circle><polygon points="10 8 16 12 10 16 10 8"></polygon></svg>,
      content: [
        {
          question: 'How do I log in to the system?',
          answer: 'Use your registered email and password to log in. If you don\'t have an account, contact your system administrator to create one for you.'
        },
        {
          question: 'What are the different user roles?',
          answer: 'The system has several roles: System Administrator (full access), Internal Auditor (can upload/edit recommendations), Director/Team Leader (can edit any recommendation), Commissioner (can edit any recommendation), and Departmental Staff (view-only for their department).'
        },
        {
          question: 'How do I navigate the system?',
          answer: 'Use the navigation menu on the left side (or top menu on mobile) to access different sections: Home (dashboard), Reports (statistics), Audit Entry (create recommendations), User Management (Internal Audit Director or QMS Team Leader), and Backup Management (Internal Audit Director or QMS Team Leader).'
        }
      ]
    },
    {
      id: 'recommendations',
      title: 'Managing Recommendations',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>,
      content: [
        {
          question: 'How do I create a new audit recommendation?',
          answer: 'Click on "New Recommendation" button (if you have permission) or navigate to Audit Entry. Fill in all required fields marked with an asterisk (*), then click "Save Recommendation". A unique Finding ID will be generated automatically.'
        },
        {
          question: 'What are the required fields?',
          answer: 'Required fields include: Audit Team, Audit Type, Report Title, Finding Title, Description, Recommendation, Recommendation Type, and Responsible Department. These must be filled before submitting for validation.'
        },
        {
          question: 'How do I update the implementation status?',
          answer: 'When updating the implementation status, you must provide a justification explaining why the status changed. This helps maintain an audit trail of all changes.'
        },
        {
          question: 'How do I search for recommendations?',
          answer: 'Use the search bar to search by Finding ID, finding title, or department. You can also filter by department and implementation status using the dropdown filters.'
        },
        {
          question: 'What is a Finding ID?',
          answer: 'A Finding ID (also called Recommendation Number) is a unique identifier automatically generated for each recommendation. It follows the format "AR-{timestamp}" and is used for tracking purposes.'
        }
      ]
    },
    {
      id: 'workflow',
      title: 'Workflow & Status',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M23 4v6h-6"></path><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"></path></svg>,
      content: [
        {
          question: 'What are the workflow statuses?',
          answer: 'Workflow statuses include: Draft, Assigned to Focal Person, Assigned to Staff, Returned to Focal Person, Submitted for Validation, Returned by Auditor, Proposed to Director, and Validated by Director.'
        },
        {
          question: 'How do I submit a recommendation for validation?',
          answer: 'Ensure all required fields are filled, select a validation auditor, then click "Submit for Validation". The system will validate that all required fields are complete before allowing submission.'
        },
        {
          question: 'What happens when I submit for validation?',
          answer: 'The recommendation is sent to the assigned validation auditor. Notifications are automatically sent to relevant stakeholders including the auditor, QMS Team Leader, Director, Assistant to Commissioner, and Commissioner.'
        },
        {
          question: 'Can I edit a recommendation after submission?',
          answer: 'Depending on your role, you may be able to edit recommendations. Directors, Team Leaders, Commissioners, and System Administrators can edit any recommendation. Auditors can edit their own recommendations.'
        }
      ]
    },
    {
      id: 'evidence',
      title: 'Evidence & Comments',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M21.44 11.05l-9.19 9.19a6 6 0 0 1-8.49-8.49l9.19-9.19a4 4 0 0 1 5.66 5.66l-9.2 9.19a2 2 0 0 1-2.83-2.83l8.49-8.48"></path></svg>,
      content: [
        {
          question: 'How do I upload evidence?',
          answer: 'Navigate to a recommendation detail page and use the "Upload Evidence" feature. Select a file and provide a description explaining what the evidence demonstrates and its purpose.'
        },
        {
          question: 'What file types are supported?',
          answer: 'The system supports various file types including PDF, Word documents, Excel files, images, and more. Maximum file size is 10MB per file.'
        },
        {
          question: 'How do I add comments?',
          answer: 'Use the comments section on a recommendation detail page. Comments can describe actions taken, explain document purposes, or request clarification.'
        },
        {
          question: 'Who can see my comments and evidence?',
          answer: 'Comments and evidence are visible to all users who have access to view the recommendation. This includes auditors, directors, and departmental staff assigned to the recommendation.'
        }
      ]
    },
    {
      id: 'notifications',
      title: 'Notifications',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path><path d="M13.73 21a2 2 0 0 1-3.46 0"></path></svg>,
      content: [
        {
          question: 'How do notifications work?',
          answer: 'The system automatically sends email and in-app notifications when recommendations are uploaded, submitted for validation, updated, or when workflow status changes.'
        },
        {
          question: 'Who receives notifications?',
          answer: 'Notifications are sent to responsible staff, department heads, auditors in charge, QMS Team Leaders, Directors, Assistant to Commissioner, and Commissioners based on the recommendation status and workflow.'
        },
        {
          question: 'How do I view my notifications?',
          answer: 'Click the notification bell icon in the header to view all notifications. Unread notifications are highlighted, and you can mark them as read individually or all at once.'
        }
      ]
    },
    {
      id: 'reports',
      title: 'Reports & Analytics',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="20" x2="18" y2="10"></line><line x1="12" y1="20" x2="12" y2="4"></line><line x1="6" y1="20" x2="6" y2="14"></line></svg>,
      content: [
        {
          question: 'What reports are available?',
          answer: 'The Reports page shows implementation statistics including status distribution, implementation rates, and department-wise breakdowns. You can filter by department and view overall or department-specific metrics.'
        },
        {
          question: 'Can I export reports?',
          answer: 'Currently, reports are displayed in the dashboard. Export functionality may be added in future updates. Contact your administrator for custom reports.'
        },
        {
          question: 'How do I filter reports by department?',
          answer: 'Use the department dropdown filter at the top of the Reports page. Non-admin users automatically see only their department\'s data.'
        }
      ]
    },
    {
      id: 'troubleshooting',
      title: 'Troubleshooting',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"></path></svg>,
      content: [
        {
          question: 'I forgot my password. What should I do?',
          answer: 'Contact your system administrator to reset your password. Password reset functionality may be added in future updates.'
        },
        {
          question: 'I can\'t access a feature I need. Why?',
          answer: 'Access to features is based on your user role. Contact your system administrator if you believe you need additional permissions.'
        },
        {
          question: 'The page is not loading. What should I do?',
          answer: 'Try refreshing the page, clearing your browser cache, or checking your internet connection. If the problem persists, contact your IT support team.'
        },
        {
          question: 'I\'m getting an error message. What does it mean?',
          answer: 'Error messages are designed to be clear and actionable. Read the message carefully - it usually explains what went wrong and what you need to do. If you\'re unsure, contact support.'
        },
        {
          question: 'The system seems slow. Is this normal?',
          answer: 'Performance can vary based on server load and your internet connection. If the system is consistently slow, contact your IT support team.'
        }
      ]
    },
    {
      id: 'mobile',
      title: 'Mobile Access',
      icon: <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><rect x="5" y="2" width="14" height="20" rx="2" ry="2"></rect><line x1="12" y1="18" x2="12.01" y2="18"></line></svg>,
      content: [
        {
          question: 'Can I use the system on my mobile device?',
          answer: 'Yes! The system is designed to be mobile-friendly and responsive. You can access all features from your smartphone or tablet using a web browser.'
        },
        {
          question: 'Which browsers are supported?',
          answer: 'The system works best with modern browsers including Chrome, Firefox, Safari, and Edge. Make sure your browser is up to date for the best experience.'
        },
        {
          question: 'Do I need to install an app?',
          answer: 'No, the system is web-based and can be accessed through any browser. No installation is required.'
        }
      ]
    }
  ];

  return (
    <Navbar activePage="help">
    <div className="help-support-container">
      <header className="help-header">
        <div className="header-content">
          <img src="/Logo.jpeg" alt="RRA Logo" className="header-logo" onClick={() => navigate('/home')} style={{ cursor: 'pointer' }} title="Go to home" />
          <div className="header-title">
            <h1>Help & Support</h1>
            <p>Rwanda Revenue Authority - User Guide</p>
          </div>
          <div className="header-actions">
            <NotificationBell userEmail={userEmail} />
            <button className="btn-secondary" onClick={() => navigate('/home')}>
              Back to Home
            </button>
          </div>
        </div>
      </header>

      <main className="help-main">
        <div className="help-layout">
          {/* Sidebar Navigation */}
          <aside className="help-sidebar">
            <nav className="help-nav">
              {faqSections.map((section) => (
                <button
                  key={section.id}
                  className={`help-nav-item ${activeSection === section.id ? 'active' : ''}`}
                  onClick={() => setActiveSection(section.id)}
                >
                  <span className="nav-icon">{section.icon}</span>
                  <span className="nav-label">{section.title}</span>
                </button>
              ))}
            </nav>
          </aside>

          {/* Content Area */}
          <div className="help-content">
            {faqSections
              .filter((section) => section.id === activeSection)
              .map((section) => (
                <div key={section.id} className="help-section">
                  <h2 className="section-title">
                    <span className="title-icon">{section.icon}</span>
                    {section.title}
                  </h2>
                  <div className="faq-list">
                    {section.content.map((item, index) => (
                      <div key={index} className="faq-item">
                        <h3 className="faq-question">{item.question}</h3>
                        <p className="faq-answer">{item.answer}</p>
                      </div>
                    ))}
                  </div>
                </div>
              ))}
          </div>
        </div>

        {/* Quick Links Section */}
        <section className="quick-links-section">
          <h2 className="section-title">Quick Links</h2>
          <div className="quick-links-grid">
            <button className="quick-link-card" onClick={() => navigate('/home')}>
              <span className="link-icon">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path>
                  <polyline points="9 22 9 12 15 12 15 22"></polyline>
                </svg>
              </span>
              <span className="link-label">Homepage</span>
            </button>
            <button className="quick-link-card" onClick={() => navigate('/reports')}>
              <span className="link-icon">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <line x1="18" y1="20" x2="18" y2="10"></line>
                  <line x1="12" y1="20" x2="12" y2="4"></line>
                  <line x1="6" y1="20" x2="6" y2="14"></line>
                </svg>
              </span>
              <span className="link-label">Reports</span>
            </button>
            <button className="quick-link-card" onClick={() => navigate('/audit-entry')}>
              <span className="link-icon">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                  <polyline points="14 2 14 8 20 8"></polyline>
                  <line x1="16" y1="13" x2="8" y2="13"></line>
                  <line x1="16" y1="17" x2="8" y2="17"></line>
                  <polyline points="10 9 9 9 8 9"></polyline>
                </svg>
              </span>
              <span className="link-label">New Recommendation</span>
            </button>
            <div className="quick-link-card contact-card">
              <span className="link-icon">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                  <polyline points="22 6 12 13 2 6"></polyline>
                </svg>
              </span>
              <span className="link-label">Contact Support</span>
              <span className="contact-info">support@rra.gov.rw</span>
            </div>
          </div>
        </section>
      </main>

      <footer className="help-footer">
        <p>&copy; 2026 Rwanda Revenue Authority - Internal Audit and Integrity Department</p>
        <p className="footer-note">For additional support, contact your system administrator or IT support team.</p>
      </footer>
    </div>
    </Navbar>
  );
};

export default HelpSupport;

