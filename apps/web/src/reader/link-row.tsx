import { ChevronRight } from "lucide-react";
import { type ReactNode, useId } from "react";
import type { SettingId } from "./settings-catalog";

/** The chevron of a row that opens a screen points the way the page reads. */
export function Chevron() {
  return <ChevronRight aria-hidden="true" className="size-5 shrink-0 rtl:rotate-180" />;
}

export function LinkRow({
  title,
  summary,
  icon = <Chevron />,
  disabled,
  onClick,
  setting,
}: {
  title: string;
  summary?: string;
  /** What the row does, for one that opens no screen: sharing, a mail. */
  icon?: ReactNode;
  disabled?: boolean;
  onClick: () => void;
  /** Its name in settings-catalog.ts, for the search of Settings to lead to it. */
  setting?: SettingId;
}) {
  const id = useId();
  return (
    <button
      type="button"
      className="settings-row"
      data-setting={setting}
      disabled={disabled}
      onClick={onClick}
      aria-label={title}
      aria-describedby={summary ? id : undefined}
    >
      <span className="flex-1 text-start">
        {title}
        {summary && (
          <small id={id} className="block text-muted-foreground">
            {summary}
          </small>
        )}
      </span>
      {icon}
    </button>
  );
}
