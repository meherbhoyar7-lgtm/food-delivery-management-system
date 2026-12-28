import { createContext } from 'react';
import type { LoginRequest, RegistrationRequest, UserResponse } from '../types/api.types';

export interface AuthContextValue {
  user: UserResponse | null;
  token: string | null;
  isAuthenticated: boolean;
  isBootstrapping: boolean;
  login: (payload: LoginRequest) => Promise<UserResponse>;
  register: (payload: RegistrationRequest) => Promise<UserResponse>;
  logout: () => void;
  refreshProfile: () => Promise<UserResponse>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
