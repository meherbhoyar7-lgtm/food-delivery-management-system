import { useState } from 'react';
import { UtensilsCrossed } from 'lucide-react';

interface SmartImageProps {
  src?: string | null;
  alt: string;
  className?: string;
  containerClassName?: string;
  fallbackLabel?: string;
  accentSeed?: string;
  loading?: 'lazy' | 'eager';
}

const FALLBACK_PALETTES = [
  'from-orange-50 to-amber-100/70 text-[#B83B12]',
  'from-rose-50 to-orange-100/70 text-[#9F2D2D]',
  'from-emerald-50 to-teal-100/60 text-[#146B43]',
  'from-amber-50 to-yellow-100/70 text-[#8F5312]',
  'from-stone-100 to-orange-50 text-[#3B3F4A]',
];

function pickPalette(seed: string): string {
  let hash = 0;
  for (let i = 0; i < seed.length; i++) {
    hash = (hash * 31 + seed.charCodeAt(i)) >>> 0;
  }
  return FALLBACK_PALETTES[hash % FALLBACK_PALETTES.length];
}

/**
 * Progressive image component with aspect-safe shimmer loading placeholder and
 * unique per-record graceful fallback without generic image repetition.
 */
export function SmartImage({
  src,
  alt,
  className = '',
  containerClassName = '',
  fallbackLabel,
  accentSeed,
  loading = 'lazy',
}: SmartImageProps) {
  const cleanSrc = src?.trim() || '';
  const [loadedSrc, setLoadedSrc] = useState<string | null>(null);
  const [erroredSrc, setErroredSrc] = useState<string | null>(null);

  const hasFailed = !cleanSrc || erroredSrc === cleanSrc;
  const isLoaded = Boolean(cleanSrc) && loadedSrc === cleanSrc;

  if (hasFailed) {
    const palette = pickPalette(accentSeed || fallbackLabel || alt);
    return (
      <div
        className={`relative flex h-full w-full flex-col items-center justify-center bg-gradient-to-br px-4 text-center ${palette} ${containerClassName}`}
        role="img"
        aria-label={alt}
      >
        <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-white/80 shadow-xs">
          <UtensilsCrossed className="h-5 w-5" />
        </span>
        <span className="mt-2 line-clamp-2 max-w-[85%] text-xs font-semibold">
          {fallbackLabel || alt}
        </span>
      </div>
    );
  }

  return (
    <div className={`relative h-full w-full overflow-hidden bg-stone-100 ${containerClassName}`}>
      {!isLoaded ? (
        <div
          aria-hidden="true"
          className="absolute inset-0 animate-pulse bg-gradient-to-r from-stone-200/70 via-stone-100 to-stone-200/70"
        />
      ) : null}
      <img
        src={cleanSrc}
        alt={alt}
        loading={loading}
        decoding="async"
        onLoad={() => setLoadedSrc(cleanSrc)}
        onError={() => setErroredSrc(cleanSrc)}
        className={`h-full w-full object-cover transition-opacity duration-300 ${
          isLoaded ? 'opacity-100' : 'opacity-0'
        } ${className}`}
      />
    </div>
  );
}