import { formatNumber } from "@/lib/format";

export function NumberField({
  label,
  value,
  onChange,
  min = 1,
  max,
}: {
  label: string;
  value: number;
  onChange: (value: number) => void;
  min?: number;
  max: number;
}) {
  return (
    <label className="flex min-w-0 items-center justify-between gap-2">
      {label}
      <select
        className="pill bg-card"
        value={value}
        onChange={(event) => onChange(Number(event.target.value))}
      >
        {Array.from({ length: max - min + 1 }, (_, i) => min + i).map((n) => (
          <option key={n} value={n}>
            {formatNumber(n)}
          </option>
        ))}
      </select>
    </label>
  );
}
