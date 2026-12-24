import { useEffect } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import ProtectedRoute from './components/ProtectedRoute';
import IdleSessionManager from './components/IdleSessionManager';

// Page components (lazy-loaded in production would be ideal but kept static to avoid bundle changes)
import Login from './components/Login';
import Home from './components/Home';
import Dashboard from './components/Dashboard';
import Settings from './components/Settings';
import AuditEntry from './components/AuditEntry';
import Reports from './components/Reports';
import SummaryMatrix from './components/SummaryMatrix';
import Action from './components/Action';
import DirectorReview from './components/DirectorReview';
import DirectorMonitoring from './components/DirectorMonitoring';
import RecommendationDetailPage from './components/RecommendationDetailPage';
import AuditorSentEvidencePage from './components/AuditorSentEvidencePage';
import DepartmentEvidencePage from './components/DepartmentEvidencePage';
import DepartmentMonitoring from './components/DepartmentMonitoring';
import DepartmentSentEvidencePage from './components/DepartmentSentEvidencePage';
import UserManagement from './components/UserManagement';
import BackupManagement from './components/BackupManagement';
import HelpSupport from './components/HelpSupport';
import MeetingRequestPage from './components/MeetingRequestPage';
import MeetingInboxPage from './components/MeetingInboxPage';
import DraftRecommendationsPage from './components/DraftRecommendationsPage';
import AuditorValidation from './components/AuditorValidation';
import AuditorMonitoring from './components/AuditorMonitoring';
import DepartmentAuditorAssignments from './components/DepartmentAuditorAssignments';
import IaDelegations from './components/IaDelegations';
import WorkflowActivityPage from './components/WorkflowActivityPage';

import './App.css';

// ── Route helpers ──────────────────────────────────────────────

/** Wraps a component in ProtectedRoute with no special permission. */
const Protected = ({ children }) => (
  <ProtectedRoute>{children}</ProtectedRoute>
);

/** Route requiring admin-only access. */
const AdminOnly = ({ children }) => (
  <ProtectedRoute requireAdmin>{children}</ProtectedRoute>
);

/** Route requiring user-management access (admin, director, or delegated auditor). */
const UserMgmt = ({ children }) => (
  <ProtectedRoute requireUserManagement>{children}</ProtectedRoute>
);

/** Route requiring recommendation upload permission. */
const UploadAllowed = ({ children }) => (
  <ProtectedRoute requireUploadPermission>{children}</ProtectedRoute>
);

/** Route requiring department evidence permission. */
const DeptEvidence = ({ children }) => (
  <ProtectedRoute requireDepartmentEvidence>{children}</ProtectedRoute>
);

// ── Application ────────────────────────────────────────────────

const App = () => {
  useEffect(() => {
    const saved = localStorage.getItem('theme');
    if (saved) document.documentElement.setAttribute('data-theme', saved);
  }, []);

  return (
    <Router>
      <IdleSessionManager />
      <Routes>
        {/* Public routes */}
        <Route path="/" element={<Navigate to="/login" replace />} />
        <Route path="/login" element={<Login />} />
        {/* Core navigation */}
        <Route path="/home" element={<Protected><Home /></Protected>} />
        <Route path="/dashboard" element={<Protected><Dashboard /></Protected>} />
        <Route path="/settings" element={<Protected><Settings /></Protected>} />
        <Route path="/help" element={<Protected><HelpSupport /></Protected>} />

        {/* Audit recommendation entry */}
        <Route path="/audit-entry" element={<UploadAllowed><AuditEntry /></UploadAllowed>} />
        <Route path="/audit-entry/:id" element={<Protected><AuditEntry /></Protected>} />

        {/* Reports & analytics */}
        <Route path="/reports" element={<Protected><Reports /></Protected>} />
        <Route path="/reports/summary-matrix" element={<Protected><SummaryMatrix /></Protected>} />
        <Route path="/reports/action" element={<Protected><Action /></Protected>} />
        <Route path="/recommendations/:id" element={<Protected><RecommendationDetailPage /></Protected>} />

        {/* Director review & dispatch */}
        <Route path="/director-review/:id" element={<Protected><DirectorReview /></Protected>} />
        <Route path="/director-review" element={<Protected><DirectorReview /></Protected>} />

        {/* Department evidence workflow */}
        <Route path="/department/evidence" element={<DeptEvidence><DepartmentEvidencePage /></DeptEvidence>} />
        <Route path="/department/monitoring" element={<DeptEvidence><DepartmentMonitoring /></DeptEvidence>} />
        <Route path="/department/sent-evidence" element={<DeptEvidence><DepartmentSentEvidencePage /></DeptEvidence>} />

        {/* Auditor workflow */}
        <Route path="/audit/sent-evidence" element={<UploadAllowed><AuditorSentEvidencePage /></UploadAllowed>} />
        <Route path="/audit/drafts" element={<UploadAllowed><DraftRecommendationsPage /></UploadAllowed>} />
        <Route path="/audit/validation" element={<UploadAllowed><AuditorValidation /></UploadAllowed>} />
        <Route path="/audit/activity" element={<Protected><WorkflowActivityPage /></Protected>} />
        <Route path="/audit/monitoring" element={<UploadAllowed><AuditorMonitoring /></UploadAllowed>} />

        {/* Director monitoring */}
        <Route path="/director/monitoring" element={<Protected><DirectorMonitoring /></Protected>} />

        {/* Admin */}
        <Route path="/user-management" element={<UserMgmt><UserManagement /></UserMgmt>} />
        <Route path="/backup-management" element={<AdminOnly><BackupManagement /></AdminOnly>} />
        <Route path="/department-auditors" element={<AdminOnly><DepartmentAuditorAssignments /></AdminOnly>} />
        <Route path="/ia-delegations" element={<Protected><IaDelegations /></Protected>} />

        {/* Meetings */}
        <Route path="/meeting-requests" element={<Protected><MeetingRequestPage /></Protected>} />
        <Route path="/meeting-inbox" element={<Protected><MeetingInboxPage /></Protected>} />
      </Routes>
    </Router>
  );
};

export default App;
