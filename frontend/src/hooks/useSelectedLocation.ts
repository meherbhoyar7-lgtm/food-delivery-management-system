import { useContext } from 'react';
import { LocationContext } from '../context/locationContextInstance';

export function useSelectedLocation() {
  const ctx = useContext(LocationContext);
  if (!ctx) {
    throw new Error('useSelectedLocation must be used inside LocationProvider');
  }
  return ctx;
}
