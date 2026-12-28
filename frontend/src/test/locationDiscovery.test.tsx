import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import type { ReactNode } from 'react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { foodItemApi } from '../api/foodItem.api';
import { menuApi } from '../api/menu.api';
import { restaurantApi } from '../api/restaurant.api';
import { CartDrawer } from '../components/cart/CartDrawer';
import { CustomerNavbar } from '../components/layout/CustomerNavbar';
import { AuthProvider } from '../context/AuthContext';
import { CartProvider } from '../context/CartContext';
import { LocationProvider, LOCATION_STORAGE_V2_KEY } from '../context/LocationContext';
import { useCart } from '../hooks/useCart';
import { useSelectedLocation } from '../hooks/useSelectedLocation';
import { HomePage } from '../pages/HomePage';
import { RestaurantDetailPage } from '../pages/customer/RestaurantDetailPage';
import type { FoodItemResponse, MenuResponse, RestaurantResponse } from '../types/api.types';
import { CITY_SUMMARIES, LOCATION_HUBS } from '../utils/locationCatalog';

const MOCK_RESTAURANTS: RestaurantResponse[] = CITY_SUMMARIES.map((summary, idx) => ({
  id: `rest-${summary.city.toLowerCase()}`,
  ownerId: `owner-${idx + 1}`,
  restaurantName: `${summary.city} Signature Kitchen`,
  description: `Authentic ${summary.city} kitchen`,
  cuisineTypes: idx % 2 === 0 ? ['indian', 'desserts'] : ['south indian', 'desserts'],
  address: `Main Street, ${summary.areaLabel}`,
  locality: summary.areaLabel.split(',')[0].trim(),
  city: summary.city,
  state: summary.state,
  country: 'India',
  postalCode: '400001',
  latitude: 19.0,
  longitude: 72.8,
  contactNumber: '+91 9876543210',
  email: `kitchen-${idx + 1}@craveroute.demo`,
  openingTime: '09:00:00',
  closingTime: '23:00:00',
  averageRating: 4.6,
  active: true,
  acceptingOrders: true,
  imageUrl: 'https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=900&q=80',
  createdAt: '2026-12-06T00:00:00Z',
  updatedAt: '2026-12-06T00:00:00Z',
}));

const MOCK_FOODS: FoodItemResponse[] = CITY_SUMMARIES.map((summary) => ({
  id: `food-${summary.city.toLowerCase()}`,
  restaurantId: `rest-${summary.city.toLowerCase()}`,
  menuId: `menu-${summary.city.toLowerCase()}`,
  name: `${summary.city} Signature Dessert`,
  description: `Fresh sweet crafted in ${summary.city}`,
  category: 'Desserts',
  price: 150,
  imageUrl: 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80',
  vegetarian: true,
  available: true,
  preparationTimeMinutes: 15,
  createdAt: '2026-12-06T00:00:00Z',
  updatedAt: '2026-12-06T00:00:00Z',
  restaurantName: `${summary.city} Signature Kitchen`,
  city: summary.city,
  state: summary.state,
  locality: summary.areaLabel.split(',')[0].trim(),
}));

function buildWrapper(initialEntries: string[] = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  return function Wrapper({ children }: { children: ReactNode }) {
    return (
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <LocationProvider>
            <CartProvider>
              <MemoryRouter initialEntries={initialEntries}>{children}</MemoryRouter>
            </CartProvider>
          </LocationProvider>
        </AuthProvider>
      </QueryClientProvider>
    );
  };
}

function wireDefaultApiMocks() {
  vi.spyOn(restaurantApi, 'searchRestaurants').mockImplementation(async (params = {}) => {
    const filtered = MOCK_RESTAURANTS.filter((r) => {
      if (params.city && (r.city ?? '').toLowerCase() !== params.city.toLowerCase()) {
        return false;
      }
      if (params.state && (r.state ?? '').toLowerCase() !== params.state.toLowerCase()) {
        return false;
      }
      if (params.keyword && params.keyword.trim()) {
        const q = params.keyword.trim().toLowerCase();
        const matches =
          r.restaurantName.toLowerCase().includes(q) ||
          r.cuisineTypes.some((c) => c.toLowerCase().includes(q)) ||
          r.address.toLowerCase().includes(q);
        if (!matches) {
          return false;
        }
      }
      if (params.cuisine && params.cuisine.trim()) {
        const cq = params.cuisine.trim().toLowerCase();
        if (!r.cuisineTypes.some((c) => c.toLowerCase().includes(cq))) {
          return false;
        }
      }
      return true;
    });

    return {
      content: filtered,
      page: 0,
      size: 12,
      totalElements: filtered.length,
      totalPages: filtered.length > 0 ? 1 : 0,
      last: true,
    };
  });

  vi.spyOn(foodItemApi, 'searchFoodItems').mockImplementation(async (params = {}) => {
    const filtered = MOCK_FOODS.filter((f) => {
      if (params.city && (f.city ?? '').toLowerCase() !== params.city.toLowerCase()) {
        return false;
      }
      if (params.keyword && params.keyword.trim()) {
        const q = params.keyword.trim().toLowerCase();
        if (!f.name.toLowerCase().includes(q) && !f.category.toLowerCase().includes(q)) {
          return false;
        }
      }
      return true;
    });

    return {
      content: filtered,
      page: 0,
      size: 12,
      totalElements: filtered.length,
      totalPages: filtered.length > 0 ? 1 : 0,
      last: true,
    };
  });

  vi.spyOn(foodItemApi, 'filterFoodItems').mockImplementation(async (params = {}) => {
    const filtered = MOCK_FOODS.filter((f) => {
      if (params.city && (f.city ?? '').toLowerCase() !== params.city.toLowerCase()) {
        return false;
      }
      if (typeof params.vegetarian === 'boolean' && f.vegetarian !== params.vegetarian) {
        return false;
      }
      if (typeof params.maxPrice === 'number' && f.price > params.maxPrice) {
        return false;
      }
      if (typeof params.minPrice === 'number' && f.price < params.minPrice) {
        return false;
      }
      return true;
    });

    return {
      content: filtered,
      page: 0,
      size: 12,
      totalElements: filtered.length,
      totalPages: filtered.length > 0 ? 1 : 0,
      last: true,
    };
  });
}

describe('CraveRoute Location-Based Discovery across all 12 Cities', () => {
  beforeEach(() => {
    window.localStorage.clear();
    vi.restoreAllMocks();
    wireDefaultApiMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it.each(CITY_SUMMARIES)(
    'Scenarios A-C: selecting $city shows strictly $city restaurants and dishes only',
    async ({ city, defaultHubId }) => {
      const hub = LOCATION_HUBS.find((h) => h.id === defaultHubId)!;
      window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(hub));

      const Wrapper = buildWrapper(['/']);
      render(
        <Wrapper>
          <HomePage />
        </Wrapper>,
      );

      await waitFor(() => {
        expect(screen.getByText(`${city} Signature Kitchen`)).toBeInTheDocument();
        expect(screen.getByText(`${city} Signature Dessert`)).toBeInTheDocument();
      });

      const otherCity = CITY_SUMMARIES.find((c) => c.city !== city)!;
      expect(screen.queryByText(`${otherCity.city} Signature Kitchen`)).not.toBeInTheDocument();
      expect(screen.queryByText(`${otherCity.city} Signature Dessert`)).not.toBeInTheDocument();

      expect(restaurantApi.searchRestaurants).toHaveBeenCalledWith(
        expect.objectContaining({ city, state: hub.state }),
      );
      expect(foodItemApi.searchFoodItems).toHaveBeenCalledWith(
        expect.objectContaining({ city, state: hub.state }),
      );
    },
  );

  it('Scenarios D & E: Mumbai + Desserts and Mumbai + Pure Veg + Under ₹200 stay locked to Mumbai', async () => {
    const mumbaiHub = LOCATION_HUBS.find((h) => h.id === 'bom-bandra')!;
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(mumbaiHub));

    const Wrapper = buildWrapper(['/']);
    render(
      <Wrapper>
        <HomePage />
      </Wrapper>,
    );

    await waitFor(() => {
      expect(screen.getByText('Mumbai Signature Kitchen')).toBeInTheDocument();
    });

    // Scenario D: click Browse Desserts category -> Mumbai stays enforced alongside keyword='desserts'
    fireEvent.click(screen.getByRole('button', { name: 'Browse Desserts' }));

    await waitFor(() => {
      expect(restaurantApi.searchRestaurants).toHaveBeenLastCalledWith(
        expect.objectContaining({
          city: 'Mumbai',
          state: 'Maharashtra',
          keyword: 'desserts',
        }),
      );
      expect(screen.getByText('Mumbai Signature Kitchen')).toBeInTheDocument();
      expect(screen.queryByText('Jaipur Signature Kitchen')).not.toBeInTheDocument();
    });

    // Scenario E: Pure Veg + Under ₹200 -> filterFoodItems receives Mumbai + vegetarian + maxPrice=200
    fireEvent.click(screen.getByRole('button', { name: /Pure Veg/i }));
    fireEvent.click(screen.getByRole('button', { name: /Under ₹200/i }));

    await waitFor(() => {
      expect(foodItemApi.filterFoodItems).toHaveBeenLastCalledWith(
        expect.objectContaining({
          city: 'Mumbai',
          state: 'Maharashtra',
          vegetarian: true,
          maxPrice: 200,
        }),
      );
      expect(screen.getByText('Mumbai Signature Dessert')).toBeInTheDocument();
      expect(screen.queryByText('Chennai Signature Dessert')).not.toBeInTheDocument();
    });
  });

  it('Scenarios F & G: changing Mumbai to Chennai updates discovery without refresh and persists across remounts', async () => {
    const mumbaiHub = LOCATION_HUBS.find((h) => h.id === 'bom-bandra')!;
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(mumbaiHub));

    const Wrapper = buildWrapper(['/']);
    const { unmount } = render(
      <Wrapper>
        <HomePage />
      </Wrapper>,
    );

    await waitFor(() => {
      expect(screen.getByText('Mumbai Signature Kitchen')).toBeInTheDocument();
    });

    // Scenario F: click Chennai quick button on Hero
    fireEvent.click(screen.getByRole('button', { name: 'Chennai' }));

    await waitFor(() => {
      expect(screen.getByText('Chennai Signature Kitchen')).toBeInTheDocument();
      expect(screen.queryByText('Mumbai Signature Kitchen')).not.toBeInTheDocument();
      expect(screen.getByText(/Restaurants in Chennai/i)).toBeInTheDocument();
    });

    // Scenario G: unmount and remount simulates full browser refresh -> Chennai remains persisted
    unmount();
    const WrapperAfterRefresh = buildWrapper(['/']);
    render(
      <WrapperAfterRefresh>
        <CustomerNavbar />
      </WrapperAfterRefresh>,
    );

    expect(screen.getByText(/T\. Nagar, Chennai/i)).toBeInTheDocument();
  });

  it('Scenario H: unavailable dish in selected city displays location empty state without other-city fallbacks', async () => {
    const mumbaiHub = LOCATION_HUBS.find((h) => h.id === 'bom-bandra')!;
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(mumbaiHub));

    const Wrapper = buildWrapper(['/?q=UnicornRamen']);
    render(
      <Wrapper>
        <HomePage />
      </Wrapper>,
    );

    await waitFor(() => {
      expect(screen.getByText('No restaurants found in this location.')).toBeInTheDocument();
      expect(
        screen.getByText(
          'No dishes found in this location. Try another category or change your delivery address.',
        ),
      ).toBeInTheDocument();
    });
  });

  it('Scenario I & Cart rule: opening out-of-location restaurant warns cleanly, and switching city preserves cart with warning', async () => {
    const mumbaiHub = LOCATION_HUBS.find((h) => h.id === 'bom-bandra')!;
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(mumbaiHub));

    const hyderabadKitchen = MOCK_RESTAURANTS.find((r) => r.city === 'Hyderabad')!;
    vi.spyOn(restaurantApi, 'getRestaurantById').mockResolvedValue(hyderabadKitchen);
    vi.spyOn(menuApi, 'getMenusByRestaurant').mockResolvedValue([
      {
        id: 'm1',
        restaurantId: hyderabadKitchen.id,
        menuName: 'Biryani Specials',
        description: 'Dum specials',
        active: true,
        createdAt: '',
        updatedAt: '',
      } satisfies MenuResponse,
    ]);
    vi.spyOn(foodItemApi, 'getItemsByRestaurant').mockResolvedValue({
      content: [MOCK_FOODS.find((f) => f.city === 'Hyderabad')!],
      page: 0,
      size: 50,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });

    const Wrapper = buildWrapper([`/restaurants/${hyderabadKitchen.id}`]);
    render(
      <Wrapper>
        <Routes>
          <Route path="/restaurants/:id" element={<RestaurantDetailPage />} />
        </Routes>
      </Wrapper>,
    );

    await waitFor(() => {
      expect(
        screen.getByText(/Outside your selected delivery location \(Bandra West, Mumbai\)/i),
      ).toBeInTheDocument();
    });

    // Clicking "Switch to Hyderabad" resolves the mismatch seamlessly without refresh
    fireEvent.click(screen.getByRole('button', { name: /Switch to Hyderabad/i }));
    await waitFor(() => {
      expect(
        screen.queryByText(/Outside your selected delivery location/i),
      ).not.toBeInTheDocument();
    });
  });

  it('Cart preserves items and displays conflict notice when switching away from cart city', async () => {
    const mumbaiHub = LOCATION_HUBS.find((h) => h.id === 'bom-bandra')!;
    const chennaiHub = LOCATION_HUBS.find((h) => h.id === 'che-tnagar')!;
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(mumbaiHub));

    function CartSwitchHarness() {
      const { addItem, openDrawer, itemCount } = useCart();
      const { setLocation } = useSelectedLocation();
      const mumbaiDish = MOCK_FOODS.find((f) => f.city === 'Mumbai')!;

      return (
        <div>
          <span data-testid="cart-count">{itemCount}</span>
          <button type="button" onClick={() => addItem(mumbaiDish)}>
            Add Mumbai Dish
          </button>
          <button
            type="button"
            onClick={() => {
              setLocation(chennaiHub);
              openDrawer();
            }}
          >
            Switch To Chennai
          </button>
          <CartDrawer />
        </div>
      );
    }

    const Wrapper = buildWrapper(['/']);
    render(
      <Wrapper>
        <CartSwitchHarness />
      </Wrapper>,
    );

    fireEvent.click(screen.getByText('Add Mumbai Dish'));
    expect(screen.getByTestId('cart-count')).toHaveTextContent('1');

    fireEvent.click(screen.getByText('Switch To Chennai'));

    await waitFor(() => {
      // Item MUST NOT be silently deleted!
      expect(screen.getByTestId('cart-count')).toHaveTextContent('1');
      expect(screen.getByText(/Your cart belongs to/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Switch back to Mumbai/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Clear cart for Chennai/i })).toBeInTheDocument();
    });
  });
});
