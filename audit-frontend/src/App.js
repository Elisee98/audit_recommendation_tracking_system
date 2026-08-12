import { useEffect } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import Login from './components/Login';
import Home from './components/Home';
import AuditEntry from './components/AuditEntry';
import Reports from './components/Reports';
import ProgressSummary from './components/ProgressSummary';
import UserManagement from './components/UserManagement';
import BackupManagement from './components/BackupManagement';
import HelpSupport from './components/HelpSupport';
import DirectorReview from './components/DirectorReview';
import RecommendationDetailPage from './components/RecommendationDetailPage';
import DepartmentEvidencePage from './components/DepartmentEvidencePage';
import DepartmentMonitoring from './components/DepartmentMonitoring';
import DepartmentSentEvidencePage from './components/DepartmentSentEvidencePage';
import AuditorSentEvidencePage from './components/AuditorSentEvidencePage';
import DraftRecommendationsPage from './components/DraftRecommendationsPage';
import AuditorValidation from './components/AuditorValidation';
import AuditorMonitoring from './components/AuditorMonitoring';
import Settings from './components/Settings';
import Dashboard from './components/Dashboard';
import MeetingRequestPage from './components/MeetingRequestPage';
import MeetingInboxPage from './components/MeetingInboxPage';
import ProtectedRoute from './components/ProtectedRoute';
import './App.css';

function App() {
  useEffect(() => {
    const saved = localStorage.getItem('theme');
    if (saved) document.documentElement.setAttribute('data-theme', saved);
  }, []);

  return (
    <Router>
      <Routes>
        <Route path="/" element={<Navigate to="/login" replace />} />
        <Route path="/login" element={<Login />} />
        <Route 
          path="/home" 
          element={
            <ProtectedRoute>
              <Home />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/audit-entry" 
          element={
            <ProtectedRoute requireUploadPermission={true}>
              <AuditEntry />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/audit-entry/:id" 
          element={
            <ProtectedRoute>
              <AuditEntry />
            </ProtectedRoute>
          } 
        />
        <Route
          path="/reports"
          element={
            <ProtectedRoute>
              <Reports />
            </ProtectedRoute>
          }
        />
        <Route
          path="/reports/progress-summary"
          element={
            <ProtectedRoute>
              <ProgressSummary />
            </ProtectedRoute>
          }
        />
        <Route
          path="/recommendations/:id"
          element={
            <ProtectedRoute>
              <RecommendationDetailPage />
            </ProtectedRoute>
          }
        />
        <Route 
          path="/user-management" 
          element={
            <ProtectedRoute requireUserManagement={true}>
              <UserManagement />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/backup-management" 
          element={
            <ProtectedRoute requireAdmin={true}>
              <BackupManagement />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/help" 
          element={
            <ProtectedRoute>
              <HelpSupport />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/director-review/:id" 
          element={
            <ProtectedRoute>
              <DirectorReview />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/director-review" 
          element={
            <ProtectedRoute>
              <DirectorReview />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/department/evidence" 
          element={
            <ProtectedRoute requireDepartmentEvidence={true}>
              <DepartmentEvidencePage />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/department/monitoring" 
          element={
            <ProtectedRoute requireDepartmentEvidence={true}>
              <DepartmentMonitoring />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/department/sent-evidence" 
          element={
            <ProtectedRoute requireDepartmentEvidence={true}>
              <DepartmentSentEvidencePage />
            </ProtectedRoute>
          } 
        />
        <Route 
          path="/audit/sent-evidence" 
          element={
            <ProtectedRoute requireUploadPermission={true}>
              <AuditorSentEvidencePage />
            </ProtectedRoute>
          } 
        />
        <Route
          path="/audit/drafts"
          element={
            <ProtectedRoute requireUploadPermission={true}>
              <DraftRecommendationsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/audit/validation"
          element={
            <ProtectedRoute requireUploadPermission={true}>
              <AuditorValidation />
            </ProtectedRoute>
          }
        />
        <Route
          path="/audit/monitoring"
          element={
            <ProtectedRoute requireUploadPermission={true}>
              <AuditorMonitoring />
            </ProtectedRoute>
          }
        />
        <Route
          path="/settings"
          element={
            <ProtectedRoute>
              <Settings />
            </ProtectedRoute>
          }
        />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <Dashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/meeting-requests"
          element={
            <ProtectedRoute>
              <MeetingRequestPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/meeting-inbox"
          element={
            <ProtectedRoute>
              <MeetingInboxPage />
            </ProtectedRoute>
          }
        />
      </Routes>
    </Router>
  );
}

export default App;
