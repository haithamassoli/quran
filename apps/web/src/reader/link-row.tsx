import { ChevronRight } from "lucide-react";
import { useId } from "react";

/** The chevron of a row that opens a screen points the way the page reads. */
export function Chevron() {
  return <ChevronRight aria-hidden="true" className="size-5 shrink-0 rtl:rotate-180" />;
}

export function LinkRow({
  title,
  summary,
  disabled,
  onClick,
}: {
  title: string;
  summary?: string;
  disabled?: boolean;
  onClick: () => void;
}) {
  const id = useId();
  return (
    <button
      type="button"
      className="settings-row"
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
      <Chevron />
    </button>
  );
}
