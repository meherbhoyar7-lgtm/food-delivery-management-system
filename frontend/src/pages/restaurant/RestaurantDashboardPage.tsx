import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BarChart3,
  BookOpen,
  ChefHat,
  Clock,
  ExternalLink,
  LayoutDashboard,
  MapPin,
  Pencil,
  Plus,
  Search,
  Settings,
  ShoppingBag,
  Sparkles,
  Star,
  Store,
  Trash2,
  Utensils,
} from 'lucide-react';
import { toast } from 'sonner';
import { foodItemApi } from '../../api/foodItem.api';
import { menuApi } from '../../api/menu.api';
import { restaurantApi } from '../../api/restaurant.api';
import { Badge } from '../../components/common/Badge';
import { Button } from '../../components/common/Button';
import { Card } from '../../components/common/Card';
import { EmptyState } from '../../components/common/EmptyState';
import { Skeleton } from '../../components/common/LoadingSkeleton';
import { SmartImage } from '../../components/common/SmartImage';
import { VegBadge } from '../../components/common/VegBadge';
import {
  DashboardSidebarLayout,
  type SidebarNavItem,
} from '../../components/layout/DashboardSidebarLayout';
import {
  ConfirmActionModal,
  FoodItemFormModal,
  MenuFormModal,
  RestaurantFormModal,
} from '../../components/restaurant/PartnerModals';
import { useAuth } from '../../hooks/useAuth';
import type {
  FoodItemRequest,
  FoodItemResponse,
  MenuRequest,
  MenuResponse,
  RestaurantRequest,
  RestaurantResponse,
} from '../../types/api.types';
import { extractApiError } from '../../utils/apiError';
import { formatPrice, formatTimeDisplay } from '../../utils/foodVisuals';

const NAV_ITEMS: SidebarNavItem[] = [
  { id: 'overview', label: 'Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
  { id: 'restaurants', label: 'My Kitchens', icon: <Store className="h-4 w-4" /> },
  { id: 'menus', label: 'Menus', icon: <BookOpen className="h-4 w-4" /> },
  { id: 'catalog', label: 'Dish Catalog', icon: <Utensils className="h-4 w-4" /> },
  { id: 'orders', label: 'Orders', icon: <ShoppingBag className="h-4 w-4" /> },
  { id: 'analytics', label: 'Catalog Insights', icon: <BarChart3 className="h-4 w-4" /> },
  { id: 'settings', label: 'Partner Profile', icon: <Settings className="h-4 w-4" /> },
];

type PendingDelete =
  | { type: 'restaurant'; item: RestaurantResponse }
  | { type: 'menu'; item: MenuResponse }
  | { type: 'foodItem'; item: FoodItemResponse }
  | null;

export function RestaurantDashboardPage() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useState('overview');
  const [selectedRestaurantId, setSelectedRestaurantId] = useState<string>('');
  const [selectedMenuFilter, setSelectedMenuFilter] = useState<string>('ALL');
  const [dishSearch, setDishSearch] = useState('');
  const [kitchenSearch, setKitchenSearch] = useState('');

  // Modal state
  const [restaurantModalOpen, setRestaurantModalOpen] = useState(false);
  const [editingRestaurant, setEditingRestaurant] = useState<RestaurantResponse | null>(null);

  const [menuModalOpen, setMenuModalOpen] = useState(false);
  const [editingMenu, setEditingMenu] = useState<MenuResponse | null>(null);

  const [foodModalOpen, setFoodModalOpen] = useState(false);
  const [editingFood, setEditingFood] = useState<FoodItemResponse | null>(null);
  const [targetMenuIdForNewDish, setTargetMenuIdForNewDish] = useState<string>('');

  const [pendingDelete, setPendingDelete] = useState<PendingDelete>(null);

  // Owned kitchens
  const myRestaurantsQuery = useQuery({
    queryKey: ['partner', 'restaurants'],
    queryFn: () => restaurantApi.getMyRestaurants(0, 50),
  });

  const ownedRestaurants = useMemo(
    () => myRestaurantsQuery.data?.content ?? [],
    [myRestaurantsQuery.data],
  );

  const activeRestaurant = useMemo(() => {
    if (ownedRestaurants.length === 0) {
      return null;
    }
    return (
      ownedRestaurants.find((r) => r.id === selectedRestaurantId) ??
      ownedRestaurants[0]
    );
  }, [ownedRestaurants, selectedRestaurantId]);

  const effectiveRestaurantId = activeRestaurant?.id ?? '';

  // Menus for active kitchen
  const menusQuery = useQuery({
    queryKey: ['partner', 'menus', effectiveRestaurantId],
    queryFn: () => menuApi.getMenusByRestaurant(effectiveRestaurantId),
    enabled: Boolean(effectiveRestaurantId),
  });

  // Dishes for active kitchen
  const itemsQuery = useQuery({
    queryKey: ['partner', 'items', effectiveRestaurantId],
    queryFn: () => foodItemApi.getItemsByRestaurant(effectiveRestaurantId, 0, 50),
    enabled: Boolean(effectiveRestaurantId),
  });

  const menus = useMemo(() => menusQuery.data ?? [], [menusQuery.data]);
  const foodItems = useMemo(() => itemsQuery.data?.content ?? [], [itemsQuery.data]);

  const invalidatePartnerQueries = async (restaurantId?: string) => {
    await queryClient.invalidateQueries({ queryKey: ['partner', 'restaurants'] });
    await queryClient.invalidateQueries({ queryKey: ['restaurants'] });
    if (restaurantId) {
      await queryClient.invalidateQueries({ queryKey: ['partner', 'menus', restaurantId] });
      await queryClient.invalidateQueries({ queryKey: ['partner', 'items', restaurantId] });
      await queryClient.invalidateQueries({ queryKey: ['restaurant', restaurantId] });
    }
  };

  // Mutations
  const toggleOrdersMutation = useMutation({
    mutationFn: ({ id, acceptingOrders }: { id: string; acceptingOrders: boolean }) =>
      restaurantApi.updateAcceptingOrders(id, acceptingOrders),
    onSuccess: async (updated) => {
      await invalidatePartnerQueries(updated.id);
      toast.success(
        updated.acceptingOrders
          ? `${updated.restaurantName} is now accepting orders`
          : `${updated.restaurantName} paused new orders`,
      );
    },
    onError: (err) => {
      toast.error(extractApiError(err, 'Unable to update order status').message);
    },
  });

  const toggleItemAvailabilityMutation = useMutation({
    mutationFn: ({ id, available }: { id: string; available: boolean }) =>
      foodItemApi.updateAvailability(id, available),
    onSuccess: async (updated) => {
      await invalidatePartnerQueries(updated.restaurantId);
      toast.success(updated.available ? `${updated.name} marked available` : `${updated.name} marked out of stock`);
    },
    onError: (err) => {
      toast.error(extractApiError(err, 'Unable to update dish availability').message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: async (target: NonNullable<PendingDelete>) => {
      if (target.type === 'restaurant') {
        await restaurantApi.deleteRestaurant(target.item.id);
      } else if (target.type === 'menu') {
        await menuApi.deleteMenu(target.item.id);
      } else {
        await foodItemApi.deleteFoodItem(target.item.id);
      }
    },
    onSuccess: async () => {
      await invalidatePartnerQueries(effectiveRestaurantId);
      toast.success('Removed successfully');
      setPendingDelete(null);
    },
    onError: (err) => {
      toast.error(extractApiError(err, 'Could not complete removal').message);
    },
  });

  // Handlers
  const handleSaveRestaurant = async (payload: RestaurantRequest) => {
    if (editingRestaurant) {
      const updated = await restaurantApi.updateRestaurant(editingRestaurant.id, payload);
      setSelectedRestaurantId(updated.id);
      await invalidatePartnerQueries(updated.id);
      toast.success('Kitchen details updated');
    } else {
      const created = await restaurantApi.createRestaurant(payload);
      setSelectedRestaurantId(created.id);
      await invalidatePartnerQueries(created.id);
      toast.success('New kitchen created');
    }
  };

  const handleSaveMenu = async (payload: MenuRequest) => {
    if (!effectiveRestaurantId) {
      return;
    }
    if (editingMenu) {
      await menuApi.updateMenu(editingMenu.id, payload);
      toast.success('Menu section updated');
    } else {
      await menuApi.createMenu(effectiveRestaurantId, payload);
      toast.success('Menu section created');
    }
    await invalidatePartnerQueries(effectiveRestaurantId);
  };

  const handleSaveFoodItem = async (payload: FoodItemRequest) => {
    if (editingFood) {
      await foodItemApi.updateFoodItem(editingFood.id, payload);
      toast.success('Dish updated');
    } else {
      const menuId = targetMenuIdForNewDish || menus[0]?.id;
      if (!menuId) {
        toast.error('Please create a menu section before adding dishes.');
        return;
      }
      await foodItemApi.createFoodItem(menuId, payload);
      toast.success('New dish added to menu');
    }
    await invalidatePartnerQueries(effectiveRestaurantId);
  };

  const filteredKitchens = useMemo(() => {
    if (!kitchenSearch.trim()) {
      return ownedRestaurants;
    }
    const q = kitchenSearch.trim().toLowerCase();
    return ownedRestaurants.filter(
      (r) =>
        r.restaurantName.toLowerCase().includes(q) ||
        r.address.toLowerCase().includes(q) ||
        r.cuisineTypes.some((c) => c.toLowerCase().includes(q)),
    );
  }, [ownedRestaurants, kitchenSearch]);

  const dishCountByMenu = useMemo(() => {
    const counts = new Map<string, number>();
    foodItems.forEach((item) => {
      counts.set(item.menuId, (counts.get(item.menuId) ?? 0) + 1);
    });
    return counts;
  }, [foodItems]);

  const filteredDishes = useMemo(() => {
    const q = dishSearch.trim().toLowerCase();
    return foodItems.filter((item) => {
      if (selectedMenuFilter !== 'ALL' && item.menuId !== selectedMenuFilter) {
        return false;
      }
      if (!q) {
        return true;
      }
      return (
        item.name.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q) ||
        (item.description || '').toLowerCase().includes(q)
      );
    });
  }, [foodItems, selectedMenuFilter, dishSearch]);

  // Catalog insights derived strictly from real database records
  const catalogStats = useMemo(() => {
    const total = foodItems.length;
    const vegCount = foodItems.filter((f) => f.vegetarian).length;
    const availableCount = foodItems.filter((f) => f.available).length;
    const avgPrice = total > 0 ? foodItems.reduce((sum, f) => sum + f.price, 0) / total : 0;
    const avgPrep =
      total > 0 ? foodItems.reduce((sum, f) => sum + f.preparationTimeMinutes, 0) / total : 0;

    const categoryBreakdown = new Map<string, number>();
    foodItems.forEach((item) => {
      categoryBreakdown.set(item.category, (categoryBreakdown.get(item.category) ?? 0) + 1);
    });

    return {
      total,
      vegCount,
      nonVegCount: total - vegCount,
      availableCount,
      avgPrice,
      avgPrep,
      categories: Array.from(categoryBreakdown.entries()).sort((a, b) => b[1] - a[1]),
    };
  }, [foodItems]);

  const renderKitchenSelector = () => {
    if (ownedRestaurants.length === 0) {
      return null;
    }
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#EAE6DF] bg-white px-4 py-3 shadow-2xs">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#FFF1EC] text-[#F45B27]">
            <ChefHat className="h-5 w-5" />
          </div>
          <div>
            <label htmlFor="active-kitchen-select" className="block text-[11px] font-semibold uppercase tracking-wide text-[#64748B]">
              Active Kitchen Context
            </label>
            <select
              id="active-kitchen-select"
              value={effectiveRestaurantId}
              onChange={(e) => {
                setSelectedRestaurantId(e.target.value);
                setSelectedMenuFilter('ALL');
              }}
              className="mt-0.5 bg-transparent font-display text-sm font-bold text-[#1C1E24] focus:outline-none cursor-pointer"
            >
              {ownedRestaurants.map((rest) => (
                <option key={rest.id} value={rest.id}>
                  {rest.restaurantName}
                </option>
              ))}
            </select>
          </div>
        </div>

        {activeRestaurant ? (
          <div className="flex flex-wrap items-center gap-2">
            <Badge tone={activeRestaurant.acceptingOrders ? 'success' : 'warning'}>
              {activeRestaurant.acceptingOrders ? 'Accepting Orders' : 'Paused'}
            </Badge>
            <Link
              to={`/restaurants/${activeRestaurant.id}`}
              className="inline-flex items-center gap-1 rounded-xl border border-[#EAE6DF] px-3 py-1.5 text-xs font-semibold text-[#1C1E24] hover:border-[#F45B27]/40 hover:text-[#F45B27]"
            >
              <span>Public Storefront</span>
              <ExternalLink className="h-3.5 w-3.5" />
            </Link>
          </div>
        ) : null}
      </div>
    );
  };

  return (
    <DashboardSidebarLayout
      portalTitle="Partner Studio"
      portalSubtitle="Kitchen & Menu Operations"
      navItems={NAV_ITEMS}
      activeItemId={activeTab}
      onSelectItem={setActiveTab}
    >
      <div className="space-y-6">
        {/* Header Bar */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              {user?.fullName ? `Welcome, ${user.fullName}` : 'Restaurant Partner Studio'}
            </h2>
            <p className="mt-1 text-sm text-[#64748B]">
              Manage your live CraveRoute kitchens, seasonal menus, dish pricing, and stock status.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <Button
              size="sm"
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => {
                setEditingRestaurant(null);
                setRestaurantModalOpen(true);
              }}
            >
              Add Kitchen
            </Button>
          </div>
        </div>

        {renderKitchenSelector()}

        {/* OVERVIEW TAB */}
        {activeTab === 'overview' ? (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Your Kitchens</p>
                <p className="mt-2 font-display text-3xl font-extrabold text-[#1C1E24]">
                  {ownedRestaurants.length}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">
                  {ownedRestaurants.filter((r) => r.acceptingOrders).length} accepting orders now
                </p>
              </Card>
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Menus in Selected Kitchen</p>
                <p className="mt-2 font-display text-3xl font-extrabold text-[#F45B27]">
                  {menus.length}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">
                  {menus.filter((m) => m.active).length} active on storefront
                </p>
              </Card>
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Catalog Dishes</p>
                <p className="mt-2 font-display text-3xl font-extrabold text-[#1C1E24]">
                  {itemsQuery.data?.totalElements ?? foodItems.length}
                </p>
                <p className="mt-1 text-xs text-[#16A34A]">
                  {catalogStats.availableCount} marked available
                </p>
              </Card>
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Kitchen Rating</p>
                <p className="mt-2 flex items-center gap-1.5 font-display text-3xl font-extrabold text-[#1C1E24]">
                  <span>{activeRestaurant ? activeRestaurant.averageRating.toFixed(1) : '—'}</span>
                  <Star className="h-5 w-5 fill-[#16A34A] text-[#16A34A]" />
                </p>
                <p className="mt-1 truncate text-xs text-[#64748B]">
                  {activeRestaurant?.restaurantName ?? 'No kitchen selected'}
                </p>
              </Card>
            </div>

            {myRestaurantsQuery.isLoading ? (
              <div className="grid gap-4 sm:grid-cols-2">
                <Skeleton className="h-44 rounded-2xl" />
                <Skeleton className="h-44 rounded-2xl" />
              </div>
            ) : activeRestaurant ? (
              <Card>
                <div className="grid gap-5 md:grid-cols-12">
                  <div className="h-48 overflow-hidden rounded-2xl border border-[#EAE6DF] md:col-span-4">
                    <SmartImage
                      src={activeRestaurant.imageUrl}
                      alt={activeRestaurant.restaurantName}
                      fallbackLabel={activeRestaurant.restaurantName}
                      accentSeed={activeRestaurant.id}
                    />
                  </div>
                  <div className="flex flex-col justify-between md:col-span-8">
                    <div>
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <h3 className="font-display text-xl font-bold text-[#1C1E24]">
                            {activeRestaurant.restaurantName}
                          </h3>
                          <p className="mt-1 flex items-center gap-1.5 text-sm text-[#64748B]">
                            <MapPin className="h-4 w-4 text-[#F45B27]" />
                            <span>{activeRestaurant.address}</span>
                          </p>
                        </div>
                        <button
                          type="button"
                          disabled={toggleOrdersMutation.isPending}
                          onClick={() =>
                            toggleOrdersMutation.mutate({
                              id: activeRestaurant.id,
                              acceptingOrders: !activeRestaurant.acceptingOrders,
                            })
                          }
                          className={`rounded-full px-3.5 py-1.5 text-xs font-bold transition cursor-pointer ${
                            activeRestaurant.acceptingOrders
                              ? 'bg-[#16A34A] text-white hover:bg-[#13883d]'
                              : 'bg-amber-100 text-amber-800 hover:bg-amber-200'
                          }`}
                        >
                          {activeRestaurant.acceptingOrders ? 'Live: Accepting Orders' : 'Paused: Click to Resume'}
                        </button>
                      </div>
                      <p className="mt-3 text-sm text-[#6B7280]">{activeRestaurant.description}</p>
                      <div className="mt-3 flex flex-wrap gap-1.5">
                        {activeRestaurant.cuisineTypes.map((cuisine) => (
                          <Badge key={cuisine} tone="neutral">
                            {cuisine}
                          </Badge>
                        ))}
                        <Badge tone="neutral">
                          <Clock className="h-3 w-3" />
                          <span>
                            {formatTimeDisplay(activeRestaurant.openingTime)} –{' '}
                            {formatTimeDisplay(activeRestaurant.closingTime)}
                          </span>
                        </Badge>
                      </div>
                    </div>

                    <div className="mt-5 flex flex-wrap gap-2.5">
                      <Button
                        size="sm"
                        variant="outline"
                        leftIcon={<Pencil className="h-3.5 w-3.5" />}
                        onClick={() => {
                          setEditingRestaurant(activeRestaurant);
                          setRestaurantModalOpen(true);
                        }}
                      >
                        Edit Kitchen
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        leftIcon={<BookOpen className="h-3.5 w-3.5" />}
                        onClick={() => setActiveTab('menus')}
                      >
                        Manage Menus ({menus.length})
                      </Button>
                      <Button
                        size="sm"
                        leftIcon={<Plus className="h-3.5 w-3.5" />}
                        onClick={() => {
                          setEditingFood(null);
                          setTargetMenuIdForNewDish(menus[0]?.id ?? '');
                          setFoodModalOpen(true);
                        }}
                        disabled={menus.length === 0}
                      >
                        Quick Add Dish
                      </Button>
                    </div>
                  </div>
                </div>
              </Card>
            ) : (
              <EmptyState
                icon={<Store className="h-6 w-6" />}
                title="No kitchens registered under this account yet"
                description="Register your first kitchen to create menus and showcase dishes on CraveRoute."
                action={
                  <Button
                    onClick={() => {
                      setEditingRestaurant(null);
                      setRestaurantModalOpen(true);
                    }}
                  >
                    Register Your First Kitchen
                  </Button>
                }
              />
            )}
          </>
        ) : null}

        {/* MY KITCHENS TAB */}
        {activeTab === 'restaurants' ? (
          <Card>
            <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-bold text-[#1C1E24]">All Owned Kitchens</h3>
                <p className="text-xs text-[#64748B]">
                  {ownedRestaurants.length} kitchens registered on your account
                </p>
              </div>
              <div className="relative w-full sm:w-64">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
                <input
                  type="text"
                  value={kitchenSearch}
                  onChange={(e) => setKitchenSearch(e.target.value)}
                  placeholder="Filter your kitchens..."
                  className="h-9 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] pl-9 pr-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                />
              </div>
            </div>

            {filteredKitchens.length === 0 ? (
              <EmptyState
                icon={<Store className="h-6 w-6" />}
                title="No matching kitchens"
                description="Create a kitchen or adjust your search query."
              />
            ) : (
              <div className="grid gap-4 md:grid-cols-2">
                {filteredKitchens.map((rest) => (
                  <div
                    key={rest.id}
                    className={`flex flex-col justify-between rounded-2xl border p-4 transition ${
                      rest.id === effectiveRestaurantId
                        ? 'border-[#F45B27] bg-[#FFF8F5]'
                        : 'border-[#EAE6DF] bg-[#FAF8F4]/60'
                    }`}
                  >
                    <div className="flex gap-3.5">
                      <div className="h-20 w-24 shrink-0 overflow-hidden rounded-xl border border-[#EAE6DF]">
                        <SmartImage
                          src={rest.imageUrl}
                          alt={rest.restaurantName}
                          fallbackLabel={rest.restaurantName}
                          accentSeed={rest.id}
                        />
                      </div>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-start justify-between gap-2">
                          <h4 className="truncate font-display text-base font-bold text-[#1C1E24]">
                            {rest.restaurantName}
                          </h4>
                          <Badge tone={rest.acceptingOrders ? 'success' : 'warning'}>
                            {rest.acceptingOrders ? 'Open' : 'Paused'}
                          </Badge>
                        </div>
                        <p className="mt-0.5 truncate text-xs text-[#64748B]">{rest.address}</p>
                        <p className="mt-1 truncate text-xs font-medium text-[#1C1E24]">
                          {rest.cuisineTypes.join(' • ')}
                        </p>
                      </div>
                    </div>

                    <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#EAE6DF] pt-3">
                      <div className="flex flex-wrap gap-1.5">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            setSelectedRestaurantId(rest.id);
                            setActiveTab('catalog');
                          }}
                        >
                          Open Dishes
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Pencil className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setEditingRestaurant(rest);
                            setRestaurantModalOpen(true);
                          }}
                        >
                          Edit
                        </Button>
                      </div>

                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            toggleOrdersMutation.mutate({
                              id: rest.id,
                              acceptingOrders: !rest.acceptingOrders,
                            })
                          }
                          className="text-xs font-semibold text-[#F45B27] hover:underline cursor-pointer"
                        >
                          {rest.acceptingOrders ? 'Pause' : 'Go Live'}
                        </button>
                        <button
                          type="button"
                          onClick={() => setPendingDelete({ type: 'restaurant', item: rest })}
                          aria-label={`Deactivate ${rest.restaurantName}`}
                          className="rounded-lg p-1.5 text-[#64748B] hover:bg-red-50 hover:text-[#DC2626] cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        ) : null}

        {/* MENUS TAB */}
        {activeTab === 'menus' ? (
          <Card>
            <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-bold text-[#1C1E24]">
                  Menu Sections {activeRestaurant ? `— ${activeRestaurant.restaurantName}` : ''}
                </h3>
                <p className="text-xs text-[#64748B]">
                  Organize dishes into customer-browsable sections.
                </p>
              </div>
              <Button
                size="sm"
                leftIcon={<Plus className="h-4 w-4" />}
                disabled={!activeRestaurant}
                onClick={() => {
                  setEditingMenu(null);
                  setMenuModalOpen(true);
                }}
              >
                New Menu Section
              </Button>
            </div>

            {menusQuery.isLoading ? (
              <div className="grid gap-3 sm:grid-cols-2">
                <Skeleton className="h-28 rounded-2xl" />
                <Skeleton className="h-28 rounded-2xl" />
              </div>
            ) : menus.length === 0 ? (
              <EmptyState
                icon={<BookOpen className="h-6 w-6" />}
                title="No menus created yet"
                description="Add a menu section like Signature Dishes or Desserts to start adding items."
                action={
                  activeRestaurant ? (
                    <Button
                      onClick={() => {
                        setEditingMenu(null);
                        setMenuModalOpen(true);
                      }}
                    >
                      Create First Menu
                    </Button>
                  ) : undefined
                }
              />
            ) : (
              <div className="grid gap-4 md:grid-cols-2">
                {menus.map((menu) => (
                  <div
                    key={menu.id}
                    className="flex flex-col justify-between rounded-2xl border border-[#EAE6DF] bg-[#FAF8F4]/70 p-4"
                  >
                    <div>
                      <div className="flex items-start justify-between gap-2">
                        <h4 className="font-display text-base font-bold text-[#1C1E24]">
                          {menu.menuName}
                        </h4>
                        <Badge tone={menu.active ? 'success' : 'neutral'}>
                          {menu.active ? 'Active' : 'Hidden'}
                        </Badge>
                      </div>
                      <p className="mt-1 text-xs text-[#64748B]">
                        {menu.description || 'No description'}
                      </p>
                      <p className="mt-2.5 text-xs font-semibold text-[#1C1E24]">
                        {dishCountByMenu.get(menu.id) ?? 0} dishes assigned
                      </p>
                    </div>

                    <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#EAE6DF] pt-3">
                      <div className="flex gap-2">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            setSelectedMenuFilter(menu.id);
                            setActiveTab('catalog');
                          }}
                        >
                          Manage Dishes
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Plus className="h-3.5 w-3.5" />}
                          onClick={() => {
                            setEditingFood(null);
                            setTargetMenuIdForNewDish(menu.id);
                            setFoodModalOpen(true);
                          }}
                        >
                          Add Dish
                        </Button>
                      </div>

                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            setEditingMenu(menu);
                            setMenuModalOpen(true);
                          }}
                          aria-label={`Edit ${menu.menuName}`}
                          className="rounded-lg p-1.5 text-[#64748B] hover:bg-white hover:text-[#1C1E24] cursor-pointer"
                        >
                          <Pencil className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setPendingDelete({ type: 'menu', item: menu })}
                          aria-label={`Delete ${menu.menuName}`}
                          className="rounded-lg p-1.5 text-[#64748B] hover:bg-red-50 hover:text-[#DC2626] cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        ) : null}

        {/* DISH CATALOG TAB */}
        {activeTab === 'catalog' ? (
          <Card>
            <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-bold text-[#1C1E24]">
                  Dish Catalog {activeRestaurant ? `— ${activeRestaurant.restaurantName}` : ''}
                </h3>
                <p className="text-xs text-[#64748B]">
                  {filteredDishes.length} dishes shown • toggle availability, edit prices, or add items.
                </p>
              </div>
              <Button
                size="sm"
                leftIcon={<Plus className="h-4 w-4" />}
                disabled={menus.length === 0}
                onClick={() => {
                  setEditingFood(null);
                  setTargetMenuIdForNewDish(
                    selectedMenuFilter !== 'ALL' ? selectedMenuFilter : (menus[0]?.id ?? ''),
                  );
                  setFoodModalOpen(true);
                }}
              >
                Add Dish
              </Button>
            </div>

            <div className="mb-5 flex flex-wrap items-center gap-3">
              <div className="relative flex-1 min-w-[200px]">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
                <input
                  type="text"
                  value={dishSearch}
                  onChange={(e) => setDishSearch(e.target.value)}
                  placeholder="Search dishes or categories..."
                  className="h-9 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] pl-9 pr-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                />
              </div>
              <select
                value={selectedMenuFilter}
                onChange={(e) => setSelectedMenuFilter(e.target.value)}
                aria-label="Filter by menu section"
                className="h-9 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-xs font-semibold text-[#1C1E24] focus:border-[#F45B27] focus:outline-none cursor-pointer"
              >
                <option value="ALL">All Menu Sections ({foodItems.length})</option>
                {menus.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.menuName} ({dishCountByMenu.get(m.id) ?? 0})
                  </option>
                ))}
              </select>
            </div>

            {itemsQuery.isLoading ? (
              <div className="grid gap-3 md:grid-cols-2">
                <Skeleton className="h-32 rounded-2xl" />
                <Skeleton className="h-32 rounded-2xl" />
              </div>
            ) : filteredDishes.length === 0 ? (
              <EmptyState
                icon={<Utensils className="h-6 w-6" />}
                title="No dishes match this view"
                description={
                  menus.length === 0
                    ? 'Create at least one menu section first before adding dishes.'
                    : 'Add a dish or clear your filter to view all menu items.'
                }
              />
            ) : (
              <div className="grid gap-3.5 md:grid-cols-2">
                {filteredDishes.map((dish) => (
                  <div
                    key={dish.id}
                    className="flex gap-3.5 rounded-2xl border border-[#EAE6DF] bg-white p-3.5 transition hover:border-[#F45B27]/35"
                  >
                    <div className="h-24 w-24 shrink-0 overflow-hidden rounded-xl border border-[#EAE6DF]">
                      <SmartImage
                        src={dish.imageUrl}
                        alt={dish.name}
                        fallbackLabel={dish.name}
                        accentSeed={dish.id}
                        className={!dish.available ? 'grayscale opacity-70' : ''}
                      />
                    </div>
                    <div className="flex min-w-0 flex-1 flex-col justify-between">
                      <div>
                        <div className="flex items-start justify-between gap-2">
                          <div className="flex items-center gap-1.5 min-w-0">
                            <VegBadge vegetarian={dish.vegetarian} />
                            <h4 className="truncate font-display text-sm font-bold text-[#1C1E24]">
                              {dish.name}
                            </h4>
                          </div>
                          <span className="shrink-0 font-display text-sm font-extrabold text-[#1C1E24]">
                            {formatPrice(dish.price)}
                          </span>
                        </div>
                        <p className="mt-0.5 text-[11px] font-medium text-[#64748B]">
                          {dish.category} • {dish.preparationTimeMinutes} min prep
                        </p>
                      </div>

                      <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2">
                        <button
                          type="button"
                          disabled={toggleItemAvailabilityMutation.isPending}
                          onClick={() =>
                            toggleItemAvailabilityMutation.mutate({
                              id: dish.id,
                              available: !dish.available,
                            })
                          }
                          className={`rounded-full px-2.5 py-0.5 text-[11px] font-bold transition cursor-pointer ${
                            dish.available
                              ? 'bg-emerald-50 text-[#16A34A] hover:bg-emerald-100'
                              : 'bg-stone-200 text-[#64748B] hover:bg-stone-300'
                          }`}
                        >
                          {dish.available ? 'In Stock' : 'Out of Stock'}
                        </button>

                        <div className="flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => {
                              setEditingFood(dish);
                              setFoodModalOpen(true);
                            }}
                            aria-label={`Edit ${dish.name}`}
                            className="rounded-lg p-1.5 text-[#64748B] hover:bg-[#FAF8F4] hover:text-[#1C1E24] cursor-pointer"
                          >
                            <Pencil className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => setPendingDelete({ type: 'foodItem', item: dish })}
                            aria-label={`Remove ${dish.name}`}
                            className="rounded-lg p-1.5 text-[#64748B] hover:bg-red-50 hover:text-[#DC2626] cursor-pointer"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        ) : null}

        {/* ORDERS TAB (HONEST PREVIEW) */}
        {activeTab === 'orders' ? (
          <EmptyState
            icon={<ShoppingBag className="h-6 w-6" />}
            title="Live Kitchen Order Queue Coming Soon"
            description="Customer order submission, live prep tickets, and kitchen accept/ready workflows are not yet enabled in the backend API. Your kitchen open/paused toggles and menu updates sync live with customer discovery."
          />
        ) : null}

        {/* CATALOG INSIGHTS TAB */}
        {activeTab === 'analytics' ? (
          <div className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-3">
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Pure Veg Ratio</p>
                <p className="mt-2 font-display text-2xl font-extrabold text-[#16A34A]">
                  {catalogStats.total > 0
                    ? `${Math.round((catalogStats.vegCount / catalogStats.total) * 100)}%`
                    : '—'}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">
                  {catalogStats.vegCount} veg • {catalogStats.nonVegCount} non-veg dishes
                </p>
              </Card>
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Average Dish Price</p>
                <p className="mt-2 font-display text-2xl font-extrabold text-[#1C1E24]">
                  {catalogStats.total > 0 ? formatPrice(catalogStats.avgPrice) : '—'}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">Computed from current MongoDB items</p>
              </Card>
              <Card>
                <p className="text-xs font-medium text-[#64748B]">Average Prep Time</p>
                <p className="mt-2 font-display text-2xl font-extrabold text-[#F45B27]">
                  {catalogStats.total > 0 ? `${Math.round(catalogStats.avgPrep)} mins` : '—'}
                </p>
                <p className="mt-1 text-xs text-[#64748B]">Estimated preparation across dishes</p>
              </Card>
            </div>

            <Card>
              <div className="flex items-center gap-2">
                <Sparkles className="h-4 w-4 text-[#F45B27]" />
                <h3 className="font-display text-base font-bold text-[#1C1E24]">
                  Category Distribution ({activeRestaurant?.restaurantName ?? 'Selected Kitchen'})
                </h3>
              </div>
              {catalogStats.categories.length === 0 ? (
                <p className="mt-3 text-sm text-[#64748B]">No dishes added to analyze yet.</p>
              ) : (
                <div className="mt-4 space-y-3">
                  {catalogStats.categories.map(([cat, count]) => {
                    const pct = Math.round((count / catalogStats.total) * 100);
                    return (
                      <div key={cat}>
                        <div className="mb-1 flex justify-between text-xs font-semibold text-[#1C1E24]">
                          <span>{cat}</span>
                          <span className="text-[#64748B]">
                            {count} items ({pct}%)
                          </span>
                        </div>
                        <div className="h-2 overflow-hidden rounded-full bg-[#FAF8F4]">
                          <div
                            className="h-full rounded-full bg-[#F45B27]"
                            style={{ width: `${pct}%` }}
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </Card>
          </div>
        ) : null}

        {/* PARTNER PROFILE TAB */}
        {activeTab === 'settings' ? (
          <Card>
            <h3 className="font-display text-lg font-bold text-[#1C1E24]">Partner Account Details</h3>
            <dl className="mt-4 grid gap-4 sm:grid-cols-2">
              <div className="rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] p-3.5">
                <dt className="text-xs font-medium text-[#64748B]">Partner Name</dt>
                <dd className="mt-1 text-sm font-bold text-[#1C1E24]">{user?.fullName}</dd>
              </div>
              <div className="rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] p-3.5">
                <dt className="text-xs font-medium text-[#64748B]">Email</dt>
                <dd className="mt-1 text-sm font-bold text-[#1C1E24]">{user?.email}</dd>
              </div>
              <div className="rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] p-3.5">
                <dt className="text-xs font-medium text-[#64748B]">Phone</dt>
                <dd className="mt-1 text-sm font-bold text-[#1C1E24]">{user?.phoneNumber}</dd>
              </div>
              <div className="rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] p-3.5">
                <dt className="text-xs font-medium text-[#64748B]">Account Status</dt>
                <dd className="mt-1 text-sm font-bold text-[#16A34A]">
                  {user?.active ? 'Verified Restaurant Partner' : 'Inactive'}
                </dd>
              </div>
            </dl>
          </Card>
        ) : null}
      </div>

      {/* CRUD Modals */}
      <RestaurantFormModal
        open={restaurantModalOpen}
        initial={editingRestaurant}
        onClose={() => {
          setRestaurantModalOpen(false);
          setEditingRestaurant(null);
        }}
        onSubmit={handleSaveRestaurant}
      />

      <MenuFormModal
        open={menuModalOpen}
        initial={editingMenu}
        onClose={() => {
          setMenuModalOpen(false);
          setEditingMenu(null);
        }}
        onSubmit={handleSaveMenu}
      />

      <FoodItemFormModal
        open={foodModalOpen}
        initial={editingFood}
        onClose={() => {
          setFoodModalOpen(false);
          setEditingFood(null);
        }}
        onSubmit={handleSaveFoodItem}
      />

      <ConfirmActionModal
        open={Boolean(pendingDelete)}
        title={
          pendingDelete?.type === 'restaurant'
            ? `Deactivate ${pendingDelete.item.restaurantName}?`
            : pendingDelete?.type === 'menu'
              ? `Remove ${pendingDelete.item.menuName}?`
              : pendingDelete?.type === 'foodItem'
                ? `Remove ${pendingDelete.item.name}?`
                : 'Confirm removal'
        }
        description={
          pendingDelete?.type === 'restaurant'
            ? 'This marks the kitchen inactive so customers will no longer see it on the storefront.'
            : pendingDelete?.type === 'menu'
              ? 'Dishes assigned to this menu may also be hidden or deactivated.'
              : 'This dish will be deactivated and removed from your active catalog.'
        }
        confirmLabel="Remove"
        loading={deleteMutation.isPending}
        onCancel={() => setPendingDelete(null)}
        onConfirm={() => {
          if (pendingDelete) {
            return deleteMutation.mutateAsync(pendingDelete);
          }
          return undefined;
        }}
      />
    </DashboardSidebarLayout>
  );
}
