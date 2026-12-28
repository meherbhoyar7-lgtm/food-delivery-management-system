export interface FoodCategoryItem {
  id: string;
  label: string;
  query: string;
  cuisineParam?: string;
  imageUrl: string;
}

// 12 verified, visually distinct category photographs
export const FOOD_CATEGORIES: FoodCategoryItem[] = [
  {
    id: 'biryani',
    label: 'Biryani',
    query: 'biryani',
    cuisineParam: 'Biryani',
    imageUrl:
      'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'pizza',
    label: 'Pizza',
    query: 'pizza',
    cuisineParam: 'Pizza',
    imageUrl:
      'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'burgers',
    label: 'Burgers',
    query: 'burger',
    cuisineParam: 'Burgers',
    imageUrl:
      'https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'south-indian',
    label: 'South Indian',
    query: 'south indian',
    cuisineParam: 'South Indian',
    imageUrl: 'https://cdn.dummyjson.com/recipe-images/28.webp',
  },
  {
    id: 'north-indian',
    label: 'North Indian',
    query: 'north indian',
    cuisineParam: 'North Indian',
    imageUrl:
      'https://images.unsplash.com/photo-1588166524941-3bf61a9c41db?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'chinese',
    label: 'Chinese',
    query: 'chinese',
    cuisineParam: 'Chinese',
    imageUrl:
      'https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'street-food',
    label: 'Street Food',
    query: 'street food',
    cuisineParam: 'Street Food',
    imageUrl:
      'https://images.pexels.com/photos/7625089/pexels-photo-7625089.jpeg?auto=compress&cs=tinysrgb&w=500',
  },
  {
    id: 'desserts',
    label: 'Desserts',
    query: 'desserts',
    cuisineParam: 'Desserts',
    imageUrl:
      'https://images.pexels.com/photos/15014918/pexels-photo-15014918.jpeg?auto=compress&cs=tinysrgb&w=500',
  },
  {
    id: 'beverages',
    label: 'Beverages',
    query: 'beverages',
    cuisineParam: 'Beverages',
    imageUrl: 'https://cdn.dummyjson.com/recipe-images/22.webp',
  },
  {
    id: 'healthy-food',
    label: 'Healthy Food',
    query: 'healthy',
    cuisineParam: 'Healthy Food',
    imageUrl:
      'https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'bakery',
    label: 'Bakery',
    query: 'bakery',
    cuisineParam: 'Bakery',
    imageUrl:
      'https://images.unsplash.com/photo-1555507036-ab1f4038808a?auto=format&fit=crop&w=500&q=80',
  },
  {
    id: 'cafe',
    label: 'Cafe',
    query: 'cafe',
    cuisineParam: 'Cafe',
    imageUrl:
      'https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=500&q=80',
  },
];

export interface DeliveryCityOption {
  city: string;
  areaLabel: string;
}

import {
  CITY_SUMMARIES,
  normalizeCityName,
  resolveLocationFromInput,
} from './locationCatalog';

export interface DeliveryCityOption {
  city: string;
  areaLabel: string;
}

export const DELIVERY_CITIES: DeliveryCityOption[] = CITY_SUMMARIES.map((c) => ({
  city: c.city,
  areaLabel: c.areaLabel,
}));

export const DELIVERY_LOCATIONS = DELIVERY_CITIES.map((c) => c.areaLabel);

export function extractCityFromLocation(location: string): string | null {
  const resolved = resolveLocationFromInput(location);
  if (!resolved?.city) {
    return null;
  }
  return normalizeCityName(resolved.city);
}

export function formatPrice(amount: number, currency = 'INR'): string {
  const hasFraction = Math.abs(amount % 1) > 0.001;
  try {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency,
      minimumFractionDigits: hasFraction ? 2 : 0,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `₹${amount.toFixed(hasFraction ? 2 : 0)}`;
  }
}

export function formatTimeDisplay(timeStr: string): string {
  const [hourRaw, minuteRaw] = timeStr.split(':');
  const hour = Number(hourRaw);
  const minute = Number(minuteRaw ?? '0');
  if (Number.isNaN(hour) || Number.isNaN(minute)) {
    return timeStr;
  }
  const period = hour >= 12 ? 'PM' : 'AM';
  const displayHour = hour % 12 === 0 ? 12 : hour % 12;
  return `${displayHour}:${String(minute).padStart(2, '0')} ${period}`;
}

export function formatCuisineTag(cuisine: string): string {
  return cuisine
    .split(/\s+/)
    .map((word) => (word ? word[0].toUpperCase() + word.slice(1) : ''))
    .join(' ');
}