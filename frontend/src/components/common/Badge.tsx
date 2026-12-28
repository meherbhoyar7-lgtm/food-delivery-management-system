import type { ReactNode } from 'react';

export type BadgeTone = 'brand' | 'navy' | 'success' | 'danger' | 'warning' | 'neutral';

interface BadgeProps {
  tone?: BadgeTone;
  children: ReactNode;
  className?: string;
}

const TONE_CLASSES: Record<BadgeTone, string> = {
  brand: 'bg-[#FFF1EC] text-[#DE4A19] border-[#F45B27]/20',
  navy: 'bg-[#172033]/8 text-[#172033] border-[#172033]/15',
  success: 'bg-emerald-50 text-[#16A34A] border-emerald-200',
  danger: 'bg-red-50 text-[#DC2626] border-red-200',
  warning: 'bg-amber-50 text-amber-700 border-amber-200',
  neutral: 'bg-stone-100 text-[#64748B] border-stone-200',
};

export function Badge({ tone = 'neutral', children, className = '' }: BadgeProps) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${TONE_CLASSES[tone]} ${className}`}
    >
      {children}
    </span>
  );
}
