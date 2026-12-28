import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  ArrowLeft,
  ArrowUpDown,
  Clock,
  MapPin,
  Phone,
  Search,
  ShoppingBag,
  Star,
  Store,
  Utensils,
} from 'lucide-react';
import { foodItemApi } from '../../api/foodItem.api';
import { menuApi } from '../../api/menu.api';
import { restaurantApi } from '../../api/restaurant.api';
import { FoodItemCard } from '../../components/cards/FoodItemCard';
import { FoodItemModal } from '../../components/cards/FoodItemModal';
import { RestaurantCard } from '../../components/cards/RestaurantCard';
import { Button } from '../../components/common/Button';
import { EmptyState } from '../../components/common/EmptyState';
import { Skeleton } from '../../components/common/LoadingSkeleton';
import { SmartImage } from '../../components/common/SmartImage';
import { useCart } from '../../hooks/useCart';
import { useSelectedLocation } from '../../hooks/useSelectedLocation';
import type { FoodItemResponse } from '../../types/api.types';
import { formatCuisineTag, formatPrice, formatTimeDisplay } from '../../utils/foodVisuals';
import { findLocationByCity, getRestaurantLocationMatch } from '../../utils/locationCatalog';

type MenuSortOrder = 'menu' | 'price_asc' | 'price_desc' | 'prep_asc';

export function RestaurantDetailPage() {
  const { id = '' } = useParams<{ id: string }>();
  const { selectedLocation, setLocation, setLocationByInput } = useSelectedLocation();
  const { restaurantId: cartRestaurantId, itemCount, subtotal, openDrawer } = useCart();

  const [selectedMenuId, setSelectedMenuId] = useState<string>('all');
  const [vegOnly, setVegOnly] = useState(false);
  const [menuSearch, setMenuSearch] = useState('');
  const [sortOrder, setSortOrder] = useState<MenuSortOrder>('menu');
  const [selectedItem, setSelectedItem] = useState<FoodItemResponse | null>(null);

  const restaurantQuery = useQuery({
    queryKey: ['restaurant-detail', id],
    queryFn: () => restaurantApi.getRestaurantById(id),
    enabled: Boolean(id),
    retry: 1,
  });

  const menusQuery = useQuery({
    queryKey: ['restaurant-menus', id],
    queryFn: () => menuApi.getMenusByRestaurant(id),
    enabled: Boolean(id),
    retry: 1,
  });

  const itemsQuery = useQuery({
    queryKey: ['restaurant-items', id],
    queryFn: () => foodItemApi.getItemsByRestaurant(id, 0, 50),
    enabled: Boolean(id),
    retry: 1,
  });

  const restaurant = restaurantQuery.data;
  const menus = useMemo(() => menusQuery.data ?? [], [menusQuery.data]);

  const relatedQuery = useQuery({
    queryKey: ['related-restaurants', selectedLocation.city, selectedLocation.state, id],
    queryFn: () =>
      restaurantApi.searchRestaurants({
        city: selectedLocation.city,
        state: selectedLocation.state || undefined,
        page: 0,
        size: 5,
      }),
    enabled: Boolean(selectedLocation.city),
    staleTime: 60_000,
  });

  const relatedRestaurants = useMemo(
    () => (relatedQuery.data?.content ?? []).filter((r) => r.id !== id).slice(0, 4),
    [relatedQuery.data, id],
  );

  const filteredItems = useMemo(() => {
    const raw = [...(itemsQuery.data?.content ?? [])];
    const term = menuSearch.trim().toLowerCase();
    const list = raw.filter((item) => {
      if (selectedMenuId !== 'all' && item.menuId !== selectedMenuId) {
        return false;
      }
      if (vegOnly && !item.vegetarian) {
        return false;
      }
      if (
        term &&
        !item.name.toLowerCase().includes(term) &&
        !item.category.toLowerCase().includes(term) &&
        !(item.description ?? '').toLowerCase().includes(term)
      ) {
        return false;
      }
      return true;
    });

    if (sortOrder === 'price_asc') {
      list.sort((a, b) => a.price - b.price);
    } else if (sortOrder === 'price_desc') {
      list.sort((a, b) => b.price - a.price);
    } else if (sortOrder === 'prep_asc') {
      list.sort((a, b) => a.preparationTimeMinutes - b.preparationTimeMinutes);
    }
    return list;
  }, [itemsQuery.data, selectedMenuId, vegOnly, menuSearch, sortOrder]);

  const itemCountsByMenu = useMemo(() => {
    const counts: Record<string, number> = {};
    (itemsQuery.data?.content ?? []).forEach((item) => {
      counts[item.menuId] = (counts[item.menuId] ?? 0) + 1;
    });
    return counts;
  }, [itemsQuery.data]);

  const menuGroups = useMemo(() => {
    if (selectedMenuId !== 'all' || sortOrder !== 'menu' || menuSearch.trim()) {
      return null;
    }
    return menus
      .map((menu) => ({
        menu,
        items: filteredItems.filter((item) => item.menuId === menu.id),
      }))
      .filter((group) => group.items.length > 0);
  }, [menus, filteredItems, selectedMenuId, sortOrder, menuSearch]);

  if (restaurantQuery.isLoading) {
    return (
      <div className="mx-auto max-w-7xl space-y-6 px-4 py-8 sm:px-6 lg:px-8">
        <Skeleton className="h-72 w-full rounded-3xl" />
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }).map((_, i) => (
            <Skeleton key={i} className="h-64 w-full" />
          ))}
        </div>
      </div>
    );
  }

  if (restaurantQuery.isError || !restaurant) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-14 sm:px-6">
        <EmptyState
          icon={<Store className="h-6 w-6" />}
          title="Restaurant unavailable"
          description="We could not find this restaurant right now. It may be closed or removed."
          action={
            <Link to="/">
              <Button>Back to Restaurants</Button>
            </Link>
          }
        />
      </div>
    );
  }

  const showFloatingCart = cartRestaurantId === restaurant.id && itemCount > 0;
  const locationMatch = getRestaurantLocationMatch(restaurant, selectedLocation);

  const handleSwitchToRestaurantCity = () => {
    const targetCity = locationMatch.detectedCity || restaurant.city || '';
    if (!targetCity) {
      return;
    }
    const matchedHub = findLocationByCity(targetCity);
    if (matchedHub) {
      setLocation(matchedHub);
      return;
    }
    setLocationByInput(restaurant.address || targetCity);
  };

  return (
    <div className="pb-24">
      {!locationMatch.matches ? (
        <div className="border-b border-amber-300 bg-amber-50">
          <div className="mx-auto flex max-w-7xl flex-col justify-between gap-4 px-4 py-4 text-sm text-amber-950 sm:flex-row sm:items-center sm:px-6 lg:px-8">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
              <div>
                <p className="font-display font-bold">
                  Outside your selected delivery location ({selectedLocation.label})
                </p>
                <p className="mt-0.5 text-xs leading-relaxed">
                  <strong>{restaurant.restaurantName}</strong> serves{' '}
                  <strong>{locationMatch.detectedCity || restaurant.address}</strong>. Switch your
                  delivery location to browse and order from this kitchen, or return to kitchens in{' '}
                  <strong>{selectedLocation.city}</strong>.
                </p>
              </div>
            </div>

            <div className="flex flex-wrap gap-2 shrink-0">
              {locationMatch.detectedCity ? (
                <Button size="sm" onClick={handleSwitchToRestaurantCity}>
                  Switch to {locationMatch.detectedCity}
                </Button>
              ) : null}
              <Link to="/">
                <Button size="sm" variant="outline">
                  Back to {selectedLocation.city}
                </Button>
              </Link>
            </div>
          </div>
        </div>
      ) : null}

      {/* Restaurant Hero Cover Banner */}
      <section className="relative overflow-hidden bg-[#1C1E24]">
        <div className="absolute inset-0 opacity-40">
          <SmartImage
            src={restaurant.imageUrl}
            alt={restaurant.restaurantName}
            fallbackLabel={restaurant.restaurantName}
            accentSeed={restaurant.id}
            loading="eager"
          />
        </div>
        <div className="absolute inset-0 bg-gradient-to-t from-[#1C1E24] via-[#1C1E24]/80 to-[#1C1E24]/45" />

        <div className="relative mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3.5 py-1.5 text-xs font-semibold text-white backdrop-blur-xs transition hover:bg-white/25"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            All Restaurants
          </Link>

          <div className="mt-6 flex flex-col justify-between gap-6 md:flex-row md:items-end">
            <div>
              <div className="flex flex-wrap items-center gap-2.5">
                {restaurant.acceptingOrders ? (
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-[#16A34A] px-3 py-1 text-xs font-bold text-white">
                    Open &amp; Accepting Orders
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-white/20 px-3 py-1 text-xs font-bold text-white">
                    Currently Closed
                  </span>
                )}
                <span className="inline-flex items-center gap-1 rounded-full bg-white px-2.5 py-1 text-xs font-bold text-[#1C1E24]">
                  <Star className="h-3.5 w-3.5 fill-[#F45B27] text-[#F45B27]" />
                  {restaurant.averageRating > 0 ? restaurant.averageRating.toFixed(1) : 'New'}
                </span>
              </div>

              <h1 className="mt-3 font-display text-3xl font-extrabold text-white sm:text-4xl">
                {restaurant.restaurantName}
              </h1>

              <p className="mt-1.5 text-sm font-medium text-slate-200">
                {restaurant.cuisineTypes.map(formatCuisineTag).join(' · ')}
              </p>

              {restaurant.description ? (
                <p className="mt-2 max-w-2xl text-sm text-slate-300">{restaurant.description}</p>
              ) : null}
            </div>

            <div className="space-y-2 rounded-2xl border border-white/15 bg-black/35 p-4 text-xs text-slate-200 backdrop-blur-xs">
              <div className="flex items-center gap-2">
                <Clock className="h-3.5 w-3.5 text-[#F45B27]" />
                <span>
                  {formatTimeDisplay(restaurant.openingTime)} –{' '}
                  {formatTimeDisplay(restaurant.closingTime)}
                </span>
              </div>
              <div className="flex items-center gap-2">
                <MapPin className="h-3.5 w-3.5 text-[#F45B27]" />
                <span>{restaurant.address}</span>
              </div>
              <div className="flex items-center gap-2">
                <Phone className="h-3.5 w-3.5 text-[#F45B27]" />
                <span>{restaurant.contactNumber}</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Menu Category Tabs & Filters */}
      <section className="mx-auto max-w-7xl px-4 pt-8 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 border-b border-[#EAE6DF] pb-4 lg:flex-row lg:items-center">
          <div className="flex items-center gap-2 overflow-x-auto pb-1 no-scrollbar">
            <button
              type="button"
              onClick={() => setSelectedMenuId('all')}
              className={`shrink-0 rounded-full px-4 py-1.5 text-xs font-bold transition cursor-pointer ${
                selectedMenuId === 'all'
                  ? 'bg-[#1C1E24] text-white'
                  : 'border border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
              }`}
            >
              All Dishes ({itemsQuery.data?.content.length ?? 0})
            </button>
            {menus.map((menu) => (
              <button
                key={menu.id}
                type="button"
                onClick={() => setSelectedMenuId(menu.id)}
                className={`shrink-0 rounded-full px-4 py-1.5 text-xs font-bold transition cursor-pointer ${
                  selectedMenuId === menu.id
                    ? 'bg-[#F45B27] text-white'
                    : 'border border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
                }`}
              >
                {menu.menuName} ({itemCountsByMenu[menu.id] ?? 0})
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={() => setVegOnly((prev) => !prev)}
              className={`inline-flex items-center gap-1.5 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                vegOnly
                  ? 'border-[#16A34A] bg-emerald-50 text-[#16A34A]'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24]'
              }`}
            >
              <span className="h-2 w-2 rounded-full bg-[#16A34A]" />
              Pure Veg
            </button>

            <div className="inline-flex items-center gap-1.5 rounded-full border border-[#EAE6DF] bg-white px-3 py-1.5 text-xs font-semibold text-[#1C1E24]">
              <ArrowUpDown className="h-3.5 w-3.5 text-[#F45B27]" />
              <select
                value={sortOrder}
                onChange={(e) => setSortOrder(e.target.value as MenuSortOrder)}
                aria-label="Sort menu dishes"
                className="bg-transparent font-semibold focus:outline-none cursor-pointer"
              >
                <option value="menu">By Menu</option>
                <option value="price_asc">Price: Low to High</option>
                <option value="price_desc">Price: High to Low</option>
                <option value="prep_asc">Quickest Prep</option>
              </select>
            </div>

            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-[#64748B]" />
              <input
                type="search"
                value={menuSearch}
                onChange={(e) => setMenuSearch(e.target.value)}
                placeholder="Search in menu..."
                className="h-9 rounded-full border border-[#EAE6DF] bg-white pl-8 pr-3 text-xs text-[#1C1E24] focus:border-[#F45B27] focus:outline-none"
              />
            </div>
          </div>
        </div>

        <div className="mt-7">
          {itemsQuery.isLoading ? (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {Array.from({ length: 4 }).map((_, i) => (
                <Skeleton key={i} className="h-64 w-full" />
              ))}
            </div>
          ) : filteredItems.length === 0 ? (
            <EmptyState
              icon={<Utensils className="h-6 w-6" />}
              title="No menu items match your filters"
              description="Try switching menu categories or clearing your search."
              action={
                selectedMenuId !== 'all' || vegOnly || menuSearch ? (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      setSelectedMenuId('all');
                      setVegOnly(false);
                      setMenuSearch('');
                      setSortOrder('menu');
                    }}
                  >
                    Show Full Menu
                  </Button>
                ) : null
              }
            />
          ) : menuGroups ? (
            <div className="space-y-10">
              {menuGroups.map(({ menu, items }) => (
                <div key={menu.id}>
                  <div className="mb-4 flex flex-wrap items-baseline justify-between gap-2">
                    <div>
                      <h2 className="font-display text-xl font-bold text-[#1C1E24]">
                        {menu.menuName}
                      </h2>
                      {menu.description ? (
                        <p className="text-xs text-[#64748B]">{menu.description}</p>
                      ) : null}
                    </div>
                    <span className="text-xs font-semibold text-[#64748B]">
                      {items.length} {items.length === 1 ? 'dish' : 'dishes'}
                    </span>
                  </div>
                  <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
                    {items.map((item) => (
                      <FoodItemCard
                        key={item.id}
                        item={item}
                        restaurantName={restaurant.restaurantName}
                        onSelect={setSelectedItem}
                      />
                    ))}
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {filteredItems.map((item) => (
                <FoodItemCard
                  key={item.id}
                  item={item}
                  restaurantName={restaurant.restaurantName}
                  onSelect={setSelectedItem}
                />
              ))}
            </div>
          )}
        </div>
      </section>

      {/* Related Restaurants strictly within active delivery city */}
      {relatedRestaurants.length > 0 ? (
        <section className="mx-auto max-w-7xl px-4 pt-12 sm:px-6 lg:px-8">
          <div className="border-b border-[#EAE6DF] pb-3">
            <h2 className="font-display text-xl font-bold text-[#1C1E24]">
              More Kitchens in {selectedLocation.city}
            </h2>
            <p className="text-xs text-[#64748B]">
              Popular choices available around {selectedLocation.label}
            </p>
          </div>
          <div className="mt-5 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {relatedRestaurants.map((other) => (
              <RestaurantCard key={other.id} restaurant={other} />
            ))}
          </div>
        </section>
      ) : null}

      {/* Sticky Bottom Cart Bar */}
      {showFloatingCart ? (
        <div className="fixed bottom-4 left-1/2 z-30 w-[calc(100%-2rem)] max-w-2xl -translate-x-1/2">
          <div className="flex items-center justify-between gap-4 rounded-2xl bg-[#1C1E24] px-5 py-3.5 text-white shadow-2xl">
            <div className="flex items-center gap-3">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#F45B27]">
                <ShoppingBag className="h-4 w-4 text-white" />
              </span>
              <div>
                <p className="text-sm font-bold">
                  {itemCount} {itemCount === 1 ? 'item' : 'items'} added · {formatPrice(subtotal)}
                </p>
                <p className="text-xs text-slate-300">From {restaurant.restaurantName}</p>
              </div>
            </div>
            <Button size="sm" onClick={openDrawer}>
              View Cart →
            </Button>
          </div>
        </div>
      ) : null}

      <FoodItemModal
        item={selectedItem}
        restaurantName={restaurant.restaurantName}
        onClose={() => setSelectedItem(null)}
      />
    </div>
  );
}