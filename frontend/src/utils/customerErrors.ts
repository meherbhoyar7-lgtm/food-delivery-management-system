import { extractApiError } from './apiError';

export interface CustomerErrorDetails {
  message: string;
  status: number | null;
  validationErrors: Record<string, string>;
  isConflict: boolean;
  isUnauthorized: boolean;
}

const TECHNICAL_JARGON_PATTERN =
  /\b(api|backend|http\s*\d{3}|jwt|mongodb|atlas|server exception|internal server error|stack trace|network error)\b/i;

/**
 * Translates thrown HTTP/network errors into reassuring, plain-language customer messages
 * without exposing technical terminology.
 */
export function getCustomerFriendlyError(
  error: unknown,
  fallback = 'We could not complete your request right now. Please try again.',
): CustomerErrorDetails {
  const parsed = extractApiError(error, fallback);

  if (parsed.isNetworkError) {
    return {
      message:
        'Unable to reach CraveRoute right now. Please check your internet connection and try again.',
      status: null,
      validationErrors: {},
      isConflict: false,
      isUnauthorized: false,
    };
  }

  if (parsed.status === 401) {
    return {
      message: 'Please sign in to your customer account to continue.',
      status: 401,
      validationErrors: {},
      isConflict: false,
      isUnauthorized: true,
    };
  }

  if (parsed.status === 403) {
    return {
      message: 'Only customer accounts can place or manage food orders.',
      status: 403,
      validationErrors: {},
      isConflict: false,
      isUnauthorized: false,
    };
  }

  if (parsed.status !== null && parsed.status >= 500) {
    return {
      message: 'Something went wrong on our side while handling your order. Please try again shortly.',
      status: parsed.status,
      validationErrors: {},
      isConflict: false,
      isUnauthorized: false,
    };
  }

  const sanitizedMessage = TECHNICAL_JARGON_PATTERN.test(parsed.message)
    ? fallback
    : parsed.message;

  return {
    message: sanitizedMessage,
    status: parsed.status,
    validationErrors: parsed.validationErrors,
    isConflict: parsed.status === 409,
    isUnauthorized: false,
  };
}
