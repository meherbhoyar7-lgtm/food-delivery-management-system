import { createContext } from 'react';
import type { DeliveryLocation } from '../utils/locationCatalog';

export interface LocationContextValue {
  selectedLocation: DeliveryLocation;
  deliveryLocation: string;
  setLocation: (location: DeliveryLocation) => void;
  setLocationByInput: (input: string) => DeliveryLocation | null;
}

export const LocationContext = createContext<LocationContextValue | null>(null);
