import { useState } from 'react';
import {
  Bike,
  Clock,
  DollarSign,
  LayoutDashboard,
  Mail,
  Map,
  PackageCheck,
  Phone,
  ShieldCheck,
} from 'lucide-react';
import { Badge } from '../../components/common/Badge';
import { Card } from '../../components/common/Card';
import { EmptyState } from '../../components/common/EmptyState';
import {
  DashboardSidebarLayout,
  type SidebarNavItem,
} from '../../components/layout/DashboardSidebarLayout';
import { useAuth } from '../../hooks/useAuth';

const NAV_ITEMS: SidebarNavItem[] = [
  { id: 'overview', label: 'Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
  { id: 'assigned', label: 'Assigned Deliveries', icon: <PackageCheck className="h-4 w-4" /> },
  { id: 'map', label: 'Route Map', icon: <Map className="h-4 w-4" /> },
  { id: 'history', label: 'Delivery History', icon: <Clock className="h-4 w-4" /> },
  { id: 'earnings', label: 'Earnings', icon: <DollarSign className="h-4 w-4" /> },
];

export function DeliveryDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');
  const [availableForShift, setAvailableForShift] = useState(true);

  return (
    <DashboardSidebarLayout
      portalTitle="Rider Hub"
      portalSubtitle="Delivery Operations"
      navItems={NAV_ITEMS}
      activeItemId={activeTab}
      onSelectItem={setActiveTab}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              Welcome, {user?.fullName}
            </h2>
            <p className="mt-1 text-sm text-[#64748B]">
              View your delivery partner profile and dispatch readiness.
            </p>
          </div>
          <div className="flex items-center gap-2.5">
            <Badge tone="brand">Delivery Partner</Badge>
            <button
              type="button"
              onClick={() => setAvailableForShift((prev) => !prev)}
              className={`rounded-full border px-3.5 py-1 text-xs font-bold transition cursor-pointer ${
                availableForShift
                  ? 'border-[#16A34A] bg-emerald-50 text-[#16A34A]'
                  : 'border-[#EAE6DF] bg-white text-[#64748B]'
              }`}
            >
              {availableForShift ? 'Shift Ready' : 'Off Duty'}
            </button>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <Card>
            <p className="text-xs font-medium text-[#64748B]">Active Assignments</p>
            <p className="mt-2 font-display text-2xl font-bold text-[#1C1E24]">0</p>
            <p className="mt-1 text-xs text-[#64748B]">Awaiting live dispatch module</p>
          </Card>
          <Card>
            <p className="text-xs font-medium text-[#64748B]">Completed Trips</p>
            <p className="mt-2 font-display text-2xl font-bold text-[#1C1E24]">0</p>
            <p className="mt-1 text-xs text-[#64748B]">Synced once order delivery activates</p>
          </Card>
          <Card>
            <p className="text-xs font-medium text-[#64748B]">Partner Status</p>
            <p className="mt-2 font-display text-2xl font-bold text-[#16A34A]">
              {user?.active ? 'Verified Active' : 'Inactive'}
            </p>
          </Card>
        </div>

        {activeTab === 'overview' ? (
          <Card>
            <h3 className="font-display text-base font-bold text-[#1C1E24]">Rider Credentials</h3>
            <dl className="mt-4 grid gap-4 sm:grid-cols-3">
              <div className="flex items-start gap-2.5">
                <Mail className="mt-0.5 h-4 w-4 text-[#F45B27]" />
                <div>
                  <dt className="text-xs text-[#64748B]">Email</dt>
                  <dd className="text-sm font-semibold text-[#1C1E24]">{user?.email}</dd>
                </div>
              </div>
              <div className="flex items-start gap-2.5">
                <Phone className="mt-0.5 h-4 w-4 text-[#F45B27]" />
                <div>
                  <dt className="text-xs text-[#64748B]">Phone</dt>
                  <dd className="text-sm font-semibold text-[#1C1E24]">{user?.phoneNumber}</dd>
                </div>
              </div>
              <div className="flex items-start gap-2.5">
                <ShieldCheck className="mt-0.5 h-4 w-4 text-[#16A34A]" />
                <div>
                  <dt className="text-xs text-[#64748B]">Role</dt>
                  <dd className="text-sm font-semibold text-[#1C1E24]">Delivery Partner</dd>
                </div>
              </div>
            </dl>
          </Card>
        ) : null}

        <EmptyState
          icon={<Bike className="h-6 w-6" />}
          title={NAV_ITEMS.find((i) => i.id === activeTab)?.label ?? 'Delivery Operations'}
          description="Live rider order dispatch, GPS routing, and payout ledger APIs are not yet enabled in the backend service."
        />
      </div>
    </DashboardSidebarLayout>
  );
}