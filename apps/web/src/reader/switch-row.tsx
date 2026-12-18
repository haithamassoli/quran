import { useId } from "react";
import { ReaderSwitch } from "./switch";

/** A whole row that turns its switch, its summary under the title; the switch is named by the title alone. */
export function SwitchRow({
  title,
  summary,
  checked,
  onChange,
}: {
  title: string;
  summary: string;
  checked: boolean;
  onChange: () => void;
}) {
  const id = useId();
  return (
    <label className="settings-row cursor-pointer">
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
        onChange={onChange}
      />
    </label>
  );
}
