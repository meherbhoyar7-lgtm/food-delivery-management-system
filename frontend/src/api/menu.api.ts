import type { MenuRequest, MenuResponse } from '../types/api.types';
import { apiClient } from './axios';

export const menuApi = {
  async getMenusByRestaurant(restaurantId: string): Promise<MenuResponse[]> {
    const { data } = await apiClient.get<MenuResponse[]>(
      `/api/restaurants/${restaurantId}/menus`,
    );
    return data;
  },

  async createMenu(restaurantId: string, payload: MenuRequest): Promise<MenuResponse> {
    const { data } = await apiClient.post<MenuResponse>(
      `/api/restaurant/restaurants/${restaurantId}/menus`,
      payload,
    );
    return data;
  },

  async updateMenu(menuId: string, payload: MenuRequest): Promise<MenuResponse> {
    const { data } = await apiClient.put<MenuResponse>(`/api/restaurant/menus/${menuId}`, payload);
    return data;
  },

  async deleteMenu(menuId: string): Promise<void> {
    await apiClient.delete(`/api/restaurant/menus/${menuId}`);
  },
};