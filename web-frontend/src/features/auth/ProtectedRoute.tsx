import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Spinner } from '../../shared/components/Spinner';
import { useAuth } from './AuthProvider';

/** Wraps every page except the login page: shows the page only to a signed-in user. */
export function ProtectedRoute() {
  const auth = useAuth();
  const location = useLocation();

  switch (auth.status) {
    case 'loading':
      return <Spinner />;
    case 'error':
      return <ErrorMessage error={auth.error} onRetry={auth.retry} />;
    case 'out':
      return <Navigate to="/login" replace state={{ from: location }} />;
    case 'in':
      return <Outlet />;
  }
}
