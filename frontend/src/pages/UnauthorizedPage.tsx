import { Link } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { Button } from '../components/common/Button';
import { Card } from '../components/common/Card';
import { useAuth } from '../hooks/useAuth';
import { getDefaultRouteForRole } from '../utils/roleRouting';

export function UnauthorizedPage() {
  const { user } = useAuth();

  return (
    <div className="flex min-h-[70vh] items-center justify-center px-4 py-12">
      <Card className="max-w-md text-center">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-red-50 text-[#DC2626]">
          <ShieldAlert className="h-6 w-6" />
        </div>
        <h1 className="mt-4 font-display text-2xl font-bold text-[#1C1E24]">Access Denied (403)</h1>
        <p className="mt-2 text-sm text-[#6B7280]">
          Your current account role{user ? ` (${user.role})` : ''} does not have permission to view
          this portal.
        </p>
        <div className="mt-6 flex justify-center gap-3">
          <Link to={user ? getDefaultRouteForRole(user.role) : '/'}>
            <Button>Return to My Workspace</Button>
          </Link>
        </div>
      </Card>
    </div>
  );
}
