import { Switch, SwitchThumb } from "@ui-sdk/react/switch";
import type { ComponentProps } from "react";

/**
 * A setting that takes effect at once, on or off: a `Switch` of @ui-sdk/react (a button with the switch role) drawn
 * as the phones draw theirs, the thumb at the start while off. Put it in a `label` with the setting's name, or name
 * it with `aria-labelledby`. CSS: `.reader-switch` in reader.css. Biome's `noLabelWithoutControl` cannot see the
 * button through the component: biome.json names it among the rule's `inputComponents`.
 */
export function ReaderSwitch({
  checked,
  onChange,
  ...props
}: Omit<ComponentProps<typeof Switch>, "checked" | "onCheckedChange" | "onChange"> & {
  checked: boolean;
  onChange: (checked: boolean) => void;
}) {
  return (
    <Switch
      {...props}
      className="reader-switch"
      checked={checked}
      onCheckedChange={(on) => onChange(on)}
    >
      <SwitchThumb className="reader-switch-thumb" />
    </Switch>
  );
}
