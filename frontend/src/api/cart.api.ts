import type {
  AddToCartRequest,
  CartResponse,
  UpdateCartItemRequest,
} from '../types/order.types';
import { apiClient } from './axios';

export const cartApi = {
  async getCart(): Promise<CartResponse> {
    const { data } = await apiClient.get<CartResponse>('/api/cart');
    return data;
  },

  async addItem(payload: AddToCartRequest): Promise<CartResponse> {
    const { data } = await apiClient.post<CartResponse>('/api/cart/items', payload);
    return data;
  },

  async updateItemQuantity(
    foodItemId: string,
    payload: UpdateCartItemRequest,
  ): Promise<CartResponse> {
    const { data } = await apiClient.patch<CartResponse>(
      `/api/cart/items/${foodItemId}`,
      payload,
    );
    return data;
  },

  async removeItem(foodItemId: string): Promise<CartResponse> {
    const { data } = await apiClient.delete<CartResponse>(`/api/cart/items/${foodItemId}`);
    return data;
  },

  async clearCart(): Promise<CartResponse> {
    const { data } = await apiClient.delete<CartResponse>('/api/cart');
    return data;
  },
};
