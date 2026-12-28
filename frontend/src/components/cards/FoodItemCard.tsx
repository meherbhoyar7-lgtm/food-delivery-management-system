import { Link } from 'react-router-dom';
import { Clock, Minus, Plus } from 'lucide-react';
import { useCart } from '../../hooks/useCart';
import { useSelectedLocation } from '../../hooks/useSelectedLocation';
import type { FoodItemResponse } from '../../types/api.types';
import { formatPrice } from '../../utils/foodVisuals';
import { normalizeCityName } from '../../utils/locationCatalog';
import { SmartImage } from '../common/SmartImage';
import { VegBadge } from '../common/VegBadge';

interface FoodItemCardProps {
  item: FoodItemResponse;
  restaurantName?: string;
  onSelect?: (item: FoodItemResponse) => void;
}

export function FoodItemCard({ item, restaurantName, onSelect }: FoodItemCardProps) {
  const { addItem, updateQuantity, getItemQuantity } = useCart();
  const { selectedLocation } = useSelectedLocation();
  const quantity = getItemQuantity(item.id);
  const resolvedRestaurantName = restaurantName || item.restaurantName || undefined;
  const isOutsideLocation =
    Boolean(item.city) &&
    normalizeCityName(item.city).toLowerCase() !==
      normalizeCityName(selectedLocation.city).toLowerCase();

  return (
    <div className="group flex flex-col justify-between overflow-hidden rounded-2xl border border-[#EAE6DF] bg-white shadow-[0_2px_10px_rgba(28,30,36,0.04)] transition-all duration-200 hover:-translate-y-0.5 hover:border-[#F45B27]/35 hover:shadow-[0_14px_28px_rgba(28,30,36,0.08)]">
      <button
        type="button"
        onClick={() => onSelect?.(item)}
        className="text-left cursor-pointer focus:outline-none"
      >
        <div className="relative aspect-[16/11] w-full overflow-hidden bg-stone-100">
          <SmartImage
            src={item.imageUrl}
            alt={item.name}
            fallbackLabel={item.name}
            accentSeed={item.id}
            className={`transition-transform duration-300 group-hover:scale-105 ${
              !item.available ? 'grayscale opacity-70' : ''
            }`}
          />
          {!item.available ? (
            <span className="absolute left-3 top-3 rounded-full bg-[#1C1E24]/90 px-2.5 py-1 text-[11px] font-bold text-white">
              Unavailable
            </span>
          ) : null}
          <span className="absolute bottom-2.5 left-2.5 inline-flex items-center gap-1 rounded-lg bg-white/95 px-2 py-0.5 text-[11px] font-semibold text-[#1C1E24] shadow-xs">
            <Clock className="h-3 w-3 text-[#F45B27]" />
            {item.preparationTimeMinutes} min prep
          </span>
        </div>

        <div className="p-4 pb-2.5">
          <div className="flex items-center gap-2">
            <VegBadge vegetarian={item.vegetarian} />
            <span className="truncate text-[11px] font-semibold uppercase tracking-wide text-[#64748B]">
              {item.category}
            </span>
          </div>

          <h3 className="mt-1.5 truncate font-display text-base font-bold text-[#1C1E24] transition-colors group-hover:text-[#F45B27]">
            {item.name}
          </h3>

          {resolvedRestaurantName ? (
            <p className="mt-0.5 truncate text-xs font-semibold text-[#DF4715]">
              {resolvedRestaurantName}
              {item.city ? ` · ${item.city}` : ''}
            </p>
          ) : null}

          {item.description ? (
            <p className="mt-1.5 line-clamp-2 text-xs leading-relaxed text-[#64748B]">
              {item.description}
            </p>
          ) : null}
        </div>
      </button>

      <div className="flex items-center justify-between border-t border-[#F1EDE6] px-4 py-3">
        <div>
          <span className="font-display text-base font-extrabold text-[#1C1E24]">
            {formatPrice(item.price)}
          </span>
          {resolvedRestaurantName ? (
            <Link
              to={`/restaurants/${item.restaurantId}`}
              className="block text-[11px] font-medium text-[#64748B] hover:text-[#F45B27] hover:underline"
            >
              Visit kitchen
            </Link>
          ) : null}
        </div>

        {quantity > 0 ? (
          <div className="inline-flex items-center rounded-xl bg-[#F45B27] text-white shadow-xs">
            <button
              type="button"
              onClick={() => updateQuantity(item.id, -1)}
              aria-label={`Remove one ${item.name}`}
              className="rounded-l-xl px-2.5 py-1.5 transition hover:bg-[#DF4715] cursor-pointer"
            >
              <Minus className="h-3.5 w-3.5" />
            </button>
            <span className="px-2.5 text-xs font-bold">{quantity}</span>
            <button
              type="button"
              onClick={() => updateQuantity(item.id, 1)}
              aria-label={`Add one more ${item.name}`}
              className="rounded-r-xl px-2.5 py-1.5 transition hover:bg-[#DF4715] cursor-pointer"
            >
              <Plus className="h-3.5 w-3.5" />
            </button>
          </div>
        ) : (
          <button
            type="button"
            disabled={!item.available || isOutsideLocation}
            onClick={() =>
              addItem(item, {
                restaurantName: resolvedRestaurantName,
                restaurantCity: item.city,
                restaurantState: item.state,
              })
            }
            className="inline-flex items-center gap-1 rounded-xl border border-[#F45B27]/35 bg-[#FFF2EC] px-4 py-1.5 text-xs font-bold text-[#DF4715] transition hover:bg-[#F45B27] hover:text-white disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer"
          >
            <Plus className="h-3.5 w-3.5" />
            <span>{isOutsideLocation ? 'Other City' : 'Add'}</span>
          </button>
        )}
      </div>
    </div>
  );
}