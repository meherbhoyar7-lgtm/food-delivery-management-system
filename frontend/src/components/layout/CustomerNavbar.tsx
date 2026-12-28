import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  ChevronDown,
  HelpCircle,
  LogOut,
  MapPin,
  Menu,
  Package,
  Percent,
  Search,
  ShoppingBag,
  Store,
  User as UserIcon,
  UtensilsCrossed,
  X,
} from 'lucide-react';
import { restaurantApi } from '../../api/restaurant.api';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';
import { useSelectedLocation } from '../../hooks/useSelectedLocation';
import { FOOD_CATEGORIES } from '../../utils/foodVisuals';
import { CITY_SUMMARIES, LOCATION_HUBS } from '../../utils/locationCatalog';
import { getDefaultRouteForRole, getRoleDisplayLabel } from '../../utils/roleRouting';
import { Button } from '../common/Button';

export function CustomerNavbar() {
  const { isAuthenticated, user, logout } = useAuth();
  const { itemCount, isCartLocationMismatch, openDrawer } = useCart();
  const { selectedLocation, setLocation, setLocationByInput } = useSelectedLocation();
  const navigate = useNavigate();

  const [mobileOpen, setMobileOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [locationModalOpen, setLocationModalOpen] = useState(false);
  const [helpModalOpen, setHelpModalOpen] = useState(false);
  const [offersModalOpen, setOffersModalOpen] = useState(false);
  const [customAddress, setCustomAddress] = useState('');
  const [cityPickerFilter, setCityPickerFilter] = useState('');
  const [expandedCity, setExpandedCity] = useState<string>(selectedLocation.city);
  const [navQuery, setNavQuery] = useState('');
  const [suggestionsOpen, setSuggestionsOpen] = useState(false);

  const dropdownRef = useRef<HTMLDivElement>(null);
  const searchBoxRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleOutsideClick = (event: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setProfileOpen(false);
      }
      if (searchBoxRef.current && !searchBoxRef.current.contains(event.target as Node)) {
        setSuggestionsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutsideClick);
    return () => document.removeEventListener('mousedown', handleOutsideClick);
  }, []);

  const trimmedQuery = navQuery.trim();

  // Live location-scoped search suggestions (never returns restaurants outside selectedLocation.city)
  const navSuggestionsQuery = useQuery({
    queryKey: [
      'search-suggestions',
      'navbar',
      selectedLocation.city,
      selectedLocation.state,
      trimmedQuery,
    ],
    queryFn: () =>
      restaurantApi.searchRestaurants({
        city: selectedLocation.city,
        state: selectedLocation.state || undefined,
        keyword: trimmedQuery,
        page: 0,
        size: 5,
      }),
    enabled: suggestionsOpen && trimmedQuery.length >= 1,
    staleTime: 30_000,
  });

  const matchingCategorySuggestions = useMemo(() => {
    if (!trimmedQuery) {
      return [];
    }
    const q = trimmedQuery.toLowerCase();
    return FOOD_CATEGORIES.filter((c) => c.label.toLowerCase().includes(q)).slice(0, 3);
  }, [trimmedQuery]);

  const filteredHubs = useMemo(() => {
    const q = cityPickerFilter.trim().toLowerCase();
    if (!q) {
      return LOCATION_HUBS;
    }
    return LOCATION_HUBS.filter(
      (h) =>
        h.city.toLowerCase().includes(q) ||
        h.locality.toLowerCase().includes(q) ||
        h.state.toLowerCase().includes(q) ||
        (h.postalCode && h.postalCode.includes(q)),
    );
  }, [cityPickerFilter]);

  const handleSearchSubmit = (e: FormEvent) => {
    e.preventDefault();
    setSuggestionsOpen(false);
    navigate(trimmedQuery ? `/?q=${encodeURIComponent(trimmedQuery)}#discovery` : '/#discovery');
    setMobileOpen(false);
  };

  const handleSelectCitySummary = (city: string, defaultHubId: string) => {
    const hub = LOCATION_HUBS.find((h) => h.id === defaultHubId);
    if (hub) {
      setLocation(hub);
      setExpandedCity(city);
      setLocationModalOpen(false);
    }
  };

  const handleCustomAddressSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (customAddress.trim()) {
      const resolved = setLocationByInput(customAddress.trim());
      if (resolved) {
        setExpandedCity(resolved.city);
      }
      setCustomAddress('');
      setLocationModalOpen(false);
    }
  };

  const handleLogout = () => {
    setProfileOpen(false);
    setMobileOpen(false);
    logout();
    navigate('/login');
  };

  const partnerPortalRoute =
    user && user.role !== 'CUSTOMER' ? getDefaultRouteForRole(user.role) : null;

  return (
    <>
      <header className="sticky top-0 z-40 border-b border-[#EAE6DF] bg-white/95 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-3 px-4 sm:px-6 lg:px-8">
          {/* Left: Brand + Delivery Location Selector */}
          <div className="flex items-center gap-3 sm:gap-5">
            <Link to="/" className="group flex shrink-0 items-center gap-2.5">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#F45B27] text-white shadow-xs transition group-hover:bg-[#DF4715]">
                <UtensilsCrossed className="h-5 w-5" />
              </span>
              <span className="font-display text-xl font-extrabold tracking-tight text-[#1C1E24]">
                CraveRoute
              </span>
            </Link>

            <button
              type="button"
              onClick={() => {
                setExpandedCity(selectedLocation.city);
                setLocationModalOpen(true);
              }}
              aria-label={`Change delivery location (${selectedLocation.label})`}
              className="hidden items-center gap-1.5 rounded-full border border-[#EAE6DF] bg-[#FAF8F4] px-3.5 py-1.5 text-xs font-semibold text-[#1C1E24] transition hover:border-[#F45B27]/50 sm:inline-flex cursor-pointer"
            >
              <MapPin className="h-3.5 w-3.5 shrink-0 text-[#F45B27]" />
              <span className="max-w-[190px] truncate">
                {selectedLocation.label}
                {selectedLocation.state ? `, ${selectedLocation.state}` : ''}
              </span>
              <ChevronDown className="h-3.5 w-3.5 text-[#64748B]" />
            </button>
          </div>

          {/* Center: Location-scoped Search Bar + Suggestions */}
          <div ref={searchBoxRef} className="relative hidden max-w-sm flex-1 lg:block">
            <form onSubmit={handleSearchSubmit}>
              <div className="relative w-full">
                <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
                <input
                  type="search"
                  value={navQuery}
                  onFocus={() => setSuggestionsOpen(true)}
                  onChange={(e) => {
                    setNavQuery(e.target.value);
                    setSuggestionsOpen(true);
                  }}
                  placeholder={`Search dishes or kitchens in ${selectedLocation.city}...`}
                  aria-label={`Search dishes or kitchens in ${selectedLocation.city}`}
                  className="h-10 w-full rounded-full border border-[#EAE6DF] bg-[#FAF8F4] pl-10 pr-4 text-sm text-[#1C1E24] placeholder:text-[#64748B] transition focus:border-[#F45B27] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#F45B27]/15"
                />
              </div>
            </form>

            {suggestionsOpen && trimmedQuery.length >= 1 ? (
              <div className="absolute left-0 right-0 mt-2 overflow-hidden rounded-2xl border border-[#EAE6DF] bg-white shadow-xl">
                <div className="border-b border-[#F1EDE6] bg-[#FAF8F4] px-3.5 py-2 text-[11px] font-semibold text-[#64748B]">
                  Searching in {selectedLocation.city}
                </div>

                {matchingCategorySuggestions.map((cat) => (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => {
                      setNavQuery(cat.query);
                      setSuggestionsOpen(false);
                      navigate(`/?q=${encodeURIComponent(cat.query)}#discovery`);
                    }}
                    className="flex w-full items-center justify-between px-3.5 py-2 text-left text-xs font-semibold text-[#1C1E24] hover:bg-[#FFF2EC]/60 cursor-pointer"
                  >
                    <span>
                      {cat.label} in {selectedLocation.city}
                    </span>
                    <span className="text-[11px] text-[#F45B27]">Category</span>
                  </button>
                ))}

                {navSuggestionsQuery.isLoading ? (
                  <p className="px-3.5 py-2.5 text-xs text-[#64748B]">
                    Finding kitchens in {selectedLocation.city}...
                  </p>
                ) : (navSuggestionsQuery.data?.content.length ?? 0) > 0 ? (
                  navSuggestionsQuery.data!.content.map((rest) => (
                    <Link
                      key={rest.id}
                      to={`/restaurants/${rest.id}`}
                      onClick={() => setSuggestionsOpen(false)}
                      className="flex items-center justify-between gap-2 border-t border-[#F8F5F0] px-3.5 py-2 text-xs hover:bg-[#FAF8F4]"
                    >
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-[#1C1E24]">
                          {rest.restaurantName}
                        </p>
                        <p className="truncate text-[11px] text-[#64748B]">
                          {rest.locality ? `${rest.locality}, ` : ''}
                          {rest.city ?? rest.address}
                        </p>
                      </div>
                      <span className="shrink-0 text-[11px] font-bold text-[#16A34A]">
                        ★ {rest.averageRating > 0 ? rest.averageRating.toFixed(1) : 'New'}
                      </span>
                    </Link>
                  ))
                ) : matchingCategorySuggestions.length === 0 ? (
                  <p className="px-3.5 py-3 text-xs text-[#64748B]">
                    No kitchens matched &ldquo;{trimmedQuery}&rdquo; in {selectedLocation.city}.
                  </p>
                ) : null}
              </div>
            ) : null}
          </div>

          {/* Right: Offers, Help, Cart, Profile */}
          <div className="flex items-center gap-1.5 sm:gap-2.5">
            <button
              type="button"
              onClick={() => setOffersModalOpen(true)}
              className="hidden items-center gap-1.5 rounded-xl px-3 py-2 text-sm font-medium text-[#1C1E24] transition hover:bg-[#FAF8F4] md:inline-flex cursor-pointer"
            >
              <Percent className="h-4 w-4 text-[#F45B27]" />
              <span>Offers</span>
            </button>

            <button
              type="button"
              onClick={() => setHelpModalOpen(true)}
              className="hidden items-center gap-1.5 rounded-xl px-3 py-2 text-sm font-medium text-[#1C1E24] transition hover:bg-[#FAF8F4] md:inline-flex cursor-pointer"
            >
              <HelpCircle className="h-4 w-4 text-[#64748B]" />
              <span>Help</span>
            </button>

            <button
              type="button"
              onClick={openDrawer}
              aria-label={`Open cart with ${itemCount} items`}
              className={`relative inline-flex items-center gap-2 rounded-xl border px-3 py-2 text-sm font-semibold transition cursor-pointer ${
                isCartLocationMismatch
                  ? 'border-amber-300 bg-amber-50 text-amber-900 hover:bg-amber-100'
                  : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-[#F45B27]/50 hover:bg-[#FFF2EC]/50'
              }`}
            >
              <ShoppingBag className="h-4 w-4 text-[#F45B27]" />
              <span className="hidden sm:inline">Cart</span>
              <span className="inline-flex h-5 min-w-[20px] items-center justify-center rounded-full bg-[#F45B27] px-1.5 text-[11px] font-bold text-white">
                {itemCount}
              </span>
            </button>

            {isAuthenticated && user ? (
              <div className="relative hidden md:block" ref={dropdownRef}>
                <button
                  type="button"
                  onClick={() => setProfileOpen((prev) => !prev)}
                  className="inline-flex items-center gap-2 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2 text-sm font-semibold text-[#1C1E24] transition hover:border-stone-300 cursor-pointer"
                >
                  <span className="flex h-6 w-6 items-center justify-center rounded-full bg-[#1C1E24] text-xs font-bold text-white">
                    {user.fullName.charAt(0).toUpperCase()}
                  </span>
                  <span className="max-w-[110px] truncate">{user.fullName.split(' ')[0]}</span>
                  <ChevronDown className="h-4 w-4 text-[#64748B]" />
                </button>

                {profileOpen ? (
                  <div className="absolute right-0 mt-2 w-60 overflow-hidden rounded-2xl border border-[#EAE6DF] bg-white py-1.5 shadow-xl">
                    <div className="border-b border-[#F1EDE6] px-4 py-2.5">
                      <p className="truncate text-sm font-bold text-[#1C1E24]">{user.fullName}</p>
                      <p className="truncate text-xs text-[#64748B]">{user.email}</p>
                    </div>

                    <Link
                      to="/profile"
                      onClick={() => setProfileOpen(false)}
                      className="flex items-center gap-2.5 px-4 py-2.5 text-sm text-[#1C1E24] hover:bg-[#FAF8F4]"
                    >
                      <UserIcon className="h-4 w-4 text-[#64748B]" />
                      <span>My Account</span>
                    </Link>

                    <Link
                      to="/orders"
                      onClick={() => setProfileOpen(false)}
                      className="flex items-center gap-2.5 px-4 py-2.5 text-sm text-[#1C1E24] hover:bg-[#FAF8F4]"
                    >
                      <Package className="h-4 w-4 text-[#64748B]" />
                      <span>My Orders</span>
                    </Link>

                    {partnerPortalRoute ? (
                      <Link
                        to={partnerPortalRoute}
                        onClick={() => setProfileOpen(false)}
                        className="flex items-center gap-2.5 px-4 py-2.5 text-sm font-semibold text-[#F45B27] hover:bg-[#FFF2EC]/60"
                      >
                        <Store className="h-4 w-4" />
                        <span>{getRoleDisplayLabel(user.role)} Portal</span>
                      </Link>
                    ) : null}

                    <button
                      type="button"
                      onClick={handleLogout}
                      className="flex w-full items-center gap-2.5 border-t border-[#F1EDE6] px-4 py-2.5 text-left text-sm font-medium text-[#DC2626] hover:bg-red-50 cursor-pointer"
                    >
                      <LogOut className="h-4 w-4" />
                      <span>Sign Out</span>
                    </button>
                  </div>
                ) : null}
              </div>
            ) : (
              <div className="hidden items-center gap-2 md:flex">
                <Button variant="ghost" size="sm" onClick={() => navigate('/login')}>
                  Sign In
                </Button>
                <Button variant="primary" size="sm" onClick={() => navigate('/register')}>
                  Sign Up
                </Button>
              </div>
            )}

            <button
              type="button"
              onClick={() => setMobileOpen((prev) => !prev)}
              aria-label="Toggle menu"
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#EAE6DF] text-[#1C1E24] md:hidden cursor-pointer"
            >
              {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
            </button>
          </div>
        </div>

        {/* Mobile Menu */}
        {mobileOpen ? (
          <div className="space-y-3 border-t border-[#EAE6DF] bg-white px-4 py-4 md:hidden">
            <form onSubmit={handleSearchSubmit}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
                <input
                  type="search"
                  value={navQuery}
                  onChange={(e) => setNavQuery(e.target.value)}
                  placeholder={`Search dishes or kitchens in ${selectedLocation.city}...`}
                  className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] pl-10 pr-4 text-sm text-[#1C1E24]"
                />
              </div>
            </form>

            <button
              type="button"
              onClick={() => {
                setMobileOpen(false);
                setExpandedCity(selectedLocation.city);
                setLocationModalOpen(true);
              }}
              className="flex w-full items-center gap-2 rounded-xl bg-[#FAF8F4] px-3 py-2.5 text-sm font-medium text-[#1C1E24]"
            >
              <MapPin className="h-4 w-4 text-[#F45B27]" />
              <span className="truncate">
                {selectedLocation.label}
                {selectedLocation.state ? `, ${selectedLocation.state}` : ''}
              </span>
            </button>

            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => {
                  setMobileOpen(false);
                  setOffersModalOpen(true);
                }}
                className="flex items-center justify-center gap-2 rounded-xl border border-[#EAE6DF] py-2 text-sm font-medium"
              >
                <Percent className="h-4 w-4 text-[#F45B27]" />
                <span>Offers</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setMobileOpen(false);
                  setHelpModalOpen(true);
                }}
                className="flex items-center justify-center gap-2 rounded-xl border border-[#EAE6DF] py-2 text-sm font-medium"
              >
                <HelpCircle className="h-4 w-4 text-[#64748B]" />
                <span>Help</span>
              </button>
            </div>

            {isAuthenticated && user ? (
              <div className="space-y-1.5 border-t border-[#F1EDE6] pt-2">
                <Link
                  to="/profile"
                  onClick={() => setMobileOpen(false)}
                  className="block rounded-xl px-3 py-2 text-sm font-medium text-[#1C1E24] hover:bg-[#FAF8F4]"
                >
                  My Account ({user.fullName})
                </Link>
                <Link
                  to="/orders"
                  onClick={() => setMobileOpen(false)}
                  className="block rounded-xl px-3 py-2 text-sm font-medium text-[#1C1E24] hover:bg-[#FAF8F4]"
                >
                  My Orders
                </Link>
                {partnerPortalRoute ? (
                  <Link
                    to={partnerPortalRoute}
                    onClick={() => setMobileOpen(false)}
                    className="block rounded-xl px-3 py-2 text-sm font-semibold text-[#F45B27] hover:bg-[#FFF2EC]"
                  >
                    Open {getRoleDisplayLabel(user.role)} Portal
                  </Link>
                ) : null}
                <Button variant="outline" fullWidth onClick={handleLogout}>
                  Sign Out
                </Button>
              </div>
            ) : (
              <div className="grid grid-cols-2 gap-2 pt-1">
                <Button
                  variant="outline"
                  onClick={() => {
                    setMobileOpen(false);
                    navigate('/login');
                  }}
                >
                  Sign In
                </Button>
                <Button
                  variant="primary"
                  onClick={() => {
                    setMobileOpen(false);
                    navigate('/register');
                  }}
                >
                  Sign Up
                </Button>
              </div>
            )}
          </div>
        ) : null}
      </header>

      {/* Structured Delivery City & Locality Modal */}
      {locationModalOpen ? (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4 backdrop-blur-[2px]"
          onClick={() => setLocationModalOpen(false)}
        >
          <div
            className="max-h-[90vh] w-full max-w-xl overflow-y-auto rounded-3xl bg-white p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-display text-lg font-bold text-[#1C1E24]">
                  Select your delivery location
                </h3>
                <p className="text-xs text-[#64748B]">
                  Restaurants and dishes shown will match your chosen city strictly.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setLocationModalOpen(false)}
                aria-label="Close location modal"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-stone-100 cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleCustomAddressSubmit} className="mt-4 flex gap-2">
              <input
                type="text"
                value={customAddress}
                onChange={(e) => setCustomAddress(e.target.value)}
                placeholder="Type street, locality, city (e.g. Bandra West, Mumbai)..."
                className="h-10 flex-1 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm focus:border-[#F45B27] focus:bg-white focus:outline-none"
              />
              <Button type="submit" size="sm">
                Apply
              </Button>
            </form>

            <div className="mt-4">
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-[#64748B]" />
                <input
                  type="text"
                  value={cityPickerFilter}
                  onChange={(e) => setCityPickerFilter(e.target.value)}
                  placeholder="Filter cities, neighborhoods, or PIN codes..."
                  className="h-9 w-full rounded-xl border border-[#EAE6DF] bg-white pl-8 pr-3 text-xs text-[#1C1E24] focus:border-[#F45B27] focus:outline-none"
                />
              </div>
            </div>

            {cityPickerFilter.trim() ? (
              <div className="mt-4 grid gap-2 sm:grid-cols-2">
                {filteredHubs.length === 0 ? (
                  <p className="col-span-2 py-4 text-center text-xs text-[#64748B]">
                    No saved hubs match &ldquo;{cityPickerFilter}&rdquo;. Use the Apply box above to test
                    any custom city.
                  </p>
                ) : (
                  filteredHubs.map((hub) => {
                    const isSelected = selectedLocation.id === hub.id;
                    return (
                      <button
                        key={hub.id}
                        type="button"
                        onClick={() => {
                          setLocation(hub);
                          setLocationModalOpen(false);
                        }}
                        className={`flex items-start gap-2 rounded-xl border p-2.5 text-left text-xs transition cursor-pointer ${
                          isSelected
                            ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                            : 'border-[#EAE6DF] bg-[#FAF8F4] text-[#1C1E24] hover:border-[#F45B27]/40'
                        }`}
                      >
                        <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#F45B27]" />
                        <div>
                          <p className="font-bold">{hub.label}</p>
                          <p className="text-[11px] text-[#64748B]">
                            {hub.state} · {hub.postalCode}
                          </p>
                        </div>
                      </button>
                    );
                  })
                )}
              </div>
            ) : (
              <>
                <div className="mt-4">
                  <p className="text-xs font-semibold uppercase tracking-wider text-[#64748B]">
                    12 CraveRoute Cities
                  </p>
                  <div className="mt-2 grid grid-cols-2 gap-2 sm:grid-cols-3">
                    {CITY_SUMMARIES.map((entry) => {
                      const isActive =
                        selectedLocation.city.toLowerCase() === entry.city.toLowerCase();
                      return (
                        <button
                          key={entry.city}
                          type="button"
                          onClick={() => handleSelectCitySummary(entry.city, entry.defaultHubId)}
                          className={`flex items-center justify-between gap-2 rounded-xl border px-3 py-2 text-left text-xs font-semibold transition cursor-pointer ${
                            isActive
                              ? 'border-[#F45B27] bg-[#FFF2EC] text-[#DF4715]'
                              : 'border-[#EAE6DF] bg-[#FAF8F4] text-[#1C1E24] hover:border-[#F45B27]/40 hover:bg-white'
                          }`}
                        >
                          <span className="flex items-center gap-1.5 truncate">
                            <MapPin className="h-3.5 w-3.5 shrink-0 text-[#F45B27]" />
                            <span className="truncate">{entry.city}</span>
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* Locality hubs for currently focused city */}
                <div className="mt-4 border-t border-[#EAE6DF] pt-4">
                  <p className="text-xs font-semibold uppercase tracking-wider text-[#64748B]">
                    Neighborhoods in {expandedCity || selectedLocation.city}
                  </p>
                  <div className="mt-2 grid grid-cols-2 gap-2">
                    {LOCATION_HUBS.filter(
                      (h) =>
                        h.city.toLowerCase() ===
                        (expandedCity || selectedLocation.city).toLowerCase(),
                    ).map((hub) => {
                      const isSelected = selectedLocation.id === hub.id;
                      return (
                        <button
                          key={hub.id}
                          type="button"
                          onClick={() => {
                            setLocation(hub);
                            setLocationModalOpen(false);
                          }}
                          className={`rounded-xl border px-3 py-2 text-left text-xs transition cursor-pointer ${
                            isSelected
                              ? 'border-[#F45B27] bg-[#FFF2EC] font-bold text-[#DF4715]'
                              : 'border-[#EAE6DF] bg-white text-[#1C1E24] hover:border-[#F45B27]/40'
                          }`}
                        >
                          <span className="block font-semibold">{hub.locality}</span>
                          <span className="text-[11px] text-[#64748B]">
                            {hub.city}, {hub.state} · {hub.postalCode}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      ) : null}

      {/* Offers Modal */}
      {offersModalOpen ? (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
          onClick={() => setOffersModalOpen(false)}
        >
          <div
            className="w-full max-w-md rounded-3xl bg-white p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display text-lg font-bold text-[#1C1E24]">Deals &amp; Offers</h3>
              <button
                type="button"
                onClick={() => setOffersModalOpen(false)}
                aria-label="Close offers modal"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-stone-100 cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="mt-4 space-y-3">
              <div className="rounded-2xl border border-[#F45B27]/25 bg-[#FFF2EC] p-4">
                <p className="text-xs font-bold uppercase tracking-wider text-[#F45B27]">
                  Partner Kitchen Promotions
                </p>
                <p className="mt-1 font-display text-base font-bold text-[#1C1E24]">
                  No coupon codes are active in {selectedLocation.city} right now
                </p>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                  Menu prices shown on CraveRoute reflect live pricing from {selectedLocation.city}{' '}
                  kitchens.
                </p>
              </div>
              <div className="rounded-2xl border border-[#EAE6DF] bg-[#FAF8F4] p-4">
                <p className="text-xs font-bold uppercase tracking-wider text-[#1C1E24]">
                  Budget-Friendly Picks
                </p>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                  Use the <strong>Under ₹200</strong> filter in Popular Dishes to discover everyday
                  meals in {selectedLocation.city}.
                </p>
              </div>
            </div>
          </div>
        </div>
      ) : null}

      {/* Help Modal */}
      {helpModalOpen ? (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4"
          onClick={() => setHelpModalOpen(false)}
        >
          <div
            className="w-full max-w-md rounded-3xl bg-white p-6 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display text-lg font-bold text-[#1C1E24]">Help &amp; Support</h3>
              <button
                type="button"
                onClick={() => setHelpModalOpen(false)}
                aria-label="Close help modal"
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-stone-100 cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="mt-4 space-y-3 text-sm text-[#64748B]">
              <div>
                <p className="font-semibold text-[#1C1E24]">How does delivery city filtering work?</p>
                <p className="mt-0.5">
                  Every search, cuisine chip, and menu price filter displays kitchens and dishes
                  available specifically in your selected city ({selectedLocation.city}).
                </p>
              </div>
              <div>
                <p className="font-semibold text-[#1C1E24]">Why single-kitchen carts?</p>
                <p className="mt-0.5">
                  Each order prepares fresh dishes from one kitchen so your items arrive hot together.
                </p>
              </div>
              <div>
                <p className="font-semibold text-[#1C1E24]">Customer Care</p>
                <p className="mt-0.5">support@craveroute.example.com · Daily 8:00 AM – 11:30 PM</p>
              </div>
            </div>
          </div>
        </div>
      ) : null}
    </>
  );
}
