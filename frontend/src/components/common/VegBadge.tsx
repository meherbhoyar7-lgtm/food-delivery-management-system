interface VegBadgeProps {
  vegetarian: boolean;
  showLabel?: boolean;
}

export function VegBadge({ vegetarian, showLabel = false }: VegBadgeProps) {
  return (
    <span
      className="inline-flex items-center gap-1.5"
      title={vegetarian ? 'Vegetarian' : 'Non-Vegetarian'}
    >
      <span
        className={`flex h-4 w-4 items-center justify-center rounded-[4px] border-[1.5px] ${
          vegetarian ? 'border-[#16A34A]' : 'border-[#DC2626]'
        }`}
      >
        <span
          className={`h-2 w-2 rounded-full ${
            vegetarian ? 'bg-[#16A34A]' : 'bg-[#DC2626]'
          }`}
        />
      </span>
      {showLabel ? (
        <span className="text-xs font-medium text-[#64748B]">
          {vegetarian ? 'Veg' : 'Non-Veg'}
        </span>
      ) : null}
    </span>
  );
}
