import { useMemo, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  Clock3,
  MapPin,
  Search,
  Sparkles,
  Store,
  Utensils,
  X,
} from 'lucide-react';
import { foodItemApi } from '../api/foodItem.api';
import { restaurantApi } from '../api/restaurant.api';
import { FoodItemCard } from '../components/cards/FoodItemCard';
import { FoodItemModal } from '../components/cards/FoodItemModal';
import { RestaurantCard } from '../components/cards/RestaurantCard';
import { Button } from '../components/common/Button';
import { EmptyState } from '../components/common/EmptyState';
import { Skeleton } from '../components/common/LoadingSkeleton';
import { SmartImage } from '../components/common/SmartImage';
import { useCart } from '../hooks/useCart';
import { useSelectedLocation } from '../hooks/useSelectedLocation';
import type { FoodItemResponse, RestaurantResponse } from '../types/api.types';
import { FOOD_CATEGORIES } from '../utils/foodVisuals';
import { CITY_SUMMARIES, LOCATION_HUBS, getCityHeroTagline } from '../utils/locationCatalog';

type PriceFilter = 'all' | 'under200' | '200to400' | 'above400';
type RestaurantSort = 'rating' | 'open' | 'name';
type FoodSort = 'price_asc' | 'price_desc' | 'prep_time' | 'name';

const CUISINE_FILTERS = [
  'Biryani',
  'South Indian',
  'North Indian',
  'Pizza',
  'Burgers',
  'Chinese',
  'Street Food',
  'Desserts',
  'Cafe',
  'Healthy Food',
];

export function HomePage() {
  const { selectedLocation, setLocation } = useSelectedLocation();
  const {
    isCartLocationMismatch,
    restaurantName: cartRestaurantName,
    restaurantCity: cartCity,
    clearCart,
    switchLocationToCartCity,
  } = useCart();

  const [searchParams, setSearchParams] = useSearchParams();
  const activeKeyword = searchParams.get('q') ?? '';

  const locationKey = `${selectedLocation.city}|${selectedLocation.state}|${selectedLocation.locality}`;
  const [prevLocationKey, setPrevLocationKey] = useState(locationKey);
  const [prevUrlQuery, setPrevUrlQuery] = useState(activeKeyword);
  const [searchInput, setSearchInput] = useState(activeKeyword);
  const [heroSuggestionsOpen, setHeroSuggestionsOpen] = useState(false);
  const [selectedCategoryLabel, setSelectedCategoryLabel] = useState<string | null>(null);
  const [selectedCuisine, setSelectedCuisine] = useState<string>('');
  const [openNowOnly, setOpenNowOnly] = useState(false);
  const [restaurantSort, setRestaurantSort] = useState<RestaurantSort>('rating');
  const [vegOnly, setVegOnly] = useState(false);
  const [priceFilter, setPriceFilter] = useState<PriceFilter>('all');
  const [foodSort, setFoodSort] = useState<FoodSort>('price_asc');
  const [restaurantPage, setRestaurantPage] = useState(0);
  const [foodPage, setFoodPage] = useState(0);
  const [selectedFoodItem, setSelectedFoodItem] = useState<FoodItemResponse | null>(null);

  // Synchronously reset pagination cleanly on location or URL search query change
  if (prevLocationKey !== locationKey) {
    setPrevLocationKey(locationKey);
    setRestaurantPage(0);
    setFoodPage(0);
  }
  if (prevUrlQuery !== activeKeyword) {
    setPrevUrlQuery(activeKeyword);
    setSearchInput(activeKeyword);
    setRestaurantPage(0);
    setFoodPage(0);
  }

  const restaurantsQuery = useQuery({
    queryKey: [
      'restaurants-search',
      selectedLocation.city,
      selectedLocation.state,
      activeKeyword,
      selectedCuisine,
      openNowOnly,
      restaurantSort,
      restaurantPage,
    ],
    queryFn: () =>
      restaurantApi.searchRestaurants({
        city: selectedLocation.city,
        state: selectedLocation.state || undefined,
        keyword: activeKeyword,
        cuisine: selectedCuisine || undefined,
        openNow: openNowOnly || undefined,
        sort: restaurantSort,
        page: restaurantPage,
        size: 12,
      }),
    retry: 1,
  });

  const isFilteringFoods = vegOnly || priceFilter !== 'all' || foodSort !== 'price_asc';

  const foodsQuery = useQuery({
    queryKey: [
      'food-items-discovery',
      selectedLocation.city,
      selectedLocation.state,
      activeKeyword,
      vegOnly,
      priceFilter,
      foodSort,
      foodPage,
    ],
    queryFn: () => {
      if (isFilteringFoods) {
        const minPrice =
          priceFilter === '200to400' ? 200 : priceFilter === 'above400' ? 401 : undefined;
        const maxPrice =
          priceFilter === 'under200' ? 200 : priceFilter === '200to400' ? 400 : undefined;
        return foodItemApi.filterFoodItems({
          city: selectedLocation.city,
          state: selectedLocation.state || undefined,
          keyword: activeKeyword.trim() || undefined,
          vegetarian: vegOnly ? true : undefined,
          minPrice,
          maxPrice,
          sort: foodSort,
          page: foodPage,
          size: 12,
        });
      }
      return foodItemApi.searchFoodItems({
        city: selectedLocation.city,
        state: selectedLocation.state || undefined,
        keyword: activeKeyword,
        page: foodPage,
        size: 12,
      });
    },
    retry: 1,
  });

  // Hero search suggestions scoped exclusively to the active delivery city
  const heroTrimmed = searchInput.trim();
  const heroSuggestionsQuery = useQuery({
    queryKey: [
      'search-suggestions',
      'hero',
      selectedLocation.city,
      selectedLocation.state,
      heroTrimmed,
    ],
    queryFn: () =>
      restaurantApi.searchRestaurants({
        city: selectedLocation.city,
        state: selectedLocation.state || undefined,
        keyword: heroTrimmed,
        page: 0,
        size: 4,
      }),
    enabled: heroSuggestionsOpen && heroTrimmed.length >= 1,
    staleTime: 30_000,
  });

  const restaurantNameMap = useMemo(() => {
    const map: Record<string, string> = {};
    restaurantsQuery.data?.content.forEach((r: RestaurantResponse) => {
      map[r.id] = r.restaurantName;
    });
    return map;
  }, [restaurantsQuery.data]);

  const handleHeroSearch = (e: FormEvent) => {
    e.preventDefault();
    setHeroSuggestionsOpen(false);
    const trimmed = searchInput.trim();
    setSelectedCategoryLabel(null);
    setSelectedCuisine('');
    setRestaurantPage(0);
    setFoodPage(0);
    if (trimmed) {
      setSearchParams({ q: trimmed });
    } else {
      setSearchParams({});
    }
    document.getElementById('discovery')?.scrollIntoView({ behavior: 'smooth' });
  };

  const handleCategoryClick = (label: string, query: string, cuisineParam?: string) => {
    if (selectedCategoryLabel === label) {
      handleResetFilters();
      return;
    }
    setSelectedCategoryLabel(label);
    setSelectedCuisine(
      cuisineParam && cuisineParam !== 'Beverages' && cuisineParam !== 'Bakery' ? cuisineParam : '',
    );
    setSearchInput(query);
    setRestaurantPage(0);
    setFoodPage(0);
    setSearchParams({ q: query });
    document.getElementById('discovery')?.scrollIntoView({ behavior: 'smooth' });
  };

  const handleCityQuickSelect = (defaultHubId: string) => {
    const hub = LOCATION_HUBS.find((h) => h.id === defaultHubId);
    if (!hub) {
      return;
    }
    setLocation(hub);
    setRestaurantPage(0);
    setFoodPage(0);
  };

  const handleResetFilters = () => {
    setSelectedCategoryLabel(null);
    setSelectedCuisine('');
    setOpenNowOnly(false);
    setRestaurantSort('rating');
    setSearchInput('');
    setVegOnly(false);
    setPriceFilter('all');
    setFoodSort('price_asc');
    setRestaurantPage(0);
    setFoodPage(0);
    setSearchParams({});
  };

  const restaurants = restaurantsQuery.data?.content ?? [];
  const totalRestaurantPages = restaurantsQuery.data?.totalPages ?? 0;
  const visibleFoods = foodsQuery.data?.content ?? [];
  const totalFoodPages = foodsQuery.data?.totalPages ?? 0;
  const hasAnyActiveFilter =
    Boolean(activeKeyword) ||
    Boolean(selectedCategoryLabel) ||
    Boolean(selectedCuisine) ||
    openNowOnly ||
    vegOnly ||
    priceFilter !== 'all' ||
    restaurantSort !== 'rating' ||
    foodSort !== 'price_asc';

  return (
    <div className="pb-16">
      {/* Cart Location Mismatch Notice (never clears items silently) */}
      {isCartLocationMismatch ? (
        <div className="border-b border-amber-200 bg-amber-50">
          <div className="mx-auto flex max-w-7xl flex-col justify-between gap-3 px-4 py-3 text-xs text-amber-950 sm:flex-row sm:items-center sm:px-6 lg:px-8">
            <div className="flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0 text-amber-600" />
              <span>
                Your cart holds items from <strong>{cartRestaurantName}</strong> ({cartCity}), outside
                your selected delivery location (<strong>{selectedLocation.label}</strong>).
              </span>
            </div>
            <div className="flex flex-wrap gap-2 shrink-0">
              <Button size="sm" variant="outline" onClick={switchLocationToCartCity}>
                Switch back to {cartCity}
              </Button>
              <Button size="sm" variant="danger" onClick={clearCart}>
                Clear Cart
              </Button>
            </div>
          </div>
        </div>
      ) : null}

      {/* Hero Section */}
      <section className="relative overflow-hidden bg-[#1C1E24]">
        <img
          src="https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=1800&q=85"
          alt={`Freshly prepared dishes around ${selectedLocation.city}`}
          className="absolute inset-0 h-full w-full object-cover opacity-40"
        />
        <div className="absolute inset-0 bg-gradient-to-r from-[#1C1E24] via-[#1C1E24]/90 to-[#1C1E24]/50" />

        <div className="relative mx-auto max-w-7xl px-4 py-12 sm:px-6 sm:py-16 lg:px-8 lg:py-20">
          <div className="max-w-2xl">
            <div className="inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3.5 py-1.5 text-xs font-semibold text-white backdrop-blur-xs">
              <MapPin className="h-3.5 w-3.5 text-[#F45B27]" />
              <span>
                Delivering to {selectedLocation.label}
                {selectedLocation.state ? `, ${selectedLocation.state}` : ''}
              </span>
            </div>

            <h1 className="mt-5 font-display text-4xl font-extrabold tracking-tight text-white sm:text-5xl lg:text-[54px] lg:leading-[1.08]">
              Good food. Great moods. Delivered.
            </h1>

            <p className="mt-3.5 text-base text-slate-200 sm:text-lg">
              {getCityHeroTagline(selectedLocation.city)}
            </p>

            {/* Location-scoped Search Bar + Suggestions */}
            <div className="relative mt-7">
              <form
                onSubmit={handleHeroSearch}
                className="flex flex-col gap-2 rounded-2xl bg-white p-2 shadow-2xl sm:flex-row sm:items-center"
              >
                <div className="relative flex-1">
                  <Search className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-[#64748B]" />
                  <input
                    type="search"
                    value={searchInput}
                    onFocus={() => setHeroSuggestionsOpen(true)}
                    onBlur={() => setTimeout(() => setHeroSuggestionsOpen(false), 180)}
                    onChange={(e) => {
                      setSearchInput(e.target.value);
                      setHeroSuggestionsOpen(true);
                    }}
                    placeholder={`Search for biryani, desserts, pizza in ${selectedLocation.city}...`}
                    aria-label={`Search food and restaurants in ${selectedLocation.city}`}
                    className="h-12 w-full rounded-xl bg-transparent pl-11 pr-3 text-sm font-medium text-[#1C1E24] placeholder:text-[#64748B] focus:outline-none"
                  />
                </div>
                <Button type="submit" size="lg" className="sm:px-7">
                  Search in {selectedLocation.city}
                </Button>
              </form>

              {heroSuggestionsOpen && heroTrimmed.length >= 1 ? (
                <div className="absolute left-0 right-0 z-30 mt-2 overflow-hidden rounded-2xl border border-[#EAE6DF] bg-white shadow-2xl">
                  <div className="bg-[#FAF8F4] px-4 py-2 text-[11px] font-semibold text-[#64748B]">
                    Suggestions in {selectedLocation.city}
                  </div>
                  {(heroSuggestionsQuery.data?.content ?? []).map((rest) => (
                    <Link
                      key={rest.id}
                      to={`/restaurants/${rest.id}`}
                      className="flex items-center justify-between border-t border-[#F1EDE6] px-4 py-2.5 text-xs hover:bg-[#FFF2EC]/50"
                    >
                      <span className="font-semibold text-[#1C1E24]">{rest.restaurantName}</span>
                      <span className="text-[11px] text-[#64748B]">
                        {rest.locality ? `${rest.locality}, ` : ''}
                        {rest.city ?? selectedLocation.city}
                      </span>
                    </Link>
                  ))}
                </div>
              ) : null}
            </div>

            {/* City Quick Selector */}
            <div className="mt-5 flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#F45B27] px-3 py-1 text-xs font-bold text-white shadow-xs">
                <Sparkles className="h-3 w-3" />
                Switch City
              </span>
              {CITY_SUMMARIES.slice(0, 6).map((entry) => {
                const isSelectedCity =
                  selectedLocation.city.toLowerCase() === entry.city.toLowerCase();
                return (
                  <button
                    key={entry.city}
                    type="button"
                    onClick={() => handleCityQuickSelect(entry.defaultHubId)}
                    className={`rounded-full border px-3 py-1 text-xs font-semibold transition cursor-pointer ${
                      isSelectedCity
                        ? 'border-[#F45B27] bg-white text-[#F45B27]'
                        : 'border-white/20 bg-white/10 text-white hover:bg-white/20'
                    }`}
                  >
                    {entry.city}
                  </button>
                );
              })}
            </div>
          </div>
        </div>
      </section>

      {/* Food Categories — Scoped to Selected Location */}
      <section className="mx-auto max-w-7xl px-4 pt-10 sm:px-6 lg:px-8">
        <div className="flex items-end justify-between gap-4">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              What&apos;s on your mind in {selectedLocation.city}?
            </h2>
            <p className="mt-1 text-sm text-[#64748B]">
              Pick a category to filter kitchens and dishes around {selectedLocation.label}
            </p>
          </div>
          {hasAnyActiveFilter ? (
            <button
              type="button"
              onClick={handleResetFilters}
              className="inline-flex items-center gap-1 rounded-full border border-[#EAE6DF] bg-white px-3 py-1.5 text-xs font-bold text-[#F45B27] transition hover:bg-[#FFF2EC] cursor-pointer"
            >
              <X className="h-3.5 w-3.5" />
              Reset filters (keep {selectedLocation.city})
            </button>
          ) : null}
        </div>

        <div className="mt-5 grid grid-cols-3 gap-3 sm:grid-cols-4 md:grid-cols-6 lg:grid-cols-12 lg:gap-2.5">
          {FOOD_CATEGORIES.map((category) => {
            const isSelected = selectedCategoryLabel === category.label;
            return (
              <button
                key={category.id}
                type="button"
                aria-label={`Browse ${category.label}`}
                onClick={() =>
                  handleCategoryClick(category.label, category.query, category.cuisineParam)
                }
                className={`group flex flex-col items-center rounded-2xl p-2 text-center transition cursor-pointer ${
                  isSelected
                    ? 'bg-[#FFF2EC] ring-2 ring-[#F45B27]'
                    : 'hover:bg-white hover:shadow-sm'
                }`}
              >
                <div className="h-16 w-16 overflow-hidden rounded-full border-2 border-white shadow-sm transition-transform duration-200 group-hover:scale-105">
                  <SmartImage
                    src={category.imageUrl}
                    alt={category.label}
                    fallbackLabel={category.label}
                    accentSeed={category.id}
                    loading="eager"
                  />
                </div>
                <span
                  className={`mt-2 line-clamp-1 text-xs font-semibold ${
                    isSelected ? 'text-[#DF4715]' : 'text-[#1C1E24]'
                  }`}
                >
                  {category.label}
                </span>
              </button>
            );
          })}
        </div>
      </section>

      {/* Restaurant Discovery — Strictly in Selected Delivery City */}
      <section id="discovery" className="mx-auto max-w-7xl px-4 pt-12 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 border-b border-[#EAE6DF] pb-4 md:flex-row md:items-end">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              {activeKeyword
                ? `Restaurants in ${selectedLocation.city} matching "${activeKeyword}"`
                : selectedCuisine
                  ? `${selectedCuisine} Kitchens in ${selectedLocation.city}`
                  : `Restaurants in ${selectedLocation.city}`}
            </h2>
            <p className="mt-0.5 text-sm text-[#64748B]">
              Delivering around {selectedLocation.label}
              {selectedLocation.state ? `, ${selectedLocation.state}` : ''}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            {restaurantsQuery.data ? (
              <span className="rounded-full border border-[#EAE6DF] bg-white px-3 py-1 text-xs font-bold text-[#64748B]">
                {restaurantsQuery.data.totalElements}{' '}
                {restaurantsQuery.data.totalElements === 1 ? 'restaurant' : 'restaurants'} in{' '}
                {selectedLocation.city}
              </span>
            ) : null}

            <div className="inline-flex items-center gap-1.5 rounded-xl border border-[#EAE6DF] bg-white px-3 py-1.5 text-xs font-semibold text-[#1C1E24]">
              <ArrowUpDown className="h-3.5 w-3.5 text-[#F45B27]" />
              <select
                value={restaurantSort}
                onChange={(e) => {
                  setRestaurantSort(e.target.value as RestaurantSort);
                  setRestaurantPage(0);
                }}
                aria-label="Sort restaurants"
                className="bg-transparent font-semibold text-[#1C1E24] focus:outline-none cursor-pointer"
              >
                <option value="rating">Sort: Top Rated</option>
                <option value="open">Sort: Open First</option>
                <option value="name">Sort: Name (A–Z)</option>
              </select>
            </div>
          </div>
        </div>

        {/* Restaurant Filter Bar: Open Now + Cuisine Pills */}
        <div className="mt-4 flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setOpenNowOnly((prev) => !prev);
              setRestaurantPage(0);
            }}
            className={`inline-flex items-center gap-1.5 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
              openNowOnly
                ? 'border-[#16A34A] bg-emerald-50 text-[#16A34A]'
                : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
            }`}
          >
            <Clock3 className="h-3.5 w-3.5" />
            Open Now
          </button>

          <button
            type="button"
            onClick={() => {
              setSelectedCuisine('');
              setRestaurantPage(0);
            }}
            className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
              selectedCuisine === ''
                ? 'border-[#1C1E24] bg-[#1C1E24] text-white'
                : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
            }`}
          >
            All Cuisines
          </button>

          {CUISINE_FILTERS.map((cuisine) => {
            const active = selectedCuisine === cuisine;
            return (
              <button
                key={cuisine}
                type="button"
                onClick={() => {
                  setSelectedCuisine((prev) => (prev === cuisine ? '' : cuisine));
                  setRestaurantPage(0);
                }}
                className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                  active
                    ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                    : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
                }`}
              >
                {cuisine}
              </button>
            );
          })}
        </div>

        <div className="mt-6">
          {restaurantsQuery.isLoading ? (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {Array.from({ length: 8 }).map((_, idx) => (
                <div key={idx} className="space-y-3 rounded-2xl border border-[#EAE6DF] bg-white p-3">
                  <Skeleton className="aspect-[16/10] w-full" />
                  <Skeleton className="h-5 w-3/4" />
                  <Skeleton className="h-4 w-1/2" />
                </div>
              ))}
            </div>
          ) : restaurantsQuery.isError ? (
            <EmptyState
              icon={<Store className="h-6 w-6" />}
              title={`Could not load restaurants in ${selectedLocation.city}`}
              description="We had trouble reaching the kitchen directory. Please retry in a moment."
              action={
                <Button variant="outline" size="sm" onClick={() => void restaurantsQuery.refetch()}>
                  Try Again
                </Button>
              }
            />
          ) : restaurants.length === 0 ? (
            <EmptyState
              icon={<Store className="h-6 w-6" />}
              title="No restaurants found in this location."
              description={`No active kitchens matched in ${selectedLocation.label}. Try clearing your search or choosing another delivery city.`}
              action={
                hasAnyActiveFilter ? (
                  <Button variant="outline" size="sm" onClick={handleResetFilters}>
                    Reset Filters
                  </Button>
                ) : null
              }
            />
          ) : (
            <>
              <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
                {restaurants.map((restaurant) => (
                  <RestaurantCard key={restaurant.id} restaurant={restaurant} />
                ))}
              </div>

              {totalRestaurantPages > 1 ? (
                <div className="mt-7 flex items-center justify-center gap-3">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={restaurantPage === 0}
                    leftIcon={<ChevronLeft className="h-4 w-4" />}
                    onClick={() => setRestaurantPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <span className="text-xs font-semibold text-[#64748B]">
                    Page {restaurantPage + 1} of {totalRestaurantPages}
                  </span>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={restaurantsQuery.data?.last}
                    rightIcon={<ChevronRight className="h-4 w-4" />}
                    onClick={() => setRestaurantPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              ) : null}
            </>
          )}
        </div>
      </section>

      {/* Popular Dishes Section — Strictly Filtered to Active Kitchens in Selected City */}
      <section className="mx-auto max-w-7xl px-4 pt-14 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 border-b border-[#EAE6DF] pb-4 lg:flex-row lg:items-end">
          <div>
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">
              {activeKeyword
                ? `Dishes in ${selectedLocation.city} matching "${activeKeyword}"`
                : `Popular Dishes in ${selectedLocation.city}`}
            </h2>
            <p className="mt-0.5 text-sm text-[#64748B]">
              Prepared fresh exclusively by partner kitchens in {selectedLocation.city}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => {
                setVegOnly((prev) => !prev);
                setFoodPage(0);
              }}
              className={`inline-flex items-center gap-1.5 rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                vegOnly
                  ? 'border-[#16A34A] bg-emerald-50 text-[#16A34A]'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
              }`}
            >
              <span className="h-2 w-2 rounded-full bg-[#16A34A]" />
              Pure Veg
            </button>

            <button
              type="button"
              onClick={() => {
                setPriceFilter((prev) => (prev === 'under200' ? 'all' : 'under200'));
                setFoodPage(0);
              }}
              className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                priceFilter === 'under200'
                  ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
              }`}
            >
              Under ₹200
            </button>

            <button
              type="button"
              onClick={() => {
                setPriceFilter((prev) => (prev === '200to400' ? 'all' : '200to400'));
                setFoodPage(0);
              }}
              className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                priceFilter === '200to400'
                  ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
              }`}
            >
              ₹200 – ₹400
            </button>

            <button
              type="button"
              onClick={() => {
                setPriceFilter((prev) => (prev === 'above400' ? 'all' : 'above400'));
                setFoodPage(0);
              }}
              className={`rounded-full border px-3.5 py-1.5 text-xs font-semibold transition cursor-pointer ${
                priceFilter === 'above400'
                  ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-stone-300'
              }`}
            >
              Above ₹400
            </button>

            <div className="inline-flex items-center gap-1.5 rounded-full border border-[#EAE6DF] bg-white px-3 py-1.5 text-xs font-semibold text-[#1C1E24]">
              <ArrowUpDown className="h-3.5 w-3.5 text-[#F45B27]" />
              <select
                value={foodSort}
                onChange={(e) => {
                  setFoodSort(e.target.value as FoodSort);
                  setFoodPage(0);
                }}
                aria-label="Sort dishes"
                className="bg-transparent font-semibold text-[#1C1E24] focus:outline-none cursor-pointer"
              >
                <option value="price_asc">Price: Low to High</option>
                <option value="price_desc">Price: High to Low</option>
                <option value="prep_time">Quickest Prep</option>
                <option value="name">Name (A–Z)</option>
              </select>
            </div>
          </div>
        </div>

        <div className="mt-6">
          {foodsQuery.isLoading ? (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {Array.from({ length: 8 }).map((_, idx) => (
                <div key={idx} className="space-y-3 rounded-2xl border border-[#EAE6DF] bg-white p-3">
                  <Skeleton className="aspect-[16/11] w-full" />
                  <Skeleton className="h-5 w-3/4" />
                  <Skeleton className="h-4 w-1/2" />
                </div>
              ))}
            </div>
          ) : foodsQuery.isError ? (
            <EmptyState
              icon={<Utensils className="h-6 w-6" />}
              title={`Could not load dishes in ${selectedLocation.city}`}
              description="Please check back shortly while we refresh available dishes."
              action={
                <Button variant="outline" size="sm" onClick={() => void foodsQuery.refetch()}>
                  Try Again
                </Button>
              }
            />
          ) : visibleFoods.length === 0 ? (
            <EmptyState
              icon={<Utensils className="h-6 w-6" />}
              title="No dishes found in this location. Try another category or change your delivery address."
              description={`All results above are restricted strictly to active kitchens in ${selectedLocation.label}.`}
              action={
                hasAnyActiveFilter ? (
                  <Button variant="outline" size="sm" onClick={handleResetFilters}>
                    Reset Dish Filters
                  </Button>
                ) : null
              }
            />
          ) : (
            <>
              <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
                {visibleFoods.map((item) => (
                  <FoodItemCard
                    key={item.id}
                    item={item}
                    restaurantName={item.restaurantName ?? restaurantNameMap[item.restaurantId]}
                    onSelect={setSelectedFoodItem}
                  />
                ))}
              </div>

              {totalFoodPages > 1 ? (
                <div className="mt-7 flex items-center justify-center gap-3">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={foodPage === 0}
                    leftIcon={<ChevronLeft className="h-4 w-4" />}
                    onClick={() => setFoodPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <span className="text-xs font-semibold text-[#64748B]">
                    Page {foodPage + 1} of {totalFoodPages}
                  </span>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={foodsQuery.data?.last}
                    rightIcon={<ChevronRight className="h-4 w-4" />}
                    onClick={() => setFoodPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              ) : null}
            </>
          )}
        </div>
      </section>

      <FoodItemModal
        item={selectedFoodItem}
        restaurantName={
          selectedFoodItem
            ? (selectedFoodItem.restaurantName ?? restaurantNameMap[selectedFoodItem.restaurantId])
            : undefined
        }
        onClose={() => setSelectedFoodItem(null)}
      />
    </div>
  );
}
