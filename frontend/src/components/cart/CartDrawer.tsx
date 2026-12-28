import { useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  MapPin,
  Minus,
  Plus,
  RefreshCw,
  ShoppingBag,
  Trash2,
  X,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { useCart } from '../../hooks/useCart';
import { useSelectedLocation } from '../../hooks/useSelectedLocation';
import { formatPrice } from '../../utils/foodVisuals';
import { Button } from '../common/Button';
import { Skeleton } from '../common/LoadingSkeleton';
import { SmartImage } from '../common/SmartImage';
import { VegBadge } from '../common/VegBadge';

export function CartDrawer() {
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const { selectedLocation } = useSelectedLocation();
  const {
    items,
    restaurantName,
    restaurantCity,
    itemCount,
    subtotal,
    isDrawerOpen,
    isLoading,
    isError,
    errorMessage,
    mutatingItemIds,
    isClearingCart,
    isSyncingCart,
    canOrder,
    isCartLocationMismatch,
    closeDrawer,
    updateQuantity,
    removeItem,
    clearCart,
    refetchCart,
    pendingConflictItem,
    replaceAndAddItem,
    cancelConflict,
    pendingLoginSyncConflict,
    resolveLoginSyncConflict,
    switchLocationToCartCity,
  } = useCart();

  useEffect(() => {
    if (!isDrawerOpen) {
      return;
    }
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        closeDrawer();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [closeDrawer, isDrawerOpen]);

  if (!isDrawerOpen) {
    return null;
  }

  const handleCheckout = () => {
    closeDrawer();
    if (!isAuthenticated) {
      navigate('/login', { state: { from: '/checkout' } });
      return;
    }
    navigate('/checkout');
  };

  const handleViewFullCart = () => {
    closeDrawer();
    navigate('/cart');
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end">
      <div
        className="fixed inset-0 bg-[#172033]/50 backdrop-blur-[2px] transition-opacity"
        onClick={closeDrawer}
      />

      <aside
        aria-label="Shopping cart"
        className="relative z-10 flex h-full w-full max-w-md flex-col bg-[#FAF8F4] shadow-2xl"
      >
        <div className="flex items-center justify-between border-b border-stone-200 bg-white px-5 py-4">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#FFF1EC] text-[#F45B27]">
              <ShoppingBag className="h-5 w-5" />
            </div>
            <div>
              <h2 className="font-display text-lg font-bold text-[#1C1E24]">Your Cart</h2>
              <p className="text-xs text-[#64748B]">
                {itemCount} {itemCount === 1 ? 'item' : 'items'}
                {restaurantName ? ` • ${restaurantName}` : ''}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={closeDrawer}
            aria-label="Close cart"
            className="flex h-9 w-9 items-center justify-center rounded-xl text-[#64748B] hover:bg-stone-100 hover:text-[#1C1E24] cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Login sync conflict between saved account cart and guest items */}
        {pendingLoginSyncConflict ? (
          <div className="border-b border-orange-200 bg-[#FFF5F0] p-4">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-[#F45B27]" />
              <div className="flex-1 text-sm">
                <p className="font-bold text-[#1C1E24]">Which cart would you like to keep?</p>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                  Your account already has {pendingLoginSyncConflict.serverItemCount}{' '}
                  {pendingLoginSyncConflict.serverItemCount === 1 ? 'item' : 'items'} from{' '}
                  <span className="font-semibold text-[#1C1E24]">
                    {pendingLoginSyncConflict.serverRestaurantName}
                  </span>
                  , while you also selected dishes from{' '}
                  <span className="font-semibold text-[#1C1E24]">
                    {pendingLoginSyncConflict.guestRestaurantName}
                  </span>
                  .
                </p>
                <div className="mt-3 flex flex-wrap gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={isSyncingCart}
                    onClick={() => void resolveLoginSyncConflict('keep_server')}
                  >
                    Keep Saved Cart
                  </Button>
                  <Button
                    size="sm"
                    isLoading={isSyncingCart}
                    onClick={() => void resolveLoginSyncConflict('use_guest')}
                  >
                    Use New Items
                  </Button>
                </div>
              </div>
            </div>
          </div>
        ) : null}

        {/* Single-restaurant conflict dialog */}
        {pendingConflictItem ? (
          <div className="border-b border-amber-200 bg-amber-50 p-4">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
              <div className="flex-1 text-sm">
                <p className="font-bold text-[#1C1E24]">Start a fresh cart?</p>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                  Your cart currently has dishes from{' '}
                  <span className="font-semibold text-[#1C1E24]">{restaurantName}</span>. Starting
                  with{' '}
                  <span className="font-semibold text-[#1C1E24]">
                    {pendingConflictItem.item.name}
                  </span>{' '}
                  will clear your current items.
                </p>
                <div className="mt-3 flex gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={isClearingCart}
                    onClick={cancelConflict}
                  >
                    Keep Current Cart
                  </Button>
                  <Button
                    size="sm"
                    isLoading={isClearingCart}
                    onClick={() => void replaceAndAddItem()}
                  >
                    Clear &amp; Add New
                  </Button>
                </div>
              </div>
            </div>
          </div>
        ) : null}

        {/* Delivery location mismatch notice */}
        {isCartLocationMismatch && restaurantCity ? (
          <div className="border-b border-orange-200 bg-[#FFF5F0] p-4">
            <div className="flex items-start gap-3">
              <MapPin className="mt-0.5 h-5 w-5 shrink-0 text-[#F45B27]" />
              <div className="flex-1 text-xs">
                <p className="font-bold text-[#1C1E24]">
                  Your cart belongs to {restaurantCity}
                </p>
                <p className="mt-1 leading-relaxed text-[#64748B]">
                  You are currently browsing{' '}
                  <span className="font-semibold text-[#1C1E24]">{selectedLocation.label}</span>.
                  Switch back to order from {restaurantName}, or clear your cart for{' '}
                  {selectedLocation.city}.
                </p>
                <div className="mt-3 flex flex-wrap gap-2">
                  <Button size="sm" onClick={switchLocationToCartCity}>
                    Switch back to {restaurantCity}
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    isLoading={isClearingCart}
                    onClick={() => void clearCart()}
                  >
                    Clear cart for {selectedLocation.city}
                  </Button>
                </div>
              </div>
            </div>
          </div>
        ) : null}

        {/* Main Scroll Area */}
        <div className="flex-1 overflow-y-auto px-5 py-4">
          {!canOrder && isAuthenticated ? (
            <div className="rounded-2xl border border-stone-200 bg-white p-5 text-center shadow-xs">
              <p className="text-sm font-semibold text-[#1C1E24]">
                Ordering requires a customer account
              </p>
              <p className="mt-1.5 text-xs text-[#64748B]">
                Sign in with your customer profile to build a cart and place orders.
              </p>
            </div>
          ) : isLoading || isSyncingCart ? (
            <div className="space-y-3" aria-label="Loading cart">
              {[1, 2, 3].map((row) => (
                <div
                  key={row}
                  className="flex items-center gap-3 rounded-2xl border border-stone-200/80 bg-white p-3.5"
                >
                  <Skeleton className="h-16 w-16 shrink-0 rounded-xl" />
                  <div className="flex-1 space-y-2">
                    <Skeleton className="h-4 w-3/4" />
                    <Skeleton className="h-3 w-1/3" />
                  </div>
                  <Skeleton className="h-8 w-20 rounded-xl" />
                </div>
              ))}
            </div>
          ) : isError ? (
            <div className="flex flex-col items-center justify-center rounded-2xl border border-red-200 bg-white px-5 py-10 text-center">
              <span className="mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-red-50 text-[#DC2626]">
                <AlertCircle className="h-6 w-6" />
              </span>
              <p className="text-sm font-bold text-[#1C1E24]">Unable to load your cart</p>
              <p className="mt-1 text-xs text-[#64748B]">
                {errorMessage || 'Please check your connection and try again.'}
              </p>
              <Button
                size="sm"
                variant="outline"
                className="mt-4"
                leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
                onClick={() => void refetchCart()}
              >
                Try Again
              </Button>
            </div>
          ) : items.length === 0 ? (
            <div className="flex h-full flex-col items-center justify-center text-center">
              <div className="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-[#FFF1EC] text-[#F45B27]">
                <ShoppingBag className="h-8 w-8" />
              </div>
              <h3 className="font-display text-lg font-bold text-[#1C1E24]">Your cart is empty</h3>
              <p className="mt-2 max-w-xs text-sm text-[#64748B]">
                Add biryani, pizza, dosa, or desserts from a kitchen near you to get started.
              </p>
              <Button className="mt-6" onClick={closeDrawer}>
                Explore Kitchens
              </Button>
            </div>
          ) : (
            <div className="space-y-3">
              <div className="flex items-center justify-between rounded-xl bg-white px-3.5 py-2.5 text-xs border border-stone-200/70">
                <span className="font-medium text-[#64748B]">
                  From{' '}
                  <span className="font-bold text-[#1C1E24]">
                    {restaurantName || 'Selected Restaurant'}
                  </span>
                </span>
                <button
                  type="button"
                  disabled={isClearingCart}
                  onClick={() => void clearCart()}
                  className="font-semibold text-[#DC2626] hover:underline disabled:opacity-50 cursor-pointer"
                >
                  {isClearingCart ? 'Clearing...' : 'Clear Cart'}
                </button>
              </div>

              {items.map((item) => {
                const isMutating = mutatingItemIds.includes(item.foodItemId);
                return (
                  <div
                    key={item.foodItemId}
                    className="flex items-center gap-3 rounded-2xl border border-stone-200/80 bg-white p-3.5 shadow-2xs"
                  >
                    <div className="h-16 w-16 shrink-0 overflow-hidden rounded-xl bg-stone-100">
                      <SmartImage
                        src={item.imageUrl}
                        alt={item.name}
                        accentSeed={item.foodItemId}
                        fallbackLabel={item.name}
                        className="h-full w-full object-cover"
                      />
                    </div>

                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-1.5">
                        {item.vegetarian !== null ? (
                          <VegBadge vegetarian={item.vegetarian} />
                        ) : null}
                        <p className="truncate text-sm font-bold text-[#1C1E24]">{item.name}</p>
                      </div>
                      <p className="mt-1 text-xs font-semibold text-[#64748B]">
                        {formatPrice(item.unitPrice)} each
                      </p>
                      <p className="mt-0.5 text-xs font-bold text-[#1C1E24]">
                        Subtotal: {formatPrice(item.lineSubtotal)}
                      </p>
                    </div>

                    <div className="flex flex-col items-end gap-2">
                      <div className="inline-flex items-center rounded-xl border border-[#F45B27]/30 bg-[#FFF5F0]">
                        <button
                          type="button"
                          disabled={isMutating}
                          onClick={() => void updateQuantity(item.foodItemId, item.quantity - 1)}
                          aria-label={`Decrease quantity for ${item.name}`}
                          className="px-2 py-1 text-[#DE4A19] hover:bg-[#F45B27]/10 disabled:opacity-50 cursor-pointer"
                        >
                          <Minus className="h-3.5 w-3.5" />
                        </button>
                        <span className="min-w-[24px] text-center text-xs font-bold text-[#1C1E24]">
                          {isMutating ? '...' : item.quantity}
                        </span>
                        <button
                          type="button"
                          disabled={isMutating || item.quantity >= 50}
                          onClick={() => void updateQuantity(item.foodItemId, item.quantity + 1)}
                          aria-label={`Increase quantity for ${item.name}`}
                          className="px-2 py-1 text-[#DE4A19] hover:bg-[#F45B27]/10 disabled:opacity-50 cursor-pointer"
                        >
                          <Plus className="h-3.5 w-3.5" />
                        </button>
                      </div>
                      <button
                        type="button"
                        disabled={isMutating}
                        onClick={() => void removeItem(item.foodItemId)}
                        className="inline-flex items-center gap-1 text-[11px] font-medium text-[#64748B] hover:text-[#DC2626] disabled:opacity-50 cursor-pointer"
                      >
                        <Trash2 className="h-3 w-3" />
                        Remove
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Cart Footer */}
        {items.length > 0 && canOrder && !isError ? (
          <div className="border-t border-stone-200 bg-white p-5">
            <div className="mb-3 space-y-1.5 text-sm">
              <div className="flex items-center justify-between text-[#64748B]">
                <span>Item Subtotal ({itemCount})</span>
                <span className="font-semibold text-[#1C1E24]">{formatPrice(subtotal)}</span>
              </div>
              <p className="text-[11px] text-[#64748B]">
                Delivery fee &amp; applicable taxes are calculated at checkout confirmation.
              </p>
            </div>

            <div className="space-y-2">
              <Button
                fullWidth
                size="lg"
                disabled={Boolean(pendingLoginSyncConflict) || isSyncingCart || isClearingCart}
                rightIcon={<ArrowRight className="h-4 w-4" />}
                onClick={handleCheckout}
              >
                {isAuthenticated ? 'Proceed to Checkout' : 'Sign In to Checkout'}
              </Button>
              <Link
                to="/cart"
                onClick={handleViewFullCart}
                className="block w-full rounded-xl border border-stone-200 py-2.5 text-center text-xs font-semibold text-[#1C1E24] transition hover:bg-stone-50"
              >
                View Full Cart &amp; Details
              </Link>
            </div>
          </div>
        ) : null}
      </aside>
    </div>
  );
}
