import { useCallback, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import {
  LOCATION_HUBS,
  resolveLocationFromInput,
  type DeliveryLocation,
} from '../utils/locationCatalog';
import { LocationContext } from './locationContextInstance';

export const LOCATION_STORAGE_V2_KEY = 'craveroute_delivery_location_v2';
const LEGACY_LOCATION_STORAGE_KEY = 'craveroute_delivery_location';

function readInitialLocation(): DeliveryLocation {
  const defaultHub = LOCATION_HUBS[0]; // Indiranagar, Bengaluru
  try {
    const rawV2 = window.localStorage.getItem(LOCATION_STORAGE_V2_KEY);
    if (rawV2) {
      const parsed = JSON.parse(rawV2) as Partial<DeliveryLocation>;
      if (parsed && typeof parsed.city === 'string' && parsed.city.trim()) {
        return {
          id: parsed.id || `stored-${parsed.city.toLowerCase()}`,
          label: parsed.label || `${parsed.locality || parsed.city}, ${parsed.city}`,
          locality: parsed.locality || parsed.city,
          city: parsed.city,
          state: parsed.state || '',
          country: parsed.country || 'India',
          postalCode: parsed.postalCode,
          latitude: parsed.latitude,
          longitude: parsed.longitude,
          isCustom: parsed.isCustom,
        };
      }
    }

    const legacy = window.localStorage.getItem(LEGACY_LOCATION_STORAGE_KEY);
    if (legacy) {
      const resolved = resolveLocationFromInput(legacy);
      if (resolved) {
        return resolved;
      }
    }
  } catch {
    // Ignore storage access or JSON parse issues
  }
  return defaultHub;
}

function persistLocation(location: DeliveryLocation) {
  try {
    window.localStorage.setItem(LOCATION_STORAGE_V2_KEY, JSON.stringify(location));
    window.localStorage.setItem(LEGACY_LOCATION_STORAGE_KEY, location.label);
  } catch {
    // Ignore quota errors
  }
}

export function LocationProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [selectedLocation, setSelectedLocationState] = useState<DeliveryLocation>(readInitialLocation);

  const setLocation = useCallback(
    (nextLocation: DeliveryLocation) => {
      setSelectedLocationState(nextLocation);
      persistLocation(nextLocation);
      void queryClient.invalidateQueries({ queryKey: ['restaurants-search'] });
      void queryClient.invalidateQueries({ queryKey: ['food-items-discovery'] });
      void queryClient.invalidateQueries({ queryKey: ['related-restaurants'] });
      void queryClient.invalidateQueries({ queryKey: ['search-suggestions'] });
      toast.success(`Delivery location set to ${nextLocation.label}`);
    },
    [queryClient],
  );

  const setLocationByInput = useCallback(
    (input: string): DeliveryLocation | null => {
      const resolved = resolveLocationFromInput(input);
      if (!resolved) {
        return null;
      }
      setLocation(resolved);
      return resolved;
    },
    [setLocation],
  );

  const value = useMemo(
    () => ({
      selectedLocation,
      deliveryLocation: selectedLocation.label,
      setLocation,
      setLocationByInput,
    }),
    [selectedLocation, setLocation, setLocationByInput],
  );

  return <LocationContext.Provider value={value}>{children}</LocationContext.Provider>;
}
