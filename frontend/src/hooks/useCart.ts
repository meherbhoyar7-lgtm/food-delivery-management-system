import { useContext } from 'react';
import { CartContext, type CartContextValue } from '../context/cartContextInstance';

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) {
    throw new Error('useCart must be used inside a CartProvider');
  }
  return ctx;
}
