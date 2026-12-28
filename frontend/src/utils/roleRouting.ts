import type { Role } from '../types/api.types';

export function getDefaultRouteForRole(role: Role): string {
  switch (role) {
    case 'CUSTOMER':
      return '/';
    case 'RESTAURANT':
      return '/restaurant';
    case 'DELIVERY_PARTNER':
      return '/delivery';
    case 'ADMIN':
      return '/admin';
  }
}

export function getRoleDisplayLabel(role: Role): string {
  switch (role) {
    case 'CUSTOMER':
      return 'Customer';
    case 'RESTAURANT':
      return 'Restaurant Owner';
    case 'DELIVERY_PARTNER':
      return 'Delivery Partner';
    case 'ADMIN':
      return 'Administrator';
  }
}
