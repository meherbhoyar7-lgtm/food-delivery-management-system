import axios from 'axios';
import type { ApiErrorResponse } from '../types/api.types';

export interface ParsedApiError {
  status: number | null;
  message: string;
  validationErrors: Record<string, string>;
  isNetworkError: boolean;
}

export function extractApiError(error: unknown, fallback = 'Something went wrong. Please try again.'): ParsedApiError {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return {
        status: null,
        message: 'We could not connect to CraveRoute right now. Please try again in a moment.',
        validationErrors: {},
        isNetworkError: true,
      };
    }

    const data = error.response.data as Partial<ApiErrorResponse> | undefined;
    const status = error.response.status;
    const validationErrors = data?.validationErrors ?? {};

    let message = data?.message;
    if (!message) {
      if (status === 401) {
        message = 'Authentication is required or your session has expired.';
      } else if (status === 403) {
        message = 'You do not have permission to perform this action.';
      } else if (status === 404) {
        message = 'The requested resource was not found.';
      } else if (status >= 500) {
        message = 'An internal server error occurred.';
      } else {
        message = fallback;
      }
    }

    return {
      status,
      message,
      validationErrors,
      isNetworkError: false,
    };
  }

  if (error instanceof Error && error.message) {
    return {
      status: null,
      message: error.message,
      validationErrors: {},
      isNetworkError: false,
    };
  }

  return {
    status: null,
    message: fallback,
    validationErrors: {},
    isNetworkError: false,
  };
}
