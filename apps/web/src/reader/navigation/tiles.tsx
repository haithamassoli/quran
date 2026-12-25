import type { LucideIcon } from "lucide-react";
import { NotebookPen, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import "./tiles.css";

/** What can be done with an ayah, or with one of its tafsirs, in one row of equal tiles. CSS: tiles.css. */
export function Tiles({ children }: { children: ReactNode }) {
  return <div className="action-tiles">{children}</div>;
}

export function Tile({
  icon: Icon,
  label,
  name,
  pressed,
  onClick,
}: {
  icon: LucideIcon;
  /** The short word under the icon. */
  label: string;
  /** What the tile does, in full, for a screen reader and the tooltip; it holds the [label]. */
  name?: string;
  pressed?: boolean;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      className="action-tile"
      aria-label={name}
      title={name}
      aria-pressed={pressed}
      onClick={onClick}
    >
      <Icon aria-hidden="true" />
      {label}
    </button>
  );
}

/** The star and the note, side by side in both sheets. */
export function MarkTiles({
  starred,
  noted,
  onStar,
  onNote,
}: {
  starred: boolean;
  noted: boolean;
  onStar: () => void;
  onNote: () => void;
}) {
  const t = useTranslations("Navigation");
  return (
    <>
      <Tile
        icon={Star}
        label={t("starShort")}
        name={t(starred ? "unstar" : "star")}
        pressed={starred}
        onClick={onStar}
      />
      <Tile
        icon={NotebookPen}
        label={t("noteShort")}
        name={t(noted ? "editNote" : "addNote")}
        onClick={onNote}
      />
    </>
  );
}

/** The reader's note, in the note's own colour so it reads as theirs; a press edits it. */
export function NoteText({
  note,
  className = "",
  onClick,
}: {
  note?: string;
  className?: string;
  onClick: () => void;
}) {
  const t = useTranslations("Navigation");
  if (note === undefined) return null;
  return (
    <button
      type="button"
      className={`block w-full rounded-xl bg-[var(--highlight-note)] px-3 py-2 text-start font-sans text-base ${className}`}
      onClick={onClick}
    >
      <span className="block text-sm text-muted-foreground">{t("yourNote")}</span>
      <bdi className="-mb-1 line-clamp-4 pb-1 wrap-anywhere whitespace-pre-wrap">{note}</bdi>
    </button>
  );
}
