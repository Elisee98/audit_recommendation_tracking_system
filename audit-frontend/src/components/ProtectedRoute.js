import { Navigate } from 'react-router-dom';
import {
  getUserRole,
  getSignupApprovalDelegated,
  canUploadRecommendations,
  canAccessAdminFeatures,
  canAccessUserManagement,
  canSubmitDepartmentEvidence,
} from '../utils/roleUtils';

const ProtectedRoute = ({
  children,
  requireAdmin = false,
  requireUserManagement = false,
  requireUploadPermission = false,
  requireDepartmentEvidence = false,
}) => {
  const userRole = getUserRole();

  if (!userRole) return <Navigate to="/login" replace />;
  if (requireAdmin && !canAccessAdminFeatures(userRole)) return <Navigate to="/home" replace />;
  if (requireUserManagement && !canAccessUserManagement(userRole, getSignupApprovalDelegated())) return <Navigate to="/home" replace />;
  if (requireUploadPermission && !canUploadRecommendations(userRole)) return <Navigate to="/home" replace />;
  if (requireDepartmentEvidence && !canSubmitDepartmentEvidence(userRole)) return <Navigate to="/home" replace />;

  return children;
};

export default ProtectedRoute;

