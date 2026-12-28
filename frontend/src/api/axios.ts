import axios from 'axios';
import { tokenStorage } from '../utils/tokenStorage';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim() || 'http://localhost:8080';

type UnauthorizedListener = () => void;
let unauthorizedListener: UnauthorizedListener | null = null;

export function registerUnauthorizedListener(listener: UnauthorizedListener): () => void {
  unauthorizedListener = listener;
  return () => {
    if (unauthorizedListener === listener) {
      unauthorizedListener = null;
    }
  };
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 12000,
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const requestUrl = error?.config?.url as string | undefined;
    const isAuthAttempt =
      requestUrl?.includes('/api/auth/login') || requestUrl?.includes('/api/auth/register');

    if (error?.response?.status === 401 && !isAuthAttempt && tokenStorage.get()) {
      tokenStorage.clear();
      unauthorizedListener?.();
    }
    return Promise.reject(error);
  },
);
