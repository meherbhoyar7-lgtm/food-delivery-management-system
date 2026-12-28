import type {
  AuthResponse,
  HealthResponse,
  LoginRequest,
  RegistrationRequest,
  UserResponse,
} from '../types/api.types';
import { apiClient } from './axios';

export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/login', payload);
    return data;
  },

  async register(payload: RegistrationRequest): Promise<AuthResponse> {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/register', payload);
    return data;
  },

  async getCurrentUser(): Promise<UserResponse> {
    const { data } = await apiClient.get<UserResponse>('/api/users/me');
    return data;
  },

  async getHealth(): Promise<HealthResponse> {
    const { data } = await apiClient.get<HealthResponse>('/api/health');
    return data;
  },
};
