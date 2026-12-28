import type { FoodItemRequest, FoodItemResponse, PagedResponse } from '../types/api.types';
import { apiClient } from './axios';

export interface SearchFoodItemsParams {
  keyword?: string;
  city?: string;
  state?: string;
  locality?: string;
  page?: number;
  size?: number;
}

export interface FilterFoodItemsParams {
  keyword?: string;
  category?: string;
  vegetarian?: boolean;
  minPrice?: number;
  maxPrice?: number;
  sort?: 'price_asc' | 'price_desc' | 'prep_time' | 'name';
  city?: string;
  state?: string;
  locality?: string;
  page?: number;
  size?: number;
}

export const foodItemApi = {
  async getItemsByRestaurant(
    restaurantId: string,
    page = 0,
    size = 50,
  ): Promise<PagedResponse<FoodItemResponse>> {
    const { data } = await apiClient.get<PagedResponse<FoodItemResponse>>(
      `/api/restaurants/${restaurantId}/items`,
      {
        params: { page, size },
      },
    );
    return data;
  },

  async getFoodItemById(id: string): Promise<FoodItemResponse> {
    const { data } = await apiClient.get<FoodItemResponse>(`/api/food-items/${id}`);
    return data;
  },

  async searchFoodItems({
    keyword = '',
    city,
    state,
    locality,
    page = 0,
    size = 12,
  }: SearchFoodItemsParams = {}): Promise<PagedResponse<FoodItemResponse>> {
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

    const { data } = await apiClient.get<PagedResponse<FoodItemResponse>>(
      '/api/food-items/search',
      { params },
    );
    return data;
  },

  async filterFoodItems({
    keyword,
    category,
    vegetarian,
    minPrice,
    maxPrice,
    sort,
    city,
    state,
    locality,
    page = 0,
    size = 12,
  }: FilterFoodItemsParams = {}): Promise<PagedResponse<FoodItemResponse>> {
    const params: Record<string, string | number | boolean> = { page, size };
    if (city && city.trim()) {
      params.city = city.trim();
    }
    if (state && state.trim()) {
      params.state = state.trim();
    }
    if (locality && locality.trim()) {
      params.locality = locality.trim();
    }
    if (keyword && keyword.trim()) {
      params.keyword = keyword.trim();
    }
    if (category && category.trim()) {
      params.category = category.trim();
    }
    if (typeof vegetarian === 'boolean') {
      params.vegetarian = vegetarian;
    }
    if (typeof minPrice === 'number') {
      params.minPrice = minPrice;
    }
    if (typeof maxPrice === 'number') {
      params.maxPrice = maxPrice;
    }
    if (sort) {
      params.sort = sort;
    }

    const { data } = await apiClient.get<PagedResponse<FoodItemResponse>>(
      '/api/food-items/filter',
      { params },
    );
    return data;
  },

  async createFoodItem(menuId: string, payload: FoodItemRequest): Promise<FoodItemResponse> {
    const { data } = await apiClient.post<FoodItemResponse>(
      `/api/restaurant/menus/${menuId}/items`,
      payload,
    );
    return data;
  },

  async updateFoodItem(foodItemId: string, payload: FoodItemRequest): Promise<FoodItemResponse> {
    const { data } = await apiClient.put<FoodItemResponse>(
      `/api/restaurant/food-items/${foodItemId}`,
      payload,
    );
    return data;
  },

  async updateAvailability(foodItemId: string, available: boolean): Promise<FoodItemResponse> {
    const { data } = await apiClient.patch<FoodItemResponse>(
      `/api/restaurant/food-items/${foodItemId}/availability`,
      { available },
    );
    return data;
  },

  async deleteFoodItem(foodItemId: string): Promise<void> {
    await apiClient.delete(`/api/restaurant/food-items/${foodItemId}`);
  },
};