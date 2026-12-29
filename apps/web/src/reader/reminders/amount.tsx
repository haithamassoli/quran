import { Minus, Plus } from "lucide-react";
import type { ReactNode } from "react";
import { RepeatingStep } from "../repeating-step";

/** A row with a number and a step either way, which holding repeats. */
export function Amount({
  title,
  detail,
  label,
  less,
  more,
  value,
  step = 1,
  min,
  max,
  onChange,
}: {
  title: string;
  detail?: ReactNode;
  /** The [value] as it is written. */
  label: string;
  less: string;
  more: string;
  value: number;
  step?: number;
  min: number;
  max: number;
  onChange: (value: number) => void;
}) {
  return (
    <div className="settings-row">
      <span className="min-w-0 flex-1">
        {title}
        {detail}
      </span>
      <RepeatingStep label={less} enabled={value > min} step={() => onChange(value - step)}>
        <Minus aria-hidden />
      </RepeatingStep>
      <span aria-live="polite" className="w-12 text-center font-semibold">
        {label}
      </span>
      <RepeatingStep label={more} enabled={value < max} step={() => onChange(value + step)}>
        <Plus aria-hidden />
      </RepeatingStep>
    </div>
  );
}
