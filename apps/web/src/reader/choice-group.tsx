import { ToggleGroup } from "@ui-sdk/react/toggle";
import type { ComponentProps } from "react";

/**
 * A row of choices of which one is pressed, as buttons that say so (`aria-pressed`): a `ToggleGroup` of
 * @ui-sdk/react that one choice always keeps, with one tab stop and the arrows to move between its `Toggle`s, a press
 * choosing. For a setting with a few values that read as one control, `Segmented` (radios) fits better; for choices
 * that also act, like a timer that starts and closes its sheet, plain buttons do, since the pressed one must act
 * again.
 */
export function ChoiceGroup({
  value,
  onChange,
  ...props
}: Omit<
  ComponentProps<typeof ToggleGroup>,
  "value" | "defaultValue" | "onValueChange" | "multiple" | "deselectable" | "onChange"
> & {
  /** The `value` of the pressed `Toggle`. */
  value: string;
  onChange: (value: string) => void;
}) {
  return (
    <ToggleGroup
      {...props}
      deselectable={false}
      value={[value]}
      onValueChange={(pressed) => {
        const [chosen] = pressed;
        if (chosen !== undefined) onChange(chosen);
      }}
    />
  );
}
