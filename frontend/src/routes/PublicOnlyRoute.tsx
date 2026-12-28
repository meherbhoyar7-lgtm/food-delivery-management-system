import { Navigate, Outlet } from 'react-router-dom';
import { FullPageLoader } from '../components/common/LoadingSkeleton';
import { useAuth } from '../hooks/useAuth';
import { getDefaultRouteForRole } from '../utils/roleRouting';

export function PublicOnlyRoute() {
  const { user, isAuthenticated, isBootstrapping } = useAuth();

  if (isBootstrapping) {
    return <FullPageLoader />;
  }

  if (isAuthenticated && user) {
    return <Navigate to={getDefaultRouteForRole(user.role)} replace />;
  }

  return <Outlet />;
}
