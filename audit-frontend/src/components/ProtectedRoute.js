import { Navigate } from 'react-router-dom';
import { getSignupApprovalDelegated, getUserRole } from '../utils/roleUtils';
import { canUploadRecommendations, canAccessAdminFeatures, canAccessUserManagement, canSubmitDepartmentEvidence } from '../utils/roleUtils';

const ProtectedRoute = ({ children, requireAdmin = false, requireUserManagement = false, requireUploadPermission = false, requireDepartmentEvidence = false }) => {
  const userRole = getUserRole();

  // If no role, redirect to login
  if (!userRole) {
    return <Navigate to="/login" replace />;
  }

  // Full administration routes are ADMIN-only.
  if (requireAdmin && !canAccessAdminFeatures(userRole)) {
    return <Navigate to="/home" replace />;
  }

  if (requireUserManagement && !canAccessUserManagement(userRole, getSignupApprovalDelegated())) {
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

