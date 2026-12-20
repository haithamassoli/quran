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
import { useEffect, useRef, useState } from "react";
import { readData } from "../data";
import { useCopy } from "../notice";
import { Sheet } from "../sheet";
import { ayahCopyText } from "../study/copy";
import { parseStudyText } from "../study/text";
import type { Ayah, Catalog } from "../types";
import { NewSlot, SlotButton, SlotEditor } from "./bookmarks";
import { reference, rowClass, StorageError } from "./common";
import { lastUsedSlot, marksOf, type NavigationProps, type Slot, toggledOn } from "./library";
import { NoteEditor } from "./saved";

/** What the ayah actions need: the sheet over the page and the word panel's «خيارات الآية» both show them. */
export interface AyahActionsProps {
  catalog: Catalog;
  ayah: Ayah;
  library: NavigationProps["library"];
  /** Closes the whole sheet: a bookmark placed, a copy made. */
  onClose: () => void;
  /** «تفسير الآية»: the reader opens the study sheet on this ayah. */
  onStudy: () => void;
  /** «مشاركة»: the reader opens the share sheet on this ayah. */
  onShare: (ayah: Ayah) => void;
  /** «استمع من هنا»: the reader recites from this ayah. Left out while memorizing. */
  onListen?: (ayah: Ayah) => void;
}

type Props = AyahActionsProps & NavigationProps;

/** The ayah sheet opened from the page: the ayah's reference over its actions. */
export function AyahSheet({ catalog, ayah, library, onClose, onStudy, onShare, onListen }: Props) {
  const actions = { catalog, ayah, library, onClose, onStudy, onShare, onListen };
  return (
    <Sheet
      title={reference(catalog, ayah.key)}
      onClose={onClose}
      actions={<AyahHeaderActions {...actions} />}
    >
      <AyahActions {...actions} />
    </Sheet>
  );
}

/** «نسخ الآية» and «مشاركة», beside the sheet's title. */
export function AyahHeaderActions({
  catalog,
  ayah,
  onClose,
  onShare,
}: Pick<AyahActionsProps, "catalog" | "ayah" | "onClose" | "onShare">) {
  const t = useTranslations("Navigation");
  const copy = useCopy();
  return (
    <>
      <button
        type="button"
        className="icon-btn"
        onClick={() => {
          // The sheet closes first, so that the message shows, and is read out, over the page as it does in
          // the native app; the copy still starts within the click that allows it.
          onClose();
          void copy(ayahCopyText(ayah.text, reference(catalog, ayah.key)), t("copiedAyah"));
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
  );
}

/** The ayah's cards: its last used bookmark and the others, listening, the star, the note and its tafsir. */
export function AyahActions({
  catalog,
  ayah,
  library,
  onClose,
  onStudy,
  onListen,
}: AyahActionsProps) {
  const t = useTranslations("Navigation");
  const [all, setAll] = useState(false);
  const [editor, setEditor] = useState<"note" | "slot">();
  // «فاصل آخر…» and the list's «رجوع» replace each other: a press that had the focus on one leaves it on the other,
  // not on the sheet.
  const other = useRef<HTMLButtonElement>(null);
  const fewer = useRef<HTMLButtonElement>(null);
  const handOver = useRef(false);
  useEffect(() => {
    if (!handOver.current) return;
    handOver.current = false;
    (all ? fewer : other).current?.focus();
  }, [all]);
  function showAll(value: boolean, from: HTMLElement) {
    handOver.current = document.activeElement === from;
    setAll(value);
  }
  const { favorite, note } = marksOf(library.saved, ayah.key);
  const last = lastUsedSlot(library.slots);
  const slots = all ? library.slots : last ? [last] : [];
  function place(slot: Slot) {
    if (library.saveSlot(toggledOn(slot, ayah))) onClose();
  }

  return (
    <>
      {/* On a phone on its side the bookmarks and listening take one half, the ayah's own marks and its tafsir the
          other (reader.css `.sheet-split`); the full list of bookmarks has the sheet to itself. */}
      <div className="sheet-split min-w-0 gap-3 p-3" data-single={all ? "" : undefined}>
        <div className="sheet-pane">
          {library.error && <StorageError />}
          {all && (
            <button
              ref={fewer}
              type="button"
              className="pill self-start justify-self-start"
              onClick={(e) => showAll(false, e.currentTarget)}
            >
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
              <button
                ref={other}
                type="button"
                className={rowClass}
                onClick={(e) => showAll(true, e.currentTarget)}
              >
                <Bookmark aria-hidden="true" className="text-primary" />
                {t("other")}
              </button>
            )}
          </div>
          {!all && onListen && (
            <div className="joins-next rounded-2xl bg-card">
              <button type="button" className={rowClass} onClick={() => onListen(ayah)}>
                <Headphones aria-hidden="true" className="text-primary" />
                {t("listenHere")}
              </button>
            </div>
          )}
        </div>
        {!all && (
          <div className="sheet-pane">
            {/* One card with «استمع من هنا» above it in a single column. */}
            <div className={`divide-y rounded-2xl bg-card ${onListen ? "joins-previous" : ""}`}>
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
          </div>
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
    </>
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
