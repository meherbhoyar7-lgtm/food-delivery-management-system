import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Clock, MapPin, Plus, Store, X } from 'lucide-react';
import { foodItemApi } from '../../api/foodItem.api';
import { useCart } from '../../hooks/useCart';
import { useSelectedLocation } from '../../hooks/useSelectedLocation';
import type { FoodItemResponse } from '../../types/api.types';
import { formatPrice } from '../../utils/foodVisuals';
import { normalizeCityName } from '../../utils/locationCatalog';
import { Button } from '../common/Button';
import { SmartImage } from '../common/SmartImage';
import { VegBadge } from '../common/VegBadge';

interface FoodItemModalProps {
  item: FoodItemResponse | null;
  restaurantName?: string;
  onClose: () => void;
}

export function FoodItemModal({ item, restaurantName, onClose }: FoodItemModalProps) {
  const { addItem } = useCart();
  const { selectedLocation } = useSelectedLocation();

  const { data: freshItem } = useQuery({
    queryKey: ['food-item', item?.id],
    queryFn: () => foodItemApi.getFoodItemById(item!.id),
    enabled: Boolean(item?.id),
    initialData: item ?? undefined,
  });

  if (!item) {
    return null;
  }

  const displayItem = freshItem ?? item;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className="w-full max-w-lg overflow-hidden rounded-3xl bg-white shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="relative aspect-[16/10] w-full bg-stone-100">
          <SmartImage
            src={displayItem.imageUrl}
            alt={displayItem.name}
            fallbackLabel={displayItem.name}
            accentSeed={displayItem.id}
            loading="eager"
          />
          <button
            type="button"
            onClick={onClose}
            aria-label="Close dish details"
            className="absolute right-3 top-3 flex h-9 w-9 items-center justify-center rounded-full bg-white/95 text-[#1C1E24] shadow-md transition hover:bg-white cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="p-6">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <VegBadge vegetarian={displayItem.vegetarian} showLabel />
              <span className="text-xs font-semibold uppercase tracking-wide text-[#64748B]">
                · {displayItem.category}
              </span>
            </div>
            <span className="inline-flex items-center gap-1 rounded-full bg-[#FAF8F4] px-2.5 py-1 text-xs font-medium text-[#64748B]">
              <Clock className="h-3.5 w-3.5 text-[#F45B27]" />
              {displayItem.preparationTimeMinutes} mins prep
            </span>
          </div>

          <h3 className="mt-2.5 font-display text-2xl font-bold text-[#1C1E24]">
            {displayItem.name}
          </h3>

          {displayItem.description ? (
            <p className="mt-2 text-sm leading-relaxed text-[#64748B]">{displayItem.description}</p>
          ) : null}

          <div className="mt-4 flex items-center justify-between rounded-2xl border border-[#EAE6DF] bg-[#FAF8F4] px-4 py-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-sm text-[#1C1E24]">
                <Store className="h-4 w-4 shrink-0 text-[#F45B27]" />
                <span className="truncate font-semibold">
                  {displayItem.restaurantName || restaurantName || 'Partner Kitchen'}
                </span>
              </div>
              {displayItem.city ? (
                <p className="mt-0.5 flex items-center gap-1 pl-6 text-xs text-[#64748B]">
                  <MapPin className="h-3 w-3 text-[#F45B27]" />
                  <span>
                    {displayItem.locality ? `${displayItem.locality}, ` : ''}
                    {displayItem.city}
                  </span>
                </p>
              ) : null}
            </div>
            <Link
              to={`/restaurants/${displayItem.restaurantId}`}
              onClick={onClose}
              className="shrink-0 text-xs font-bold text-[#F45B27] hover:underline"
            >
              Visit Kitchen →
            </Link>
          </div>

          <div className="mt-6 flex items-center justify-between gap-4">
            <div>
              <p className="text-xs text-[#64748B]">Item Price</p>
              <p className="font-display text-2xl font-extrabold text-[#1C1E24]">
                {formatPrice(displayItem.price)}
              </p>
            </div>
            <Button
              size="lg"
              disabled={
                !displayItem.available ||
                (Boolean(displayItem.city) &&
                  normalizeCityName(displayItem.city).toLowerCase() !==
                    normalizeCityName(selectedLocation.city).toLowerCase())
              }
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => {
                addItem(displayItem, {
                  restaurantName: displayItem.restaurantName || restaurantName,
                  restaurantCity: displayItem.city,
                  restaurantState: displayItem.state,
                });
                onClose();
              }}
            >
              {displayItem.available ? 'Add to Cart' : 'Currently Unavailable'}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}