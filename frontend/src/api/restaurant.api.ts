import type { PagedResponse, RestaurantRequest, RestaurantResponse } from '../types/api.types';
import { apiClient } from './axios';

export interface SearchRestaurantsParams {
  keyword?: string;
  city?: string;
  state?: string;
  locality?: string;
  cuisine?: string;
  openNow?: boolean;
  sort?: 'rating' | 'name' | 'open';
  page?: number;
  size?: number;
}

export const restaurantApi = {
  async searchRestaurants({
    keyword = '',
    city,
    state,
    locality,
    cuisine,
    openNow,
    sort,
    page = 0,
    size = 12,
  }: SearchRestaurantsParams = {}): Promise<PagedResponse<RestaurantResponse>> {
    const params: Record<string, string | number | boolean> = { keyword, page, size };
    if (city && city.trim()) {
      params.city = city.trim();
    }
    if (state && state.trim()) {
      params.state = state.trim();
    }
    if (locality && locality.trim()) {
      params.locality = locality.trim();
    }
    if (cuisine && cuisine.trim()) {
      params.cuisine = cuisine.trim();
    }
    if (typeof openNow === 'boolean' && openNow) {
      params.openNow = true;
    }
    if (sort) {
      params.sort = sort;
    }

    const { data } = await apiClient.get<PagedResponse<RestaurantResponse>>(
      '/api/restaurants/search',
      { params },
    );
    return data;
  },

  async getRestaurantById(id: string): Promise<RestaurantResponse> {
    const { data } = await apiClient.get<RestaurantResponse>(`/api/restaurants/${id}`);
    return data;
  },

  async getMyRestaurants(page = 0, size = 12): Promise<PagedResponse<RestaurantResponse>> {
    const { data } = await apiClient.get<PagedResponse<RestaurantResponse>>(
      '/api/restaurant/restaurants/my',
      {
        params: { page, size },
      },
    );
    return data;
  },

  async createRestaurant(payload: RestaurantRequest): Promise<RestaurantResponse> {
    const { data } = await apiClient.post<RestaurantResponse>('/api/restaurant/restaurants', payload);
    return data;
  },

  async updateRestaurant(id: string, payload: RestaurantRequest): Promise<RestaurantResponse> {
    const { data } = await apiClient.put<RestaurantResponse>(
      `/api/restaurant/restaurants/${id}`,
      payload,
    );
    return data;
  },

  async updateAcceptingOrders(id: string, acceptingOrders: boolean): Promise<RestaurantResponse> {
    const { data } = await apiClient.patch<RestaurantResponse>(
      `/api/restaurant/restaurants/${id}/status`,
      { acceptingOrders },
    );
    return data;
  },

  async deleteRestaurant(id: string): Promise<void> {
    await apiClient.delete(`/api/restaurant/restaurants/${id}`);
  },
};
