import { useState, type FormEvent } from 'react';
import { AlertCircle, X } from 'lucide-react';
import type {
  FoodItemRequest,
  FoodItemResponse,
  MenuRequest,
  MenuResponse,
  RestaurantRequest,
  RestaurantResponse,
} from '../../types/api.types';
import { extractApiError } from '../../utils/apiError';
import { CITY_SUMMARIES } from '../../utils/locationCatalog';
import { Button } from '../common/Button';
import { SmartImage } from '../common/SmartImage';

interface RestaurantFormModalProps {
  open: boolean;
  initial?: RestaurantResponse | null;
  onClose: () => void;
  onSubmit: (payload: RestaurantRequest) => Promise<void>;
}

const DEFAULT_COVER_SUGGESTIONS = [
  {
    label: 'Biryani & Grill',
    url: 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80',
  },
  {
    label: 'Modern Bistro',
    url: 'https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=900&q=80',
  },
  {
    label: 'Artisan Pizza',
    url: 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=900&q=80',
  },
];

export function RestaurantFormModal({ open, initial, onClose, onSubmit }: RestaurantFormModalProps) {
  if (!open) {
    return null;
  }
  return (
    <RestaurantFormDialog
      key={initial?.id ?? 'new-kitchen'}
      initial={initial}
      onClose={onClose}
      onSubmit={onSubmit}
    />
  );
}

function RestaurantFormDialog({
  initial,
  onClose,
  onSubmit,
}: Omit<RestaurantFormModalProps, 'open'>) {
  const [restaurantName, setRestaurantName] = useState(initial?.restaurantName ?? '');
  const [description, setDescription] = useState(initial?.description ?? '');
  const [cuisineInput, setCuisineInput] = useState(
    initial ? initial.cuisineTypes.join(', ') : 'North Indian, Biryani',
  );
  const [address, setAddress] = useState(initial?.address ?? '');
  const [locality, setLocality] = useState(initial?.locality ?? '');
  const [city, setCity] = useState(initial?.city ?? '');
  const [stateName, setStateName] = useState(initial?.state ?? '');
  const [postalCode, setPostalCode] = useState(initial?.postalCode ?? '');
  const [contactNumber, setContactNumber] = useState(initial?.contactNumber ?? '');
  const [email, setEmail] = useState(initial?.email ?? '');
  const [openingTime, setOpeningTime] = useState(
    initial?.openingTime ? initial.openingTime.slice(0, 5) : '09:00',
  );
  const [closingTime, setClosingTime] = useState(
    initial?.closingTime ? initial.closingTime.slice(0, 5) : '23:00',
  );
  const [imageUrl, setImageUrl] = useState(
    initial ? (initial.imageUrl ?? '') : DEFAULT_COVER_SUGGESTIONS[0].url,
  );
  const [acceptingOrders, setAcceptingOrders] = useState(initial?.acceptingOrders ?? true);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    const cuisines = cuisineInput
      .split(',')
      .map((c) => c.trim())
      .filter(Boolean);

    if (
      !restaurantName.trim() ||
      cuisines.length === 0 ||
      !address.trim() ||
      !contactNumber.trim() ||
      !email.trim()
    ) {
      setErrorMsg('Please fill in kitchen name, cuisines, address, phone, and email.');
      return;
    }

    setSaving(true);
    try {
      await onSubmit({
        restaurantName: restaurantName.trim(),
        description: description.trim() || undefined,
        cuisineTypes: cuisines,
        address: address.trim(),
        locality: locality.trim() || undefined,
        city: city.trim() || undefined,
        state: stateName.trim() || undefined,
        country: 'India',
        postalCode: postalCode.trim() || undefined,
        contactNumber: contactNumber.trim(),
        email: email.trim(),
        openingTime,
        closingTime,
        acceptingOrders,
        imageUrl: imageUrl.trim() || undefined,
      });
      onClose();
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save kitchen details.');
      const firstValidation = Object.values(parsed.validationErrors)[0];
      setErrorMsg(firstValidation || parsed.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4" role="dialog" aria-modal="true">
      <div className="fixed inset-0 bg-black/55 backdrop-blur-xs" onClick={onClose} />
      <div className="relative z-10 max-h-[92vh] w-full max-w-2xl overflow-y-auto rounded-3xl border border-[#EAE6DF] bg-white p-6 shadow-2xl">
        <div className="flex items-center justify-between border-b border-[#EAE6DF] pb-4">
          <div>
            <h3 className="font-display text-xl font-bold text-[#1C1E24]">
              {initial ? 'Edit Kitchen Storefront' : 'Register New Kitchen'}
            </h3>
            <p className="text-xs text-[#64748B]">
              Updates reflect immediately on the public CraveRoute customer marketplace.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-xl p-2 text-[#64748B] hover:bg-[#FAF8F4] hover:text-[#1C1E24] cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          {errorMsg ? (
            <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-[#DC2626]">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Kitchen Name *</label>
              <input
                type="text"
                value={restaurantName}
                onChange={(e) => setRestaurantName(e.target.value)}
                placeholder="e.g. Spice Courtyard"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">
                Cuisines (comma separated) *
              </label>
              <input
                type="text"
                value={cuisineInput}
                onChange={(e) => setCuisineInput(e.target.value)}
                placeholder="North Indian, Biryani, Kebabs"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Story / Description</label>
            <textarea
              rows={2}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Signature cooking style, specialties, and freshness promise"
              className="w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Full Street Address *</label>
            <input
              type="text"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              placeholder="12th Main, Indiranagar, Bengaluru"
              className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
              required
            />
          </div>

          <div className="grid gap-3 sm:grid-cols-4">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">City *</label>
              <input
                type="text"
                list="craveroute-city-options"
                value={city}
                onChange={(e) => {
                  const nextCity = e.target.value;
                  setCity(nextCity);
                  const matched = CITY_SUMMARIES.find(
                    (c) => c.city.toLowerCase() === nextCity.trim().toLowerCase(),
                  );
                  if (matched && !stateName.trim()) {
                    setStateName(matched.state);
                  }
                }}
                placeholder="Mumbai"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
              <datalist id="craveroute-city-options">
                {CITY_SUMMARIES.map((c) => (
                  <option key={c.city} value={c.city} />
                ))}
              </datalist>
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Locality</label>
              <input
                type="text"
                value={locality}
                onChange={(e) => setLocality(e.target.value)}
                placeholder="Bandra West"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">State</label>
              <input
                type="text"
                value={stateName}
                onChange={(e) => setStateName(e.target.value)}
                placeholder="Maharashtra"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Postal Code</label>
              <input
                type="text"
                value={postalCode}
                onChange={(e) => setPostalCode(e.target.value)}
                placeholder="400050"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
              />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Contact Phone *</label>
              <input
                type="tel"
                value={contactNumber}
                onChange={(e) => setContactNumber(e.target.value)}
                placeholder="+91 9876543210"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Contact Email *</label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="kitchen@craveroute.com"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Opening Time *</label>
              <input
                type="time"
                value={openingTime}
                onChange={(e) => setOpeningTime(e.target.value)}
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Closing Time *</label>
              <input
                type="time"
                value={closingTime}
                onChange={(e) => setClosingTime(e.target.value)}
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
            <label className="flex items-center gap-2.5 self-end rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2.5 text-sm font-semibold text-[#1C1E24] cursor-pointer">
              <input
                type="checkbox"
                checked={acceptingOrders}
                onChange={(e) => setAcceptingOrders(e.target.checked)}
                className="h-4 w-4 accent-[#F45B27]"
              />
              <span>Accepting Orders</span>
            </label>
          </div>

          <div>
            <div className="mb-1.5 flex items-center justify-between gap-2">
              <label className="text-xs font-semibold text-[#1C1E24]">Cover Photo URL</label>
              <div className="flex flex-wrap gap-1.5">
                {DEFAULT_COVER_SUGGESTIONS.map((preset) => (
                  <button
                    key={preset.label}
                    type="button"
                    onClick={() => setImageUrl(preset.url)}
                    className="rounded-full bg-[#FAF8F4] px-2.5 py-0.5 text-[11px] font-semibold text-[#64748B] hover:bg-[#FFF1EC] hover:text-[#F45B27] cursor-pointer"
                  >
                    {preset.label}
                  </button>
                ))}
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-4">
              <input
                type="url"
                value={imageUrl}
                onChange={(e) => setImageUrl(e.target.value)}
                placeholder="https://images.unsplash.com/..."
                className="h-10 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none sm:col-span-3"
              />
              <div className="h-14 overflow-hidden rounded-xl border border-[#EAE6DF]">
                <SmartImage
                  src={imageUrl}
                  alt={restaurantName || 'Cover preview'}
                  fallbackLabel="Preview"
                  accentSeed={restaurantName || 'preview'}
                />
              </div>
            </div>
          </div>

          <div className="flex items-center justify-end gap-3 border-t border-[#EAE6DF] pt-4">
            <Button type="button" variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {initial ? 'Save Kitchen Changes' : 'Create Kitchen'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

interface MenuFormModalProps {
  open: boolean;
  initial?: MenuResponse | null;
  onClose: () => void;
  onSubmit: (payload: MenuRequest) => Promise<void>;
}

export function MenuFormModal({ open, initial, onClose, onSubmit }: MenuFormModalProps) {
  if (!open) {
    return null;
  }
  return (
    <MenuFormDialog
      key={initial?.id ?? 'new-menu'}
      initial={initial}
      onClose={onClose}
      onSubmit={onSubmit}
    />
  );
}

function MenuFormDialog({ initial, onClose, onSubmit }: Omit<MenuFormModalProps, 'open'>) {
  const [menuName, setMenuName] = useState(initial?.menuName ?? '');
  const [description, setDescription] = useState(initial?.description ?? '');
  const [active, setActive] = useState(initial?.active ?? true);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    if (!menuName.trim()) {
      setErrorMsg('Menu name is required.');
      return;
    }
    setSaving(true);
    try {
      await onSubmit({
        menuName: menuName.trim(),
        description: description.trim() || undefined,
        active,
      });
      onClose();
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save menu section.');
      setErrorMsg(parsed.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4" role="dialog" aria-modal="true">
      <div className="fixed inset-0 bg-black/55 backdrop-blur-xs" onClick={onClose} />
      <div className="relative z-10 w-full max-w-md rounded-3xl border border-[#EAE6DF] bg-white p-6 shadow-2xl">
        <div className="flex items-center justify-between border-b border-[#EAE6DF] pb-4">
          <h3 className="font-display text-lg font-bold text-[#1C1E24]">
            {initial ? 'Edit Menu Section' : 'Create Menu Section'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-xl p-1.5 text-[#64748B] hover:bg-[#FAF8F4] hover:text-[#1C1E24] cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          {errorMsg ? (
            <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-[#DC2626]">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          ) : null}

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Menu Title *</label>
            <input
              type="text"
              value={menuName}
              onChange={(e) => setMenuName(e.target.value)}
              placeholder="e.g. Signature Biryanis"
              className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
              required
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Description</label>
            <textarea
              rows={2}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Short description shown under this section"
              className="w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
            />
          </div>

          <label className="flex items-center gap-2.5 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2.5 text-sm font-semibold text-[#1C1E24] cursor-pointer">
            <input
              type="checkbox"
              checked={active}
              onChange={(e) => setActive(e.target.checked)}
              className="h-4 w-4 accent-[#F45B27]"
            />
            <span>Active on storefront menu</span>
          </label>

          <div className="flex items-center justify-end gap-3 border-t border-[#EAE6DF] pt-4">
            <Button type="button" variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {initial ? 'Update Menu' : 'Create Menu'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

interface FoodItemFormModalProps {
  open: boolean;
  initial?: FoodItemResponse | null;
  onClose: () => void;
  onSubmit: (payload: FoodItemRequest) => Promise<void>;
}

const DISH_CATEGORIES = [
  'Biryani',
  'Main Course',
  'Starters',
  'Pizza',
  'Burgers',
  'South Indian',
  'Chinese',
  'Street Food',
  'Desserts',
  'Beverages',
  'Breads',
  'Combos',
];

const DISH_IMAGE_SUGGESTIONS = [
  {
    label: 'Biryani',
    url: 'https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=800&q=80',
  },
  {
    label: 'Curry',
    url: 'https://images.unsplash.com/photo-1588166524941-3bf61a9c41db?auto=format&fit=crop&w=800&q=80',
  },
  {
    label: 'Pizza',
    url: 'https://images.unsplash.com/photo-1513104890138-7c749659a591?auto=format&fit=crop&w=800&q=80',
  },
  {
    label: 'Dessert',
    url: 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=800&q=80',
  },
];

export function FoodItemFormModal({ open, initial, onClose, onSubmit }: FoodItemFormModalProps) {
  if (!open) {
    return null;
  }
  return (
    <FoodItemFormDialog
      key={initial?.id ?? 'new-dish'}
      initial={initial}
      onClose={onClose}
      onSubmit={onSubmit}
    />
  );
}

function FoodItemFormDialog({
  initial,
  onClose,
  onSubmit,
}: Omit<FoodItemFormModalProps, 'open'>) {
  const [name, setName] = useState(initial?.name ?? '');
  const [description, setDescription] = useState(initial?.description ?? '');
  const [category, setCategory] = useState(initial?.category ?? 'Main Course');
  const [price, setPrice] = useState(initial ? String(initial.price) : '249');
  const [prepMinutes, setPrepMinutes] = useState(
    initial ? String(initial.preparationTimeMinutes) : '20',
  );
  const [imageUrl, setImageUrl] = useState(
    initial ? (initial.imageUrl ?? '') : DISH_IMAGE_SUGGESTIONS[0].url,
  );
  const [vegetarian, setVegetarian] = useState(initial?.vegetarian ?? true);
  const [available, setAvailable] = useState(initial?.available ?? true);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    const parsedPrice = Number(price);
    const parsedPrep = Number.parseInt(prepMinutes, 10);

    if (!name.trim() || !category.trim() || Number.isNaN(parsedPrice) || parsedPrice <= 0) {
      setErrorMsg('Please enter a valid dish name, category, and positive price.');
      return;
    }
    if (Number.isNaN(parsedPrep) || parsedPrep <= 0) {
      setErrorMsg('Preparation time must be at least 1 minute.');
      return;
    }

    setSaving(true);
    try {
      await onSubmit({
        name: name.trim(),
        description: description.trim() || undefined,
        category: category.trim(),
        price: parsedPrice,
        preparationTimeMinutes: parsedPrep,
        imageUrl: imageUrl.trim() || undefined,
        vegetarian,
        available,
      });
      onClose();
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save dish details.');
      const firstValidation = Object.values(parsed.validationErrors)[0];
      setErrorMsg(firstValidation || parsed.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4" role="dialog" aria-modal="true">
      <div className="fixed inset-0 bg-black/55 backdrop-blur-xs" onClick={onClose} />
      <div className="relative z-10 max-h-[92vh] w-full max-w-xl overflow-y-auto rounded-3xl border border-[#EAE6DF] bg-white p-6 shadow-2xl">
        <div className="flex items-center justify-between border-b border-[#EAE6DF] pb-4">
          <h3 className="font-display text-lg font-bold text-[#1C1E24]">
            {initial ? 'Edit Dish' : 'Add New Dish'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-xl p-1.5 text-[#64748B] hover:bg-[#FAF8F4] hover:text-[#1C1E24] cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          {errorMsg ? (
            <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-sm text-[#DC2626]">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Dish Name *</label>
              <input
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g. Hyderabadi Paneer Biryani"
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Category *</label>
              <input
                type="text"
                list="craveroute-dish-categories"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
              <datalist id="craveroute-dish-categories">
                {DISH_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat} />
                ))}
              </datalist>
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Description</label>
            <textarea
              rows={2}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Ingredients, spice note, or serving size"
              className="w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">Price (₹) *</label>
              <input
                type="number"
                step="0.5"
                min="1"
                value={price}
                onChange={(e) => setPrice(e.target.value)}
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-[#1C1E24]">
                Prep Time (mins) *
              </label>
              <input
                type="number"
                min="1"
                value={prepMinutes}
                onChange={(e) => setPrepMinutes(e.target.value)}
                className="h-10 w-full rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none"
                required
              />
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <label className="flex items-center gap-2.5 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2.5 text-sm font-semibold text-[#1C1E24] cursor-pointer">
              <input
                type="checkbox"
                checked={vegetarian}
                onChange={(e) => setVegetarian(e.target.checked)}
                className="h-4 w-4 accent-[#16A34A]"
              />
              <span>Vegetarian Dish</span>
            </label>
            <label className="flex items-center gap-2.5 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 py-2.5 text-sm font-semibold text-[#1C1E24] cursor-pointer">
              <input
                type="checkbox"
                checked={available}
                onChange={(e) => setAvailable(e.target.checked)}
                className="h-4 w-4 accent-[#F45B27]"
              />
              <span>Available to Order</span>
            </label>
          </div>

          <div>
            <div className="mb-1.5 flex items-center justify-between gap-2">
              <label className="text-xs font-semibold text-[#1C1E24]">Dish Photo URL</label>
              <div className="flex flex-wrap gap-1.5">
                {DISH_IMAGE_SUGGESTIONS.map((preset) => (
                  <button
                    key={preset.label}
                    type="button"
                    onClick={() => setImageUrl(preset.url)}
                    className="rounded-full bg-[#FAF8F4] px-2.5 py-0.5 text-[11px] font-semibold text-[#64748B] hover:bg-[#FFF1EC] hover:text-[#F45B27] cursor-pointer"
                  >
                    {preset.label}
                  </button>
                ))}
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-4">
              <input
                type="url"
                value={imageUrl}
                onChange={(e) => setImageUrl(e.target.value)}
                placeholder="https://images.unsplash.com/..."
                className="h-10 rounded-xl border border-[#EAE6DF] bg-[#FAF8F4] px-3 text-sm text-[#1C1E24] focus:border-[#F45B27] focus:bg-white focus:outline-none sm:col-span-3"
              />
              <div className="h-14 overflow-hidden rounded-xl border border-[#EAE6DF]">
                <SmartImage
                  src={imageUrl}
                  alt={name || 'Dish preview'}
                  fallbackLabel="Preview"
                  accentSeed={name || 'dish'}
                />
              </div>
            </div>
          </div>

          <div className="flex items-center justify-end gap-3 border-t border-[#EAE6DF] pt-4">
            <Button type="button" variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" isLoading={saving}>
              {initial ? 'Save Dish Changes' : 'Add Dish'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

interface ConfirmActionModalProps {
  open: boolean;
  title: string;
  description: string;
  confirmLabel: string;
  loading?: boolean;
  onCancel: () => void;
  onConfirm: () => Promise<void> | void;
}

export function ConfirmActionModal({
  open,
  title,
  description,
  confirmLabel,
  loading = false,
  onCancel,
  onConfirm,
}: ConfirmActionModalProps) {
  if (!open) {
    return null;
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4" role="dialog" aria-modal="true">
      <div className="fixed inset-0 bg-black/55 backdrop-blur-xs" onClick={onCancel} />
      <div className="relative z-10 w-full max-w-sm rounded-3xl border border-[#EAE6DF] bg-white p-6 shadow-2xl">
        <h3 className="font-display text-lg font-bold text-[#1C1E24]">{title}</h3>
        <p className="mt-2 text-sm text-[#64748B]">{description}</p>
        <div className="mt-5 flex justify-end gap-2.5">
          <Button type="button" variant="outline" size="sm" onClick={onCancel}>
            Keep
          </Button>
          <Button type="button" variant="danger" size="sm" isLoading={loading} onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </div>
      </div>
    </div>
  );
}
