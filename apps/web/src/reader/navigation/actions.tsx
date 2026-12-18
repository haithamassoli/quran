import {
  Bookmark,
  ChevronLeft,
  ChevronRight,
  Copy,
  Headphones,
  Library,
  NotebookPen,
  Share2,
  Star,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { readData } from "../data";
import { useCopy } from "../notice";
import { Sheet } from "../sheet";
import { ayahCopyText } from "../study/copy";
import { parseStudyText } from "../study/text";
import type { Ayah } from "../types";
import { NewSlot, SlotButton, SlotEditor } from "./bookmarks";
import { reference, rowClass, StorageError } from "./common";
import { marksOf, type NavigationProps, placeOn, type Slot } from "./library";
import { NoteEditor } from "./saved";

interface Props extends NavigationProps {
  ayah: Ayah;
  onStudy: () => void;
  /** «مشاركة»: the reader opens the share sheet on this ayah. */
  onShare: (ayah: Ayah) => void;
  /** «استمع من هنا»: the reader recites from this ayah. Left out while memorizing. */
  onListen?: (ayah: Ayah) => void;
}

export function AyahSheet({ catalog, ayah, library, onClose, onStudy, onShare, onListen }: Props) {
  const t = useTranslations("Navigation");
  const [all, setAll] = useState(false);
  const [editor, setEditor] = useState<"note" | "slot">();
  const copy = useCopy();
  const title = reference(catalog, ayah.key);
  const { favorite, note } = marksOf(library.saved, ayah.key);
  const slots = all
    ? library.slots
    : library.slots.toSorted((a, b) => (b.placed?.at ?? 0) - (a.placed?.at ?? 0)).slice(0, 1);
  // A bookmark on one of the ayah's tafsirs moves to the ayah itself instead of coming off.
  function place(slot: Slot) {
    const placed =
      slot.placed?.key === ayah.key && slot.placed.book === undefined ? undefined : placeOn(ayah);
    if (library.saveSlot({ ...slot, placed })) onClose();
  }

  return (
    <Sheet
      title={title}
      onClose={onClose}
      actions={
        <>
          <button
            type="button"
            className="icon-btn"
            onClick={() => {
              // The sheet closes first, so that the message shows, and is read out, over the page as it does in
              // the native app; the copy still starts within the click that allows it.
              onClose();
              void copy(ayahCopyText(ayah.text, title), t("copiedAyah"));
            }}
            aria-label={t("copyAyah")}
            title={t("copyAyah")}
          >
            <Copy aria-hidden="true" />
          </button>
          <button
            type="button"
            className="icon-btn"
            onClick={() => onShare(ayah)}
            aria-label={t("share")}
            title={t("share")}
          >
            <Share2 aria-hidden="true" />
          </button>
        </>
      }
    >
      <div className="grid min-w-0 grid-cols-1 gap-3 p-3">
        {library.error && <StorageError />}
        {all && (
          <button type="button" className="pill justify-self-start" onClick={() => setAll(false)}>
            <ChevronLeft className="size-5 rtl:rotate-180" aria-hidden="true" />
            {t("back")}
          </button>
        )}
        <div className="divide-y rounded-2xl bg-card">
          {slots.map((slot) => (
            <SlotButton
              key={slot.id}
              catalog={catalog}
              slot={slot}
              quick={!all}
              onClick={() => place(slot)}
            />
          ))}
          {all ? (
            <NewSlot onClick={() => setEditor("slot")} />
          ) : (
            <button type="button" className={rowClass} onClick={() => setAll(true)}>
              <Bookmark aria-hidden="true" className="text-primary" />
              {t("other")}
            </button>
          )}
        </div>
        {!all && (
          <>
            <div className="divide-y rounded-2xl bg-card">
              {onListen && (
                <button type="button" className={rowClass} onClick={() => onListen(ayah)}>
                  <Headphones aria-hidden="true" className="text-primary" />
                  {t("listenHere")}
                </button>
              )}
              <button
                type="button"
                className={rowClass}
                aria-pressed={!!favorite}
                onClick={() => (favorite ? library.removeAyah(favorite) : library.saveAyah(ayah))}
              >
                <Star
                  aria-hidden="true"
                  className="text-primary"
                  fill={favorite ? "currentColor" : "none"}
                />
                {t(favorite ? "unstar" : "star")}
              </button>
              <button type="button" className={rowClass} onClick={() => setEditor("note")}>
                <NotebookPen aria-hidden="true" className="text-primary" />
                {t(note ? "editNote" : "addNote")}
              </button>
            </div>
            <button
              type="button"
              className={`${rowClass} flex-col items-stretch rounded-2xl bg-card`}
              onClick={onStudy}
            >
              <span className="flex items-center gap-3">
                <Library aria-hidden="true" className="text-primary" />
                <span className="flex-1 font-medium">{t("library")}</span>
                <ChevronRight
                  aria-hidden="true"
                  className="size-5 text-muted-foreground rtl:rotate-180"
                />
              </span>
              <Preview ayah={ayah} title={catalog.books[0]?.name} />
            </button>
          </>
        )}
      </div>
      {editor === "slot" && (
        <SlotEditor
          library={library}
          ayah={ayah}
          onClose={() => setEditor(undefined)}
          onPlaced={onClose}
        />
      )}
      {editor === "note" && (
        <NoteEditor
          library={library}
          catalog={catalog}
          item={ayah}
          note={note}
          onClose={() => setEditor(undefined)}
        />
      )}
    </Sheet>
  );
}

/** An unavailable preview must never prevent saving an ayah or choosing another book. */
function Preview({ ayah, title }: { ayah: Ayah; title?: string }) {
  const [text, setText] = useState("");
  useEffect(() => {
    const controller = new AbortController();
    readData<Record<string, string>>(`tafsir/1/${ayah.page}`, controller.signal)
      .then((entries) => setText(entries[ayah.key] ?? ""))
      .catch(() => {});
    return () => controller.abort();
  }, [ayah.page, ayah.key]);
  return text ? (
    <span className="block w-full border-t pt-2">
      <span className="text-sm text-muted-foreground">{title}</span>
      <span className="line-clamp-3 leading-8">
        {parseStudyText(text).runs.map((run) => (run.kind === "footnote" ? "" : run.text))}
      </span>
    </span>
  ) : null;
}
