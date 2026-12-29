import { useTranslations } from "next-intl";
import { useId } from "react";

/** Two inclusive ends in the same unit, for a khatma or a memorization target. */
export function RangeEnds<T extends { from: number; to: number }>({
  range,
  numbers,
  name,
  onChange,
}: {
  range: T;
  numbers: number[];
  name: (number: number) => string;
  onChange: (next: T) => void;
}) {
  const id = useId();
  const t = useTranslations("Wird");
  return (
    <div className="@container grid gap-2">
      {(["from", "to"] as const).map((end) => (
        <div
          key={end}
          className="grid min-w-0 grid-cols-[auto_minmax(0,1fr)] items-center gap-1 @2xs:row-start-1 @2xs:grid-cols-1"
        >
          <label htmlFor={`${id}-${end}`} className="px-1 text-sm text-muted-foreground">
            {t(end === "from" ? "rangeFrom" : "rangeTo")}
          </label>
          <select
            id={`${id}-${end}`}
            className="pill w-full min-w-0 bg-muted"
            value={range[end]}
            onChange={(event) => {
              const value = Number(event.target.value);
              onChange({
                ...range,
                [end]: value,
                // The end does not come before the beginning.
                ...(end === "from" ? { to: Math.max(value, range.to) } : null),
              });
            }}
          >
            {numbers
              .filter((number) => end === "from" || number >= range.from)
              .map((number) => (
                <option key={number} value={number}>
                  {name(number)}
                </option>
              ))}
          </select>
        </div>
      ))}
    </div>
  );
}
