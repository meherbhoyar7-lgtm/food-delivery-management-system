import { Link } from 'react-router-dom';
import { Clock, MapPin, Star } from 'lucide-react';
import type { RestaurantResponse } from '../../types/api.types';
import { formatCuisineTag, formatTimeDisplay } from '../../utils/foodVisuals';
import { SmartImage } from '../common/SmartImage';

interface RestaurantCardProps {
  restaurant: RestaurantResponse;
}

export function RestaurantCard({ restaurant }: RestaurantCardProps) {
  const cuisinesText = restaurant.cuisineTypes.slice(0, 3).map(formatCuisineTag).join(' · ');

  return (
    <Link
      to={`/restaurants/${restaurant.id}`}
      className="group flex flex-col overflow-hidden rounded-2xl border border-[#EAE6DF] bg-white shadow-[0_2px_10px_rgba(28,30,36,0.04)] transition-all duration-200 hover:-translate-y-1 hover:border-[#F45B27]/35 hover:shadow-[0_16px_32px_rgba(28,30,36,0.09)]"
    >
      <div className="relative aspect-[16/10] w-full overflow-hidden bg-stone-100">
        <SmartImage
          src={restaurant.imageUrl}
          alt={restaurant.restaurantName}
          fallbackLabel={restaurant.restaurantName}
          accentSeed={restaurant.id}
          className="transition-transform duration-300 group-hover:scale-105"
        />
        <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-black/65 via-black/10 to-transparent" />

        <div className="absolute left-3 top-3">
          {restaurant.acceptingOrders ? (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-white/95 px-2.5 py-1 text-[11px] font-bold text-[#16A34A] shadow-xs">
              <span className="h-1.5 w-1.5 rounded-full bg-[#16A34A]" />
              Open Now
            </span>
          ) : (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[#1C1E24]/90 px-2.5 py-1 text-[11px] font-bold text-white">
              Currently Closed
            </span>
          )}
        </div>

        <div className="absolute bottom-3 left-3 right-3 flex items-center justify-between gap-2 text-white">
          <span className="inline-flex items-center gap-1.5 rounded-lg bg-[#1C1E24]/80 px-2.5 py-1 text-[11px] font-semibold backdrop-blur-xs">
            <Clock className="h-3 w-3 text-[#FF7849]" />
            {formatTimeDisplay(restaurant.openingTime)} – {formatTimeDisplay(restaurant.closingTime)}
          </span>
        </div>
      </div>

      <div className="flex flex-1 flex-col justify-between p-4">
        <div>
          <div className="flex items-start justify-between gap-2">
            <h3 className="truncate font-display text-base font-bold text-[#1C1E24] transition-colors group-hover:text-[#F45B27]">
              {restaurant.restaurantName}
            </h3>
            <span className="inline-flex shrink-0 items-center gap-1 rounded-lg bg-emerald-600 px-2 py-0.5 text-xs font-bold text-white shadow-xs">
              <span>{restaurant.averageRating > 0 ? restaurant.averageRating.toFixed(1) : 'New'}</span>
              <Star className="h-3 w-3 fill-white text-white" />
            </span>
          </div>

          <p className="mt-1 truncate text-xs font-medium text-[#64748B]">
            {cuisinesText || 'Multi-cuisine kitchen'}
          </p>
        </div>

        <div className="mt-3 flex items-center gap-1.5 border-t border-[#F1EDE6] pt-3 text-xs text-[#64748B]">
          <MapPin className="h-3.5 w-3.5 shrink-0 text-[#F45B27]" />
          <span className="truncate">{restaurant.address}</span>
        </div>
      </div>
    </Link>
  );
}