export type Role = 'CUSTOMER' | 'RESTAURANT' | 'DELIVERY_PARTNER' | 'ADMIN';

export interface UserResponse {
  id: string;
  fullName: string;
  email: string;
  phoneNumber: string;
  role: Role;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  restaurantName?: string | null;
  city?: string | null;
  state?: string | null;
  locality?: string | null;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresInMs: number;
  user: UserResponse;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegistrationRequest {
  fullName: string;
  email: string;
  password: string;
  phoneNumber: string;
}

export interface HealthResponse {
  status: string;
  application: string;
  database: string;
  databaseStatus: string;
  pingLatencyMs: number;
  timestamp: string;
}

export interface ApiErrorResponse {
  timestamp?: string;
  status: number;
  error: string;
  message: string;
  path?: string;
  validationErrors?: Record<string, string>;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface RestaurantResponse {
  id: string;
  ownerId: string;
  restaurantName: string;
  description: string;
  cuisineTypes: string[];
  address: string;
  locality?: string | null;
  city?: string | null;
  state?: string | null;
  country?: string | null;
  postalCode?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  contactNumber: string;
  email: string;
  openingTime: string;
  closingTime: string;
  averageRating: number;
  active: boolean;
  acceptingOrders: boolean;
  imageUrl?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface RestaurantRequest {
  restaurantName: string;
  description?: string;
  cuisineTypes: string[];
  address: string;
  contactNumber: string;
  email: string;
  openingTime: string;
  closingTime: string;
  acceptingOrders?: boolean;
  imageUrl?: string;
  locality?: string;
  city?: string;
  state?: string;
  country?: string;
  postalCode?: string;
  latitude?: number;
  longitude?: number;
}

export interface MenuResponse {
  id: string;
  restaurantId: string;
  menuName: string;
  description: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface MenuRequest {
  menuName: string;
  description?: string;
  active?: boolean;
}

export interface FoodItemResponse {
  id: string;
  restaurantId: string;
  menuId: string;
  name: string;
  description: string;
  category: string;
  price: number;
  imageUrl: string;
  vegetarian: boolean;
  available: boolean;
  preparationTimeMinutes: number;
  createdAt: string;
  updatedAt: string;
  restaurantName?: string | null;
  city?: string | null;
  state?: string | null;
  locality?: string | null;
}

export interface FoodItemRequest {
  name: string;
  description?: string;
  category: string;
  price: number;
  imageUrl?: string;
  vegetarian: boolean;
  available?: boolean;
  preparationTimeMinutes: number;
}