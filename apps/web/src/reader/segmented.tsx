import { SegmentedControl, SegmentedControlItem } from "@ui-sdk/react/segmented-control";

/**
 * Connected choices with one filled selection, for a setting with a few values (the page motion, the theme): a
 * `SegmentedControl` of @ui-sdk/react, a radio group with one tab stop whose arrows choose as they move. CSS:
 * `.segmented` in reader.css.
 */
export function Segmented<T extends string>({
  label,
  value,
  choices,
  onChange,
  className,
}: {
  /** The group's name for a screen reader; the row shows it already. */
  label: string;
  /** Without one, none of the choices is what the reader has. */
  value: T | undefined;
  choices: readonly { value: T; label: string }[];
  onChange: (value: T) => void;
  className?: string;
}) {
  return (
    <SegmentedControl
      className={className ? `segmented ${className}` : "segmented"}
      aria-label={label}
      value={value ?? null}
      onValueChange={(chosen) => {
        const choice = choices.find((c) => c.value === chosen);
        if (choice) onChange(choice.value);
      }}
    >
      {choices.map((choice) => (
        <SegmentedControlItem key={choice.value} value={choice.value}>
          {choice.label}
        </SegmentedControlItem>
      ))}
    </SegmentedControl>
  );
}
