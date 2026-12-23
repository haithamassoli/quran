import { Bookmark, Copy, Ellipsis, NotebookPen, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { NewSlot, SlotButton, SlotEditor } from "../navigation/bookmarks";
import { reference, rowClass, StorageError } from "../navigation/common";
import { marksOf, placeOn, type Slot, slotOn, type useLibrary } from "../navigation/library";
import { NoteEditor } from "../navigation/saved";
import { notify, useCopy } from "../notice";
import { Sheet } from "../sheet";
import type { Ayah, Catalog } from "../types";
import { tafsirCopyText } from "./copy";

/**
 * The marks of one tafsir of an ayah (native `study/tafsir/TafsirMarks.kt`): its star, its note and the bookmark on
 * it, kept apart from the ayah's own (navigation/library.ts `Saved.book`), and «نسخ النص». The study sheet shows
 * them all in a row under the book's name; the tafsir mode, where a card follows every ayah, shows only what the
 * card holds already, the star and «…» for the rest, since four buttons under every card would crowd the page.
 */
interface TafsirTarget {
  ayah: Ayah;
  /** The tafsir's id, as `useTafsir` gives it. */
  book: number;
  name: string;
  /** The tafsir's text for the ayah, as stored (study markup). */
  text: string;
}

type Library = ReturnType<typeof useLibrary>;
type Props = { target: TafsirTarget; library: Library; catalog: Catalog };
type Open = "note" | "actions" | undefined;

function useTafsirMarks({ target, library, catalog }: Props) {
  const t = useTranslations("Navigation");
  const copy = useCopy();
  const { ayah, book, name, text } = target;
  const marks = marksOf(library.saved, ayah.key, book);
  const where = reference(catalog, ayah.key);
  return {
    ...marks,
    slot: slotOn(library.slots, ayah.key, book),
    heading: t("tafsirHeading", { name, reference: where }),
    // The card shows no storage error of its own, unlike the sheets: a star that could not be kept says so.
    toggleStar: () => {
      const kept = marks.favorite
        ? library.removeAyah(marks.favorite)
        : library.saveAyah(ayah, undefined, book);
      if (!kept) notify(t("storageError"));
    },
    copy: () => copy(tafsirCopyText(ayah.text, where, name, text), t("copiedText")),
  };
}

/** The study sheet's row: the star, the note, the bookmarks and «نسخ النص», after the book's [label]. */
export function TafsirMarks({ label, ...props }: Props & { label?: string }) {
  const t = useTranslations("Navigation");
  const marks = useTafsirMarks(props);
  const slotName = useSlotName();
  const [open, setOpen] = useState<Open>();
  return (
    <>
      <div className="flex items-center gap-1">
        <span className="min-w-0 flex-1 truncate text-sm text-muted-foreground">{label}</span>
        <StarButton starred={!!marks.favorite} onClick={marks.toggleStar} />
        <NoteButton noted={!!marks.note} onClick={() => setOpen("note")} />
        <button
          type="button"
          className="icon-btn shrink-0"
          aria-label={
            marks.slot ? t("placedBookmark", { name: slotName(marks.slot) }) : t("placeBookmark")
          }
          title={t("placeBookmark")}
          onClick={() => setOpen("actions")}
        >
          <SlotIcon slot={marks.slot} />
        </button>
        <button
          type="button"
          className="icon-btn shrink-0 text-primary"
          aria-label={t("copyText")}
          title={t("copyText")}
          onClick={marks.copy}
        >
          <Copy aria-hidden="true" />
        </button>
      </div>
      <TafsirNote note={marks.note?.note} onClick={() => setOpen("note")} />
      <Sheets {...props} marks={marks} open={open} onClose={() => setOpen(undefined)} />
    </>
  );
}

/** The tafsir mode's card header: the book's name, then its bookmark and note once there are, the star and «…». */
export function TafsirCardMarks(props: Props) {
  const t = useTranslations("Navigation");
  const marks = useTafsirMarks(props);
  const slotName = useSlotName();
  const [open, setOpen] = useState<Open>();
  const { name } = props.target;
  return (
    <>
      <div className="mb-1 flex items-center gap-1">
        <h3 className="min-w-0 flex-1 text-[0.875em] font-medium text-primary">{name}</h3>
        {marks.slot && (
          <button
            type="button"
            className="icon-btn shrink-0"
            aria-label={t("placedBookmark", { name: slotName(marks.slot) })}
            onClick={() => setOpen("actions")}
          >
            <SlotIcon slot={marks.slot} />
          </button>
        )}
        {marks.note && <NoteButton noted onClick={() => setOpen("note")} />}
        <StarButton starred={!!marks.favorite} onClick={marks.toggleStar} />
        <button
          type="button"
          className="icon-btn shrink-0 text-primary"
          aria-label={t("tafsirActions", { name })}
          title={t("tafsirActions", { name })}
          onClick={() => setOpen("actions")}
        >
          <Ellipsis aria-hidden="true" />
        </button>
      </div>
      <TafsirNote note={marks.note?.note} onClick={() => setOpen("note")} />
      <Sheets {...props} marks={marks} open={open} onClose={() => setOpen(undefined)} />
    </>
  );
}

function useSlotName() {
  const t = useTranslations("Navigation");
  return (slot: Slot) => slot.name || t("bookmark", { color: t(`color.${slot.color}`) });
}

function SlotIcon({ slot }: { slot?: Slot }) {
  const color = slot ? `var(--bookmark-${slot.color})` : "var(--primary)";
  return <Bookmark aria-hidden="true" color={color} fill={slot ? color : "none"} />;
}

function StarButton({ starred, onClick }: { starred: boolean; onClick: () => void }) {
  const t = useTranslations("Navigation");
  return (
    <button
      type="button"
      className="icon-btn shrink-0"
      aria-pressed={starred}
      aria-label={t("star")}
      title={t(starred ? "unstar" : "star")}
      onClick={onClick}
    >
      <Star
        aria-hidden="true"
        color={starred ? "var(--bookmark-favorite)" : "var(--primary)"}
        fill={starred ? "var(--bookmark-favorite)" : "none"}
      />
    </button>
  );
}

function NoteButton({ noted, onClick }: { noted: boolean; onClick: () => void }) {
  const t = useTranslations("Navigation");
  const label = t(noted ? "editNote" : "addNote");
  return (
    <button
      type="button"
      className="icon-btn shrink-0"
      aria-label={label}
      title={label}
      onClick={onClick}
    >
      <NotebookPen aria-hidden="true" color={noted ? "var(--bookmark-note)" : "var(--primary)"} />
    </button>
  );
}

/** The reader's note on the tafsir, in the note's own colour so it reads as theirs and not the book's. */
function TafsirNote({ note, onClick }: { note?: string; onClick: () => void }) {
  const t = useTranslations("Navigation");
  if (note === undefined) return null;
  return (
    <button
      type="button"
      className="mb-2 block w-full rounded-xl bg-[var(--highlight-note)] px-3 py-2 text-start font-sans text-base"
      onClick={onClick}
    >
      <span className="block text-sm text-muted-foreground">{t("yourNote")}</span>
      <bdi className="-mb-1 line-clamp-4 pb-1 wrap-anywhere whitespace-pre-wrap">{note}</bdi>
    </button>
  );
}

function Sheets({
  target,
  library,
  catalog,
  marks,
  open,
  onClose,
}: Props & { marks: ReturnType<typeof useTafsirMarks>; open: Open; onClose: () => void }) {
  if (open === "note")
    return (
      <NoteEditor
        library={library}
        catalog={catalog}
        item={target.ayah}
        note={marks.note}
        book={target.book}
        heading={marks.heading}
        onClose={onClose}
      />
    );
  if (open === "actions")
    return (
      <TafsirActions
        target={target}
        library={library}
        catalog={catalog}
        marks={marks}
        onClose={onClose}
      />
    );
  return null;
}

/** «…» of a tafsir: every bookmark to put on it, its star, its note and «نسخ النص» (native `TafsirActionsContent`). */
function TafsirActions({
  target,
  library,
  catalog,
  marks,
  onClose,
}: Props & { marks: ReturnType<typeof useTafsirMarks>; onClose: () => void }) {
  const t = useTranslations("Navigation");
  const [editor, setEditor] = useState<"note" | "slot">();
  const { ayah, book } = target;
  function place(slot: Slot) {
    const here = slot.placed?.key === ayah.key && slot.placed.book === book;
    if (library.saveSlot({ ...slot, placed: here ? undefined : placeOn(ayah, book) })) onClose();
  }
  return (
    <Sheet title={marks.heading} onClose={onClose}>
      <div className="grid min-w-0 grid-cols-1 gap-3 p-3">
        {library.error && <StorageError />}
        <div className="divide-y rounded-2xl bg-card">
          {library.slots.map((slot) => (
            <SlotButton key={slot.id} catalog={catalog} slot={slot} onClick={() => place(slot)} />
          ))}
          <NewSlot onClick={() => setEditor("slot")} />
        </div>
        <div className="divide-y rounded-2xl bg-card">
          <button
            type="button"
            className={rowClass}
            aria-pressed={!!marks.favorite}
            onClick={marks.toggleStar}
          >
            <Star
              aria-hidden="true"
              className="text-primary"
              fill={marks.favorite ? "currentColor" : "none"}
            />
            {t(marks.favorite ? "unstar" : "star")}
          </button>
          <button type="button" className={rowClass} onClick={() => setEditor("note")}>
            <NotebookPen aria-hidden="true" className="text-primary" />
            {t(marks.note ? "editNote" : "addNote")}
          </button>
        </div>
        <button
          type="button"
          className={`${rowClass} rounded-2xl bg-card`}
          onClick={() => {
            // Closed first, so that the message is read out from the sheet beneath, or over the page.
            onClose();
            void marks.copy();
          }}
        >
          <Copy aria-hidden="true" className="text-primary" />
          {t("copyText")}
        </button>
      </div>
      {editor === "slot" && (
        <SlotEditor
          library={library}
          ayah={ayah}
          book={book}
          onClose={() => setEditor(undefined)}
          onPlaced={onClose}
        />
      )}
      {editor === "note" && (
        <NoteEditor
          library={library}
          catalog={catalog}
          item={ayah}
          note={marks.note}
          book={book}
          heading={marks.heading}
          onClose={() => setEditor(undefined)}
        />
      )}
    </Sheet>
  );
}
