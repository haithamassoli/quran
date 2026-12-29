import { useId } from "react";
import type { SettingId } from "./settings-catalog";
import { ReaderSwitch } from "./switch";

/** A whole row that turns its switch, its summary under the title; the switch is named by the title alone. */
export function SwitchRow({
  title,
  summary,
  checked,
  onChange,
  disabled,
  setting,
}: {
  title: string;
  summary: string;
  checked: boolean;
  onChange: () => void;
  /** Another setting has to be on first. */
  disabled?: boolean;
  /** Its name in settings-catalog.ts, for the search of Settings to lead to it. */
  setting?: SettingId;
}) {
  const id = useId();
  return (
    <label className="settings-row cursor-pointer" data-setting={setting}>
      <span className="flex-1">
        <span id={`${id}-title`} className="block">
          {title}
        </span>
        <small id={`${id}-summary`} className="block text-muted-foreground">
          {summary}
        </small>
      </span>
      <ReaderSwitch
        aria-labelledby={`${id}-title`}
        aria-describedby={`${id}-summary`}
        checked={checked}
        disabled={disabled}
        onChange={onChange}
      />
    </label>
  );
}
