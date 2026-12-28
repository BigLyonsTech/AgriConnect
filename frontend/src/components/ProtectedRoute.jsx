import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../features/auth/AuthContext';
import { PLATFORM_ADMIN } from '../utils/roles';

/** Requires a session and, if `roles` is given, one of those roles. */
export default function ProtectedRoute({ children, roles }) {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }
  if (user?.role === PLATFORM_ADMIN && !roles?.includes(PLATFORM_ADMIN)) {
    return <Navigate to="/disputes" replace />;
  }
  if (roles && !roles.includes(user?.role)) {
    return <Navigate to="/dashboard" replace />;
  }

  return children;
}
