import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { cartApi } from '../api/cart.api';
import { foodItemApi } from '../api/foodItem.api';
import { restaurantApi } from '../api/restaurant.api';
import { useAuth } from '../hooks/useAuth';
import { useSelectedLocation } from '../hooks/useSelectedLocation';
import type { FoodItemResponse } from '../types/api.types';
import type { CartResponse } from '../types/order.types';
import { getCustomerFriendlyError } from '../utils/customerErrors';
import { findLocationByCity } from '../utils/locationCatalog';
import {
  CartContext,
  cartQueryKey,
  type AddItemRestaurantMeta,
  type CartItem,
  type PendingConflictItem,
  type PendingLoginSyncConflict,
} from './cartContextInstance';

const CART_STORAGE_KEY = 'craveroute_cart_state';
const META_STORAGE_KEY = 'craveroute_cart_ui_meta';
const MAX_ITEM_QUANTITY = 50;

interface GuestCartState {
  restaurantId: string | null;
  restaurantName: string | null;
  restaurantCity: string | null;
  restaurantState: string | null;
  items: CartItem[];
}

interface ItemDisplayMeta {
  imageUrl?: string | null;
  vegetarian?: boolean;
  category?: string;
}

interface RestaurantDisplayMeta {
  restaurantName?: string;
  restaurantCity?: string | null;
  restaurantState?: string | null;
}

interface StoredMetaState {
  items: Record<string, ItemDisplayMeta>;
  restaurants: Record<string, RestaurantDisplayMeta>;
}

const EMPTY_GUEST_CART: GuestCartState = {
  restaurantId: null,
  restaurantName: null,
  restaurantCity: null,
  restaurantState: null,
  items: [],
};

const EMPTY_META_STATE: StoredMetaState = {
  items: {},
  restaurants: {},
};

function readInitialGuestCart(): GuestCartState {
  try {
    const raw = window.localStorage.getItem(CART_STORAGE_KEY);
    if (!raw) {
      return EMPTY_GUEST_CART;
    }
    const parsed = JSON.parse(raw) as Partial<GuestCartState>;
    if (!parsed || !Array.isArray(parsed.items)) {
      return EMPTY_GUEST_CART;
    }
    return {
      restaurantId: typeof parsed.restaurantId === 'string' ? parsed.restaurantId : null,
      restaurantName: typeof parsed.restaurantName === 'string' ? parsed.restaurantName : null,
      restaurantCity: typeof parsed.restaurantCity === 'string' ? parsed.restaurantCity : null,
      restaurantState: typeof parsed.restaurantState === 'string' ? parsed.restaurantState : null,
      items: parsed.items.filter(
        (entry): entry is CartItem =>
          Boolean(entry) &&
          typeof entry.foodItemId === 'string' &&
          typeof entry.name === 'string' &&
          typeof entry.unitPrice === 'number' &&
          typeof entry.quantity === 'number' &&
          entry.quantity > 0,
      ),
    };
  } catch {
    return EMPTY_GUEST_CART;
  }
}

function readInitialMeta(): StoredMetaState {
  try {
    const raw = window.localStorage.getItem(META_STORAGE_KEY);
    if (!raw) {
      return EMPTY_META_STATE;
    }
    const parsed = JSON.parse(raw) as Partial<StoredMetaState>;
    return {
      items: parsed?.items && typeof parsed.items === 'object' ? parsed.items : {},
      restaurants:
        parsed?.restaurants && typeof parsed.restaurants === 'object' ? parsed.restaurants : {},
    };
  } catch {
    return EMPTY_META_STATE;
  }
}

function persistGuestCart(cart: GuestCartState) {
  try {
    if (cart.items.length === 0) {
      window.localStorage.removeItem(CART_STORAGE_KEY);
      return;
    }
    window.localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(cart));
  } catch {
    // Ignore storage quota errors cleanly
  }
}

function persistMeta(meta: StoredMetaState) {
  try {
    window.localStorage.setItem(META_STORAGE_KEY, JSON.stringify(meta));
  } catch {
    // Ignore storage quota errors cleanly
  }
}

function isRestaurantMismatchMessage(message: string): boolean {
  return /another restaurant|switching restaurants|clear your cart/i.test(message);
}

export function CartProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const { user, isAuthenticated } = useAuth();
  const {
    selectedLocation,
    deliveryLocation,
    setLocation,
    setLocationByInput,
  } = useSelectedLocation();

  const isCustomer = Boolean(isAuthenticated && user?.role === 'CUSTOMER');
  const canOrder = !isAuthenticated || isCustomer;
  const userId = user?.id ?? null;

  const [guestCart, setGuestCart] = useState<GuestCartState>(readInitialGuestCart);
  const [displayMeta, setDisplayMeta] = useState<StoredMetaState>(readInitialMeta);
  const [isDrawerOpen, setIsDrawerOpen] = useState(false);
  const [pendingConflictItem, setPendingConflictItem] = useState<PendingConflictItem | null>(null);
  const [pendingLoginSyncConflict, setPendingLoginSyncConflict] =
    useState<PendingLoginSyncConflict | null>(null);
  const [mutatingItemIds, setMutatingItemIds] = useState<string[]>([]);
  const [isClearingCart, setIsClearingCart] = useState(false);
  const [isSyncingCart, setIsSyncingCart] = useState(false);

  const inFlightItemsRef = useRef<Set<string>>(new Set());
  const inFlightClearRef = useRef(false);
  const handledSyncSignaturesRef = useRef<Set<string>>(new Set());
  const wasAuthenticatedRef = useRef(isAuthenticated);

  const recordFoodAndRestaurantMeta = useCallback(
    (item: FoodItemResponse, meta?: AddItemRestaurantMeta) => {
      setDisplayMeta((prev) => {
        const next: StoredMetaState = {
          items: {
            ...prev.items,
            [item.id]: {
              imageUrl: item.imageUrl ?? prev.items[item.id]?.imageUrl ?? null,
              vegetarian: item.vegetarian,
              category: item.category,
            },
          },
          restaurants: meta
            ? {
                ...prev.restaurants,
                [item.restaurantId]: {
                  restaurantName:
                    meta.restaurantName ?? prev.restaurants[item.restaurantId]?.restaurantName,
                  restaurantCity:
                    meta.restaurantCity ??
                    item.city ??
                    prev.restaurants[item.restaurantId]?.restaurantCity ??
                    null,
                  restaurantState:
                    meta.restaurantState ??
                    item.state ??
                    prev.restaurants[item.restaurantId]?.restaurantState ??
                    null,
                },
              }
            : item.city || item.state
              ? {
                  ...prev.restaurants,
                  [item.restaurantId]: {
                    ...prev.restaurants[item.restaurantId],
                    restaurantCity:
                      item.city ?? prev.restaurants[item.restaurantId]?.restaurantCity ?? null,
                    restaurantState:
                      item.state ?? prev.restaurants[item.restaurantId]?.restaurantState ?? null,
                  },
                }
              : prev.restaurants,
        };
        persistMeta(next);
        return next;
      });
    },
    [],
  );

  // Authoritative server cart query for signed-in customers
  const serverCartQuery = useQuery({
    queryKey: cartQueryKey(userId),
    queryFn: () => cartApi.getCart(),
    enabled: isCustomer && Boolean(userId),
    staleTime: 30_000,
  });

  const serverCart = isCustomer ? (serverCartQuery.data ?? null) : null;

  // Enrich restaurant city/state for pre-existing server carts after fresh sign-in/refresh
  const serverRestaurantId = serverCart?.restaurantId ?? null;
  const knownServerRestaurantMeta = serverRestaurantId
    ? displayMeta.restaurants[serverRestaurantId]
    : undefined;

  const restaurantMetaQuery = useQuery({
    queryKey: ['cart-restaurant-meta', serverRestaurantId],
    queryFn: () => restaurantApi.getRestaurantById(serverRestaurantId!),
    enabled: Boolean(isCustomer && serverRestaurantId && !knownServerRestaurantMeta?.restaurantCity),
    staleTime: 5 * 60_000,
    retry: false,
  });

  const serverFoodLookupQuery = useQuery({
    queryKey: ['cart-restaurant-items-meta', serverRestaurantId],
    queryFn: () => foodItemApi.getItemsByRestaurant(serverRestaurantId!, 0, 50),
    enabled: Boolean(
      isCustomer &&
        serverRestaurantId &&
        serverCart?.items.some((item) => !displayMeta.items[item.foodItemId]),
    ),
    staleTime: 5 * 60_000,
    retry: false,
  });

  const resolvedMeta = useMemo(() => {
    const restaurants = { ...displayMeta.restaurants };
    const items = { ...displayMeta.items };

    if (serverRestaurantId && restaurantMetaQuery.data) {
      restaurants[serverRestaurantId] = {
        restaurantName: restaurantMetaQuery.data.restaurantName,
        restaurantCity: restaurantMetaQuery.data.city,
        restaurantState: restaurantMetaQuery.data.state,
      };
    }

    if (serverFoodLookupQuery.data?.content) {
      for (const item of serverFoodLookupQuery.data.content) {
        if (!items[item.id]) {
          items[item.id] = {
            imageUrl: item.imageUrl ?? null,
            vegetarian: item.vegetarian,
            category: item.category,
          };
        }
      }
    }

    return { restaurants, items };
  }, [displayMeta, restaurantMetaQuery.data, serverFoodLookupQuery.data, serverRestaurantId]);

  // Clear customer-scoped frontend cart state on logout / session reset
  useEffect(() => {
    const wasAuth = wasAuthenticatedRef.current;
    wasAuthenticatedRef.current = isAuthenticated;

    if (wasAuth && !isAuthenticated) {
      handledSyncSignaturesRef.current.clear();
      inFlightItemsRef.current.clear();
      inFlightClearRef.current = false;
      window.localStorage.removeItem(CART_STORAGE_KEY);
      queueMicrotask(() => {
        setGuestCart(EMPTY_GUEST_CART);
        setPendingConflictItem(null);
        setPendingLoginSyncConflict(null);
        setMutatingItemIds([]);
        setIsClearingCart(false);
        setIsSyncingCart(false);
      });
    }
  }, [isAuthenticated]);

  // Synchronize guest cart with backend cart after signing in as CUSTOMER
  useEffect(() => {
    if (!isCustomer || !userId || !serverCartQuery.isSuccess) {
      return;
    }

    if (guestCart.items.length === 0) {
      return;
    }

    const signature = `${userId}:${guestCart.restaurantId ?? 'none'}:${guestCart.items
      .map((i) => `${i.foodItemId}x${i.quantity}`)
      .join(',')}`;
    if (handledSyncSignaturesRef.current.has(signature)) {
      return;
    }
    handledSyncSignaturesRef.current.add(signature);

    const hasServerItems = Boolean(serverCart && serverCart.items.length > 0 && serverCart.restaurantId);
    const isDifferentRestaurant =
      hasServerItems &&
      Boolean(guestCart.restaurantId) &&
      serverCart?.restaurantId !== guestCart.restaurantId;

    if (isDifferentRestaurant && serverCart?.restaurantId && guestCart.restaurantId) {
      const serverName = serverCart.restaurantName ?? 'your previous restaurant';
      const serverCount = serverCart.totalItemCount;
      const guestRid = guestCart.restaurantId;
      const guestName = guestCart.restaurantName ?? 'another restaurant';
      const guestItemsCopy = [...guestCart.items];

      queueMicrotask(() => {
        setPendingLoginSyncConflict({
          serverRestaurantId: serverCart.restaurantId!,
          serverRestaurantName: serverName,
          serverItemCount: serverCount,
          guestRestaurantId: guestRid,
          guestRestaurantName: guestName,
          guestItems: guestItemsCopy,
        });
        setIsDrawerOpen(true);
      });
      return;
    }

    // Safe merge/migration into empty or same-restaurant server cart
    let cancelled = false;
    const migrateGuestCart = async () => {
      setIsSyncingCart(true);
      let latestCart: CartResponse | null = null;
      let syncedAny = false;
      let skippedCount = 0;

      for (const guestItem of guestCart.items) {
        if (cancelled) {
          return;
        }
        try {
          latestCart = await cartApi.addItem({
            foodItemId: guestItem.foodItemId,
            quantity: Math.min(MAX_ITEM_QUANTITY, guestItem.quantity),
          });
          syncedAny = true;
        } catch (error) {
          const parsed = getCustomerFriendlyError(error);
          if (parsed.isConflict && isRestaurantMismatchMessage(parsed.message)) {
            setIsSyncingCart(false);
            toast.info('Please choose which restaurant cart you want to keep.');
            return;
          }
          skippedCount += 1;
        }
      }

      if (cancelled) {
        return;
      }

      if (latestCart) {
        queryClient.setQueryData(cartQueryKey(userId), latestCart);
      } else {
        void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
      }

      window.localStorage.removeItem(CART_STORAGE_KEY);
      setGuestCart(EMPTY_GUEST_CART);
      setIsSyncingCart(false);

      if (syncedAny && skippedCount === 0) {
        toast.success('Your cart items have been saved to your account.');
      } else if (syncedAny && skippedCount > 0) {
        toast.warning('Some unavailable items could not be added to your saved cart.');
      } else if (skippedCount > 0) {
        toast.error('Items in your previous cart are currently unavailable.');
      }
    };

    void migrateGuestCart();

    return () => {
      cancelled = true;
    };
  }, [isCustomer, userId, serverCartQuery.isSuccess, serverCart, guestCart, queryClient]);

  const setItemMutating = useCallback((foodItemId: string, active: boolean) => {
    if (active) {
      inFlightItemsRef.current.add(foodItemId);
    } else {
      inFlightItemsRef.current.delete(foodItemId);
    }
    setMutatingItemIds(Array.from(inFlightItemsRef.current));
  }, []);

  const clearGuestCartOnly = useCallback(() => {
    window.localStorage.removeItem(CART_STORAGE_KEY);
    setGuestCart(EMPTY_GUEST_CART);
  }, []);

  const refetchCart = useCallback(async () => {
    if (!isCustomer) {
      return;
    }
    await serverCartQuery.refetch();
  }, [isCustomer, serverCartQuery]);

  const openDrawer = useCallback(() => setIsDrawerOpen(true), []);
  const closeDrawer = useCallback(() => setIsDrawerOpen(false), []);

  const setDeliveryLocation = useCallback(
    (location: string) => {
      const matched = setLocationByInput(location);
      if (!matched) {
        toast.info('Choose one of our serviceable neighborhoods from the location selector.');
      }
    },
    [setLocationByInput],
  );

  // Derived active cart fields (server for CUSTOMER, localStorage for guest)
  const effectiveRestaurantId = isCustomer ? (serverCart?.restaurantId ?? null) : guestCart.restaurantId;
  const effectiveRestaurantMeta = effectiveRestaurantId
    ? resolvedMeta.restaurants[effectiveRestaurantId]
    : undefined;

  const restaurantName = isCustomer
    ? (serverCart?.restaurantName ?? effectiveRestaurantMeta?.restaurantName ?? null)
    : guestCart.restaurantName;

  const restaurantCity = isCustomer
    ? (effectiveRestaurantMeta?.restaurantCity ?? null)
    : guestCart.restaurantCity;

  const restaurantState = isCustomer
    ? (effectiveRestaurantMeta?.restaurantState ?? null)
    : guestCart.restaurantState;

  const items: CartItem[] = useMemo(() => {
    if (!isCustomer) {
      return guestCart.items;
    }
    if (!serverCart) {
      return [];
    }
    const rid = serverCart.restaurantId ?? '';
    const rName = serverCart.restaurantName ?? restaurantName ?? 'Restaurant';
    return serverCart.items.map((entry) => {
      const uiMeta = resolvedMeta.items[entry.foodItemId];
      return {
        foodItemId: entry.foodItemId,
        name: entry.foodItemName,
        unitPrice: entry.unitPrice,
        lineSubtotal: entry.lineSubtotal,
        quantity: entry.quantity,
        vegetarian: uiMeta?.vegetarian ?? null,
        imageUrl: uiMeta?.imageUrl ?? null,
        restaurantId: rid,
        restaurantName: rName,
        category: uiMeta?.category,
      };
    });
  }, [isCustomer, guestCart.items, serverCart, restaurantName, resolvedMeta.items]);

  const itemCount = isCustomer
    ? (serverCart?.totalItemCount ?? 0)
    : guestCart.items.reduce((sum, item) => sum + item.quantity, 0);

  const subtotal = isCustomer
    ? Number(serverCart?.subtotal ?? 0)
    : guestCart.items.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0);

  const totalAmount = isCustomer ? Number(serverCart?.totalAmount ?? 0) : subtotal;

  const switchLocationToCartCity = useCallback(() => {
    if (!restaurantCity) {
      return;
    }
    const matchingHub = findLocationByCity(restaurantCity);
    if (matchingHub) {
      setLocation(matchingHub);
    } else {
      setLocation({
        id: `cart-${restaurantCity.toLowerCase()}`,
        label: `${restaurantCity}${restaurantState ? `, ${restaurantState}` : ''}`,
        locality: restaurantCity,
        city: restaurantCity,
        state: restaurantState || '',
        country: 'India',
      });
    }
  }, [restaurantCity, restaurantState, setLocation]);

  const applyGuestAddItem = useCallback(
    (item: FoodItemResponse, meta?: AddItemRestaurantMeta, quantity = 1) => {
      const resolvedRestaurantName = meta?.restaurantName || guestCart.restaurantName || 'Restaurant';
      const resolvedCity = meta?.restaurantCity || item.city || guestCart.restaurantCity || null;
      const resolvedState = meta?.restaurantState || item.state || guestCart.restaurantState || null;

      setGuestCart((prev) => {
        const existingIndex = prev.items.findIndex((i) => i.foodItemId === item.id);
        let nextItems: CartItem[];
        if (existingIndex >= 0) {
          nextItems = prev.items.map((entry, idx) => {
            if (idx !== existingIndex) {
              return entry;
            }
            const nextQty = Math.min(MAX_ITEM_QUANTITY, entry.quantity + quantity);
            return {
              ...entry,
              quantity: nextQty,
              lineSubtotal: entry.unitPrice * nextQty,
            };
          });
        } else {
          nextItems = [
            ...prev.items,
            {
              foodItemId: item.id,
              name: item.name,
              unitPrice: item.price,
              lineSubtotal: item.price * quantity,
              quantity,
              vegetarian: item.vegetarian,
              imageUrl: item.imageUrl,
              restaurantId: item.restaurantId,
              restaurantName: resolvedRestaurantName,
              category: item.category,
            },
          ];
        }
        const nextCart: GuestCartState = {
          restaurantId: item.restaurantId,
          restaurantName: resolvedRestaurantName,
          restaurantCity: resolvedCity,
          restaurantState: resolvedState,
          items: nextItems,
        };
        persistGuestCart(nextCart);
        return nextCart;
      });
      toast.success(`Added ${item.name} to cart`);
    },
    [guestCart.restaurantCity, guestCart.restaurantName, guestCart.restaurantState],
  );

  const addItem = useCallback(
    async (item: FoodItemResponse, meta?: AddItemRestaurantMeta, quantity = 1) => {
      if (isAuthenticated && !isCustomer) {
        toast.info('Please sign in with a customer account to add dishes to a cart.');
        return;
      }

      if (!item.available) {
        toast.error('This dish is currently unavailable.');
        return;
      }

      recordFoodAndRestaurantMeta(item, meta);

      if (!isCustomer) {
        // Guest local cart
        if (
          guestCart.items.length > 0 &&
          guestCart.restaurantId &&
          guestCart.restaurantId !== item.restaurantId
        ) {
          setPendingConflictItem({ item, meta, quantity });
          setIsDrawerOpen(true);
          return;
        }
        applyGuestAddItem(item, meta, quantity);
        return;
      }

      // Authenticated customer server cart
      if (
        serverCart &&
        serverCart.items.length > 0 &&
        serverCart.restaurantId &&
        serverCart.restaurantId !== item.restaurantId
      ) {
        setPendingConflictItem({ item, meta, quantity });
        setIsDrawerOpen(true);
        return;
      }

      const existingServerQty =
        serverCart?.items.find((entry) => entry.foodItemId === item.id)?.quantity ?? 0;
      if (existingServerQty + quantity > MAX_ITEM_QUANTITY) {
        toast.error(`You can order up to ${MAX_ITEM_QUANTITY} units of a single dish.`);
        return;
      }

      if (inFlightItemsRef.current.has(item.id)) {
        return;
      }

      setItemMutating(item.id, true);
      try {
        const updated = await cartApi.addItem({ foodItemId: item.id, quantity });
        queryClient.setQueryData(cartQueryKey(userId), updated);
        toast.success(`Added ${item.name} to cart`);
      } catch (error) {
        const parsed = getCustomerFriendlyError(
          error,
          'Could not add this dish to your cart right now.',
        );
        if (parsed.isConflict && isRestaurantMismatchMessage(parsed.message)) {
          setPendingConflictItem({ item, meta, quantity });
          setIsDrawerOpen(true);
          void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
        } else {
          toast.error(parsed.message);
        }
      } finally {
        setItemMutating(item.id, false);
      }
    },
    [
      applyGuestAddItem,
      guestCart.items.length,
      guestCart.restaurantId,
      isAuthenticated,
      isCustomer,
      queryClient,
      recordFoodAndRestaurantMeta,
      serverCart,
      setItemMutating,
      userId,
    ],
  );

  const replaceAndAddItem = useCallback(async () => {
    if (!pendingConflictItem) {
      return;
    }

    const { item, meta, quantity } = pendingConflictItem;

    if (!isCustomer) {
      const resolvedName = meta?.restaurantName || 'Restaurant';
      const nextCart: GuestCartState = {
        restaurantId: item.restaurantId,
        restaurantName: resolvedName,
        restaurantCity: meta?.restaurantCity || item.city || null,
        restaurantState: meta?.restaurantState || item.state || null,
        items: [
          {
            foodItemId: item.id,
            name: item.name,
            unitPrice: item.price,
            lineSubtotal: item.price * quantity,
            quantity,
            vegetarian: item.vegetarian,
            imageUrl: item.imageUrl,
            restaurantId: item.restaurantId,
            restaurantName: resolvedName,
            category: item.category,
          },
        ],
      };
      persistGuestCart(nextCart);
      setGuestCart(nextCart);
      setPendingConflictItem(null);
      toast.success(`Started a new cart from ${resolvedName}`);
      return;
    }

    if (inFlightClearRef.current || inFlightItemsRef.current.has(item.id)) {
      return;
    }

    inFlightClearRef.current = true;
    setIsClearingCart(true);
    setItemMutating(item.id, true);
    try {
      await cartApi.clearCart();
      const updated = await cartApi.addItem({ foodItemId: item.id, quantity });
      queryClient.setQueryData(cartQueryKey(userId), updated);
      setPendingConflictItem(null);
      toast.success(`Started a new cart from ${updated.restaurantName ?? meta?.restaurantName ?? 'this restaurant'}`);
    } catch (error) {
      const parsed = getCustomerFriendlyError(
        error,
        'Could not switch restaurants in your cart. Please try again.',
      );
      toast.error(parsed.message);
      void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
    } finally {
      inFlightClearRef.current = false;
      setIsClearingCart(false);
      setItemMutating(item.id, false);
    }
  }, [isCustomer, pendingConflictItem, queryClient, setItemMutating, userId]);

  const cancelConflict = useCallback(() => {
    setPendingConflictItem(null);
  }, []);

  const resolveLoginSyncConflict = useCallback(
    async (strategy: 'keep_server' | 'use_guest') => {
      if (!pendingLoginSyncConflict || !isCustomer || !userId) {
        setPendingLoginSyncConflict(null);
        return;
      }

      if (strategy === 'keep_server') {
        clearGuestCartOnly();
        setPendingLoginSyncConflict(null);
        toast.info(`Kept your saved cart from ${pendingLoginSyncConflict.serverRestaurantName}.`);
        return;
      }

      setIsSyncingCart(true);
      setIsClearingCart(true);
      try {
        await cartApi.clearCart();
        let latestCart: CartResponse | null = null;
        for (const item of pendingLoginSyncConflict.guestItems) {
          latestCart = await cartApi.addItem({
            foodItemId: item.foodItemId,
            quantity: Math.min(MAX_ITEM_QUANTITY, item.quantity),
          });
        }
        if (latestCart) {
          queryClient.setQueryData(cartQueryKey(userId), latestCart);
        } else {
          void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
        }
        clearGuestCartOnly();
        setPendingLoginSyncConflict(null);
        toast.success(`Updated your cart with items from ${pendingLoginSyncConflict.guestRestaurantName}.`);
      } catch (error) {
        const parsed = getCustomerFriendlyError(error, 'Could not replace your saved cart right now.');
        toast.error(parsed.message);
        void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
      } finally {
        setIsSyncingCart(false);
        setIsClearingCart(false);
      }
    },
    [clearGuestCartOnly, isCustomer, pendingLoginSyncConflict, queryClient, userId],
  );

  const removeItem = useCallback(
    async (foodItemId: string) => {
      if (!isCustomer) {
        setGuestCart((prev) => {
          const nextItems = prev.items.filter((i) => i.foodItemId !== foodItemId);
          const nextCart: GuestCartState =
            nextItems.length === 0
              ? EMPTY_GUEST_CART
              : {
                  ...prev,
                  items: nextItems,
                };
          persistGuestCart(nextCart);
          return nextCart;
        });
        toast.info('Item removed from cart');
        return;
      }

      if (inFlightItemsRef.current.has(foodItemId)) {
        return;
      }
      setItemMutating(foodItemId, true);
      try {
        const updated = await cartApi.removeItem(foodItemId);
        queryClient.setQueryData(cartQueryKey(userId), updated);
        toast.info('Item removed from cart');
      } catch (error) {
        const parsed = getCustomerFriendlyError(error, 'Could not remove this item from your cart.');
        toast.error(parsed.message);
        void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
      } finally {
        setItemMutating(foodItemId, false);
      }
    },
    [isCustomer, queryClient, setItemMutating, userId],
  );

  const updateQuantity = useCallback(
    async (foodItemId: string, quantity: number) => {
      if (quantity <= 0) {
        await removeItem(foodItemId);
        return;
      }

      if (quantity > MAX_ITEM_QUANTITY) {
        toast.error(`You can order up to ${MAX_ITEM_QUANTITY} units of a single dish.`);
        return;
      }

      if (!isCustomer) {
        setGuestCart((prev) => {
          const nextItems = prev.items.map((item) =>
            item.foodItemId === foodItemId
              ? { ...item, quantity, lineSubtotal: item.unitPrice * quantity }
              : item,
          );
          const nextCart: GuestCartState = {
            ...prev,
            items: nextItems,
          };
          persistGuestCart(nextCart);
          return nextCart;
        });
        return;
      }

      if (inFlightItemsRef.current.has(foodItemId)) {
        return;
      }
      setItemMutating(foodItemId, true);
      try {
        const updated = await cartApi.updateItemQuantity(foodItemId, { quantity });
        queryClient.setQueryData(cartQueryKey(userId), updated);
      } catch (error) {
        const parsed = getCustomerFriendlyError(error, 'Could not update item quantity.');
        toast.error(parsed.message);
        void queryClient.invalidateQueries({ queryKey: cartQueryKey(userId) });
      } finally {
        setItemMutating(foodItemId, false);
      }
    },
    [isCustomer, queryClient, removeItem, setItemMutating, userId],
  );

  const clearCart = useCallback(async () => {
    if (!isCustomer) {
      clearGuestCartOnly();
      setPendingConflictItem(null);
      toast.info('Cart cleared');
      return;
    }

    if (inFlightClearRef.current) {
      return;
    }
    inFlightClearRef.current = true;
    setIsClearingCart(true);
    try {
      const updated = await cartApi.clearCart();
      queryClient.setQueryData(cartQueryKey(userId), updated);
      setPendingConflictItem(null);
      toast.info('Cart cleared');
    } catch (error) {
      const parsed = getCustomerFriendlyError(error, 'Could not clear your cart right now.');
      toast.error(parsed.message);
    } finally {
      inFlightClearRef.current = false;
      setIsClearingCart(false);
    }
  }, [clearGuestCartOnly, isCustomer, queryClient, userId]);

  const getItemQuantity = useCallback(
    (foodItemId: string) => items.find((item) => item.foodItemId === foodItemId)?.quantity ?? 0,
    [items],
  );

  const isCartLocationMismatch = Boolean(
    items.length > 0 &&
      restaurantCity &&
      restaurantCity.trim().toLowerCase() !== selectedLocation.city.trim().toLowerCase(),
  );

  const errorMessage =
    isCustomer && serverCartQuery.isError
      ? getCustomerFriendlyError(
          serverCartQuery.error,
          'Unable to load your saved cart right now.',
        ).message
      : null;

  const value = useMemo(
    () => ({
      items,
      restaurantId: effectiveRestaurantId,
      restaurantName,
      restaurantCity,
      restaurantState,
      itemCount,
      subtotal,
      totalAmount,
      isDrawerOpen,
      isServerCart: isCustomer,
      isLoading: isCustomer ? serverCartQuery.isLoading : false,
      isError: isCustomer ? serverCartQuery.isError : false,
      errorMessage,
      mutatingItemIds,
      isClearingCart,
      isSyncingCart,
      canOrder,
      deliveryLocation,
      isCartLocationMismatch,
      pendingConflictItem,
      pendingLoginSyncConflict,
      openDrawer,
      closeDrawer,
      setDeliveryLocation,
      switchLocationToCartCity,
      refetchCart,
      addItem,
      replaceAndAddItem,
      cancelConflict,
      resolveLoginSyncConflict,
      updateQuantity,
      removeItem,
      clearCart,
      getItemQuantity,
    }),
    [
      items,
      effectiveRestaurantId,
      restaurantName,
      restaurantCity,
      restaurantState,
      itemCount,
      subtotal,
      totalAmount,
      isDrawerOpen,
      isCustomer,
      serverCartQuery.isLoading,
      serverCartQuery.isError,
      errorMessage,
      mutatingItemIds,
      isClearingCart,
      isSyncingCart,
      canOrder,
      deliveryLocation,
      isCartLocationMismatch,
      pendingConflictItem,
      pendingLoginSyncConflict,
      openDrawer,
      closeDrawer,
      setDeliveryLocation,
      switchLocationToCartCity,
      refetchCart,
      addItem,
      replaceAndAddItem,
      cancelConflict,
      resolveLoginSyncConflict,
      updateQuantity,
      removeItem,
      clearCart,
      getItemQuantity,
    ],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}
