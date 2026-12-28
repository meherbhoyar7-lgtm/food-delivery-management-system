import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  BarChart3,
  Bike,
  CheckCircle2,
  Database,
  LayoutDashboard,
  MapPin,
  ShieldCheck,
  Star,
  Store,
  Users,
  Utensils,
} from 'lucide-react';
import { authApi } from '../../api/auth.api';
import { foodItemApi } from '../../api/foodItem.api';
import { restaurantApi } from '../../api/restaurant.api';
import { Badge } from '../../components/common/Badge';
import { Card } from '../../components/common/Card';
import { EmptyState } from '../../components/common/EmptyState';
import { Skeleton } from '../../components/common/LoadingSkeleton';
import { SmartImage } from '../../components/common/SmartImage';
import {
  DashboardSidebarLayout,
  type SidebarNavItem,
} from '../../components/layout/DashboardSidebarLayout';
import { useAuth } from '../../hooks/useAuth';
import { formatCuisineTag, formatPrice } from '../../utils/foodVisuals';

const NAV_ITEMS: SidebarNavItem[] = [
  { id: 'overview', label: 'Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
  { id: 'restaurants', label: 'Restaurants', icon: <Store className="h-4 w-4" /> },
  { id: 'catalog', label: 'Dish Catalog', icon: <Utensils className="h-4 w-4" /> },
  { id: 'users', label: 'Users', icon: <Users className="h-4 w-4" /> },
  { id: 'partners', label: 'Delivery Partners', icon: <Bike className="h-4 w-4" /> },
  { id: 'analytics', label: 'Platform Health', icon: <BarChart3 className="h-4 w-4" /> },
];

export function AdminDashboardPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState('overview');

  const healthQuery = useQuery({
    queryKey: ['admin-health'],
    queryFn: authApi.getHealth,
    retry: 1,
  });

  const restaurantsQuery = useQuery({
    queryKey: ['admin-restaurants'],
    queryFn: () => restaurantApi.searchRestaurants({ keyword: '', page: 0, size: 50 }),
    retry: 1,
  });

  const foodQuery = useQuery({
    queryKey: ['admin-foods'],
    queryFn: () => foodItemApi.searchFoodItems({ keyword: '', page: 0, size: 20 }),
    retry: 1,
  });

  const sampleRestaurants = restaurantsQuery.data?.content ?? [];
  const openCountSample = sampleRestaurants.filter((r) => r.acceptingOrders).length;

  return (
    <DashboardSidebarLayout
      portalTitle="Operations Console"
      portalSubtitle="Platform Administration"
      navItems={NAV_ITEMS}
      activeItemId={activeTab}
      onSelectItem={setActiveTab}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              Platform Operations
            </h2>
            <p className="mt-1 text-sm text-[#64748B]">
              Signed in as <strong className="text-[#1C1E24]">{user?.fullName}</strong>
            </p>
          </div>
          <Badge tone="navy">Administrator</Badge>
        </div>

        {/* Live KPI Strip */}
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Card>
            <p className="text-xs font-medium text-[#64748B]">Active Partner Kitchens</p>
            {restaurantsQuery.isLoading ? (
              <Skeleton className="mt-2 h-8 w-20" />
            ) : (
              <p className="mt-2 font-display text-2xl font-bold text-[#1C1E24]">
                {restaurantsQuery.data?.totalElements ?? 0}
              </p>
            )}
          </Card>

          <Card>
            <p className="text-xs font-medium text-[#64748B]">Available Menu Dishes</p>
            {foodQuery.isLoading ? (
              <Skeleton className="mt-2 h-8 w-20" />
            ) : (
              <p className="mt-2 font-display text-2xl font-bold text-[#1C1E24]">
                {foodQuery.data?.totalElements ?? 0}
              </p>
            )}
          </Card>

          <Card>
            <p className="text-xs font-medium text-[#64748B]">Accepting Orders (Top 50)</p>
            <p className="mt-2 font-display text-2xl font-bold text-[#16A34A]">
              {openCountSample} / {sampleRestaurants.length}
            </p>
          </Card>

          <Card>
            <p className="text-xs font-medium text-[#64748B]">MongoDB Atlas Status</p>
            {healthQuery.isLoading ? (
              <Skeleton className="mt-2 h-8 w-24" />
            ) : healthQuery.data ? (
              <div className="mt-2 flex items-center gap-2">
                <CheckCircle2 className="h-5 w-5 text-[#16A34A]" />
                <span className="font-display text-lg font-bold text-[#16A34A]">
                  {healthQuery.data.databaseStatus} ({healthQuery.data.pingLatencyMs}ms)
                </span>
              </div>
            ) : (
              <p className="mt-2 text-sm font-semibold text-[#DC2626]">Unreachable</p>
            )}
          </Card>
        </div>

        {(activeTab === 'overview' || activeTab === 'restaurants') && (
          <Card>
            <div className="flex items-center justify-between gap-2">
              <h3 className="font-display text-base font-bold text-[#1C1E24]">
                Partner Kitchens Directory (Page 1 of{' '}
                {restaurantsQuery.data?.totalPages ?? 1})
              </h3>
              <span className="text-xs text-[#64748B]">
                Total: {restaurantsQuery.data?.totalElements ?? 0}
              </span>
            </div>
            <div className="mt-4 divide-y divide-[#F1EDE6]">
              {sampleRestaurants.slice(0, 12).map((r) => (
                <div key={r.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div className="flex min-w-0 items-center gap-3">
                    <div className="h-12 w-16 shrink-0 overflow-hidden rounded-xl bg-stone-100">
                      <SmartImage src={r.imageUrl} alt={r.restaurantName} accentSeed={r.id} />
                    </div>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-[#1C1E24]">
                        {r.restaurantName}
                      </p>
                      <p className="flex items-center gap-1 truncate text-xs text-[#64748B]">
                        <MapPin className="h-3 w-3 text-[#F45B27]" />
                        {r.address} · {r.cuisineTypes.slice(0, 2).map(formatCuisineTag).join(', ')}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-2 py-0.5 text-xs font-bold text-[#16A34A]">
                      <Star className="h-3 w-3 fill-[#16A34A]" />
                      {r.averageRating > 0 ? r.averageRating.toFixed(1) : 'New'}
                    </span>
                    <Badge tone={r.acceptingOrders ? 'success' : 'neutral'}>
                      {r.acceptingOrders ? 'Open' : 'Paused'}
                    </Badge>
                  </div>
                </div>
              ))}
            </div>
          </Card>
        )}

        {activeTab === 'catalog' && (
          <Card>
            <h3 className="font-display text-base font-bold text-[#1C1E24]">
              Active Catalog Sample
            </h3>
            <div className="mt-4 divide-y divide-[#F1EDE6]">
              {(foodQuery.data?.content ?? []).map((item) => (
                <div key={item.id} className="flex items-center justify-between gap-3 py-3">
                  <div className="flex min-w-0 items-center gap-3">
                    <div className="h-12 w-14 shrink-0 overflow-hidden rounded-xl bg-stone-100">
                      <SmartImage src={item.imageUrl} alt={item.name} accentSeed={item.id} />
                    </div>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-[#1C1E24]">{item.name}</p>
                      <p className="truncate text-xs text-[#64748B]">
                        {item.category} · {item.vegetarian ? 'Veg' : 'Non-Veg'} ·{' '}
                        {item.preparationTimeMinutes} min
                      </p>
                    </div>
                  </div>
                  <span className="font-display text-sm font-bold text-[#1C1E24]">
                    {formatPrice(item.price)}
                  </span>
                </div>
              ))}
            </div>
          </Card>
        )}

        {activeTab === 'analytics' && healthQuery.data && (
          <Card>
            <div className="flex items-center gap-2">
              <Database className="h-5 w-5 text-[#F45B27]" />
              <h3 className="font-display text-base font-bold text-[#1C1E24]">
                Live System Telemetry
              </h3>
            </div>
            <dl className="mt-4 grid gap-4 sm:grid-cols-3 text-sm">
              <div className="rounded-xl bg-[#FAF8F4] p-3">
                <dt className="text-xs text-[#64748B]">Application</dt>
                <dd className="mt-1 font-semibold text-[#1C1E24]">
                  {healthQuery.data.application}
                </dd>
              </div>
              <div className="rounded-xl bg-[#FAF8F4] p-3">
                <dt className="text-xs text-[#64748B]">MongoDB Database</dt>
                <dd className="mt-1 font-semibold text-[#1C1E24]">{healthQuery.data.database}</dd>
              </div>
              <div className="rounded-xl bg-[#FAF8F4] p-3">
                <dt className="text-xs text-[#64748B]">Ping Latency</dt>
                <dd className="mt-1 font-semibold text-[#16A34A]">
                  {healthQuery.data.pingLatencyMs} ms
                </dd>
              </div>
            </dl>
          </Card>
        )}

        {(activeTab === 'users' || activeTab === 'partners') && (
          <EmptyState
            icon={activeTab === 'users' ? <ShieldCheck className="h-6 w-6" /> : <Activity className="h-6 w-6" />}
            title={activeTab === 'users' ? 'User Governance API Unavailable' : 'Fleet Dispatch API Unavailable'}
            description="Admin user-listing and delivery-partner dispatch management endpoints have not yet been exposed by the Spring Boot backend."
          />
        )}
      </div>
    </DashboardSidebarLayout>
  );
}