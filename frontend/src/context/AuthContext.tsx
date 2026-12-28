import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { authApi } from '../api/auth.api';
import { registerUnauthorizedListener } from '../api/axios';
import type { LoginRequest, RegistrationRequest, UserResponse } from '../types/api.types';
import { tokenStorage } from '../utils/tokenStorage';
import { AuthContext } from './authContextInstance';

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [token, setToken] = useState<string | null>(() => tokenStorage.get());
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isBootstrapping, setIsBootstrapping] = useState<boolean>(() => Boolean(tokenStorage.get()));

  const clearSession = useCallback(() => {
    tokenStorage.clear();
    setToken(null);
    setUser(null);
    queryClient.clear();
  }, [queryClient]);

  useEffect(() => {
    return registerUnauthorizedListener(() => {
      clearSession();
      toast.error('Your session expired. Please sign in again.');
    });
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    const existingToken = tokenStorage.get();
    if (!existingToken) {
      return;
    }

    authApi
      .getCurrentUser()
      .then((profile) => {
        if (!active) {
          return;
        }
        setToken(existingToken);
        setUser(profile);
      })
      .catch(() => {
        if (!active) {
          return;
        }
        tokenStorage.clear();
        setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (active) {
          setIsBootstrapping(false);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (payload: LoginRequest): Promise<UserResponse> => {
    const authResponse = await authApi.login(payload);
    tokenStorage.set(authResponse.token);
    setToken(authResponse.token);
    setUser(authResponse.user);
    return authResponse.user;
  }, []);

  const register = useCallback(async (payload: RegistrationRequest): Promise<UserResponse> => {
    const authResponse = await authApi.register(payload);
    tokenStorage.set(authResponse.token);
    setToken(authResponse.token);
    setUser(authResponse.user);
    return authResponse.user;
  }, []);

  const logout = useCallback(() => {
    clearSession();
    toast.success('Signed out successfully.');
  }, [clearSession]);

  const refreshProfile = useCallback(async (): Promise<UserResponse> => {
    const profile = await authApi.getCurrentUser();
    setUser(profile);
    return profile;
  }, []);

  const value = useMemo(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(token && user),
      isBootstrapping,
      login,
      register,
      logout,
      refreshProfile,
    }),
    [user, token, isBootstrapping, login, register, logout, refreshProfile],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
