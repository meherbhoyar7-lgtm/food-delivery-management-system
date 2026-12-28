import { createContext } from 'react';
import type { FoodItemResponse } from '../types/api.types';

export interface CartItem {
  foodItemId: string;
  name: string;
  unitPrice: number;
  lineSubtotal: number;
  quantity: number;
  vegetarian: boolean | null;
  imageUrl?: string | null;
  restaurantId: string;
  restaurantName: string;
  category?: string;
}

export interface AddItemRestaurantMeta {
  restaurantName?: string | null;
  restaurantCity?: string | null;
  restaurantState?: string | null;
}

export function cartQueryKey(userId?: string | null) {
  return ['cart', userId || 'anonymous'] as const;
}

export interface PendingConflictItem {
  item: FoodItemResponse;
  meta?: AddItemRestaurantMeta;
  quantity: number;
}

export interface PendingLoginSyncConflict {
  serverRestaurantId: string;
  serverRestaurantName: string;
  serverItemCount: number;
  guestRestaurantId: string;
  guestRestaurantName: string;
  guestItems: CartItem[];
}

export interface CartContextValue {
  items: CartItem[];
  restaurantId: string | null;
  restaurantName: string | null;
  restaurantCity: string | null;
  restaurantState: string | null;
  itemCount: number;
  subtotal: number;
  totalAmount: number;
  isDrawerOpen: boolean;
  isServerCart: boolean;
  isLoading: boolean;
  isError: boolean;
  errorMessage: string | null;
  mutatingItemIds: string[];
  isClearingCart: boolean;
  isSyncingCart: boolean;
  canOrder: boolean;
  deliveryLocation: string;
  isCartLocationMismatch: boolean;
  pendingConflictItem: PendingConflictItem | null;
  pendingLoginSyncConflict: PendingLoginSyncConflict | null;
  openDrawer: () => void;
  closeDrawer: () => void;
  setDeliveryLocation: (location: string) => void;
  switchLocationToCartCity: () => void;
  refetchCart: () => Promise<void>;
  addItem: (
    item: FoodItemResponse,
    meta?: AddItemRestaurantMeta,
    quantity?: number,
  ) => Promise<void> | void;
  replaceAndAddItem: () => Promise<void> | void;
  cancelConflict: () => void;
  resolveLoginSyncConflict: (strategy: 'keep_server' | 'use_guest') => Promise<void>;
  updateQuantity: (foodItemId: string, quantity: number) => Promise<void> | void;
  removeItem: (foodItemId: string) => Promise<void> | void;
  clearCart: () => Promise<void> | void;
  getItemQuantity: (foodItemId: string) => number;
}

export const CartContext = createContext<CartContextValue | null>(null);
