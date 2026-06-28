import { Navigate } from 'react-router-dom';
import { getUserRole } from '../utils/roleUtils';
import { canUploadRecommendations, canAccessAdminFeatures, canSubmitDepartmentEvidence } from '../utils/roleUtils';

const ProtectedRoute = ({ children, requireAdmin = false, requireUploadPermission = false, requireDepartmentEvidence = false }) => {
  const userRole = getUserRole();

  // If no role, redirect to login
  if (!userRole) {
    return <Navigate to="/login" replace />;
  }

  // User management / backup routes: Internal Auditor (merged admin) + Directors
  if (requireAdmin && !canAccessAdminFeatures(userRole)) {
    return <Navigate to="/home" replace />;
  }

  // Check upload permission requirement
  if (requireUploadPermission && !canUploadRecommendations(userRole)) {
    return <Navigate to="/home" replace />;
  }

  if (requireDepartmentEvidence && !canSubmitDepartmentEvidence(userRole)) {
    return <Navigate to="/home" replace />;
  }

  return children;
};

export default ProtectedRoute;

