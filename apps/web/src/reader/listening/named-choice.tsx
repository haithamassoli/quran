import { useId } from "react";

/**
 * A choice over what it means, in the sheets of the shuffle and the sleep timer (native `listening/ListeningSheet.kt`,
 * `NamedChoice`). A screen reader hears the name, then what it means as its description.
 */
export function NamedChoice({
  label,
  note,
  pressed,
  onClick,
}: {
  label: string;
  note: string;
  pressed: boolean;
  onClick: () => void;
}) {
  const id = useId();
  return (
    <button
      type="button"
      className="listen-choice"
      aria-pressed={pressed}
      aria-label={label}
      aria-describedby={id}
      onClick={onClick}
    >
      <span className="font-semibold text-base">{label}</span>
      <span id={id} className="listen-choice-note text-xs">
        {note}
      </span>
    </button>
  );
}
