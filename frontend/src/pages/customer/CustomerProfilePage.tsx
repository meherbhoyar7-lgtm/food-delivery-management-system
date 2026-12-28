import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Calendar,
  CheckCircle2,
  Mail,
  MapPin,
  Package,
  Phone,
  RefreshCw,
  User as UserIcon,
} from 'lucide-react';
import { toast } from 'sonner';
import { Badge } from '../../components/common/Badge';
import { Button } from '../../components/common/Button';
import { Card } from '../../components/common/Card';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';
import { extractApiError } from '../../utils/apiError';
import { getDefaultRouteForRole, getRoleDisplayLabel } from '../../utils/roleRouting';

export function CustomerProfilePage() {
  const { user, refreshProfile } = useAuth();
  const { deliveryLocation } = useCart();
  const [refreshing, setRefreshing] = useState(false);

  if (!user) {
    return null;
  }

  const handleRefresh = async () => {
    setRefreshing(true);
    try {
      await refreshProfile();
      toast.success('Account details refreshed.');
    } catch (err) {
      toast.error(extractApiError(err, 'Failed to refresh profile.').message);
    } finally {
      setRefreshing(false);
    }
  };

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6 lg:px-8">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="font-display text-2xl font-bold text-[#1C1E24]">My Account</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Manage your personal profile, delivery location, and order history.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          {user.role !== 'CUSTOMER' ? (
            <Link to={getDefaultRouteForRole(user.role)}>
              <Button variant="secondary" size="sm">
                Open {getRoleDisplayLabel(user.role)} Dashboard
              </Button>
            </Link>
          ) : null}
          <Link to="/orders">
            <Button variant="outline" size="sm" leftIcon={<Package className="h-4 w-4" />}>
              Order History
            </Button>
          </Link>
          <Button
            variant="outline"
            size="sm"
            isLoading={refreshing}
            leftIcon={<RefreshCw className="h-4 w-4" />}
            onClick={handleRefresh}
          >
            Refresh Details
          </Button>
        </div>
      </div>

      <Card className="mt-6">
        <div className="flex flex-col gap-6 border-b border-[#EAE6DF] pb-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-[#FFF1EC] text-[#F45B27]">
              <UserIcon className="h-8 w-8" />
            </div>
            <div>
              <h2 className="font-display text-xl font-bold text-[#1C1E24]">{user.fullName}</h2>
              <p className="text-sm text-[#6B7280]">{user.email}</p>
              <div className="mt-2 flex flex-wrap items-center gap-2">
                <Badge tone="brand">{getRoleDisplayLabel(user.role)}</Badge>
                <Badge tone={user.active ? 'success' : 'danger'}>
                  <CheckCircle2 className="h-3 w-3" />
                  <span>{user.active ? 'Active' : 'Inactive'}</span>
                </Badge>
              </div>
            </div>
          </div>
        </div>

        <dl className="mt-6 grid gap-5 sm:grid-cols-2">
          <div className="flex items-start gap-3">
            <Mail className="mt-0.5 h-4 w-4 text-[#F45B27]" />
            <div>
              <dt className="text-xs font-medium text-[#6B7280]">Email Address</dt>
              <dd className="mt-0.5 text-sm font-semibold text-[#1C1E24]">{user.email}</dd>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Phone className="mt-0.5 h-4 w-4 text-[#F45B27]" />
            <div>
              <dt className="text-xs font-medium text-[#6B7280]">Phone Number</dt>
              <dd className="mt-0.5 text-sm font-semibold text-[#1C1E24]">{user.phoneNumber}</dd>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <MapPin className="mt-0.5 h-4 w-4 text-[#F45B27]" />
            <div>
              <dt className="text-xs font-medium text-[#6B7280]">Current Delivery Area</dt>
              <dd className="mt-0.5 text-sm font-semibold text-[#1C1E24]">{deliveryLocation}</dd>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Calendar className="mt-0.5 h-4 w-4 text-[#F45B27]" />
            <div>
              <dt className="text-xs font-medium text-[#6B7280]">Member Since</dt>
              <dd className="mt-0.5 text-sm font-semibold text-[#1C1E24]">
                {user.createdAt ? new Date(user.createdAt).toLocaleDateString() : 'N/A'}
              </dd>
            </div>
          </div>
        </dl>
      </Card>
    </div>
  );
}
