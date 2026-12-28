interface SkeletonProps {
  className?: string;
}

export function Skeleton({ className = '' }: SkeletonProps) {
  return <div className={`animate-pulse rounded-xl bg-stone-200/80 ${className}`} />;
}

export function FullPageLoader({ label = 'Loading your workspace...' }: { label?: string }) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[#FAFAF8] px-4">
      <div className="flex items-center gap-3 rounded-2xl border border-stone-200 bg-white px-6 py-4 shadow-sm">
        <span className="h-5 w-5 animate-spin rounded-full border-2 border-[#F45B27] border-t-transparent" />
        <span className="text-sm font-medium text-[#181A20]">{label}</span>
      </div>
    </div>
  );
}
