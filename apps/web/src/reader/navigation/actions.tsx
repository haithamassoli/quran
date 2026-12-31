import {
  Bookmark,
  BookOpenText,
  ChevronLeft,
  ChevronRight,
  Copy,
  GitCompareArrows,
  Headphones,
  Share2,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { Styled } from "../annotations/text";
import { readData } from "../data";
import { useCopy } from "../notice";
import { savesData } from "../preload";
import { type Beside, Sheet } from "../sheet";
import { hasCards, readSimilarPage } from "../similar/cards";
import { ayahCopyText } from "../study/copy";
import { parseStudyText } from "../study/text";
import type { Ayah, Catalog } from "../types";
import { NewSlot, SlotButton, SlotEditor, useToggleSlot } from "./bookmarks";
import { reference, rowClass, StorageError } from "./common";
import { lastUsedSlot, marksOf, type NavigationProps, type Slot } from "./library";
import { NoteEditor } from "./saved";
import { MarkTiles, NoteText, Tile, Tiles } from "./tiles";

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
  /** «المتشابهات»: the reader opens the scholars' cards of this ayah, when it has any. Left out while memorizing. */
  onSimilar?: () => void;
}

/** The ayah sheet opened from the page: the ayah's reference over its actions. */
export function AyahSheet({
  beside,
  press,
  free,
  ...props
}: AyahActionsProps & {
  beside: Beside;
  /** The press on the page that opened it, and whether it leaves the page in use (sheet.tsx). */
  press?: object;
  free: boolean;
}) {
  return (
    <Sheet
      title={reference(props.catalog, props.ayah.key)}
      beside={beside}
      press={press}
      free={free}
      onClose={props.onClose}
      actions={<AyahHeaderActions {...props} />}
    >
      {/* Another ayah pressed beside the sheet starts it anew: neither the list of bookmarks nor a text of the last one
          is left in it. */}
      <AyahActions key={props.ayah.key} {...props} />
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

/** Its last used bookmark and the others, then listening, the star and the note as tiles, and the ayah's tafsir. */
export function AyahActions({
  catalog,
  ayah,
  library,
  onClose,
  onStudy,
  onListen,
  onSimilar,
}: AyahActionsProps) {
  const t = useTranslations("Navigation");
  const similar = useTranslations("Similar");
  const resembles = useResembles(ayah.key) && onSimilar !== undefined;
  // A few kilobytes: the cards then open at once.
  useEffect(() => {
    if (resembles && !savesData()) readSimilarPage(ayah.page).catch(() => {});
  }, [resembles, ayah.page]);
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
  const toggle = useToggleSlot(library);
  function place(slot: Slot) {
    if (toggle(slot, ayah)) onClose();
  }

  return (
    <>
      {/* On a phone on its side the ayah's tafsir takes the other half (reader.css `.sheet-split`); the full list of
          bookmarks has the sheet to itself. */}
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
                on={ayah}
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
          {!all && (
            <>
              <Tiles>
                {onListen && (
                  <Tile
                    icon={Headphones}
                    label={t("listenShort")}
                    name={t("listenHere")}
                    onClick={() => onListen(ayah)}
                  />
                )}
                <MarkTiles
                  starred={!!favorite}
                  noted={!!note}
                  onStar={() => (favorite ? library.removeAyah(favorite) : library.saveAyah(ayah))}
                  onNote={() => setEditor("note")}
                />
              </Tiles>
              <NoteText note={note?.note} onClick={() => setEditor("note")} />
            </>
          )}
        </div>
        {!all && (
          <div className="sheet-pane">
            <button
              type="button"
              className={`${rowClass} flex-col items-stretch rounded-2xl bg-card`}
              onClick={onStudy}
            >
              <span className="flex items-center gap-3">
                <BookOpenText aria-hidden="true" className="text-primary" />
                <span className="flex-1 font-medium">{t("library")}</span>
                <ChevronRight
                  aria-hidden="true"
                  className="size-5 text-muted-foreground rtl:rotate-180"
                />
              </span>
              <Preview ayah={ayah} title={catalog.books[0]?.name} />
            </button>
            {/* Last, because it comes once the list is here. The lines under the words have no name: this is also how
                a screen reader gets to the cards. */}
            {resembles && (
              <button
                type="button"
                className={`${rowClass} settles rounded-2xl bg-card`}
                onClick={onSimilar}
              >
                <GitCompareArrows aria-hidden="true" className="text-primary" />
                <span className="flex-1 font-medium">{similar("short")}</span>
                <ChevronRight
                  aria-hidden="true"
                  className="size-5 text-muted-foreground rtl:rotate-180"
                />
              </button>
            )}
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

/** Whether the scholars' table has a card of the ayah [key]. */
function useResembles(key: number) {
  const [found, setFound] = useState<number>();
  useEffect(() => {
    let current = true;
    hasCards(key).then(
      (has) => {
        if (current && has) setFound(key);
      },
      // The row is one way to the cards; without the table there is nothing for it to open.
      () => {},
    );
    return () => {
      current = false;
    };
  }, [key]);
  return found === key;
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
        {parseStudyText(text).runs.map(
          (run) => run.kind !== "footnote" && <Styled key={run.offset} run={run} />,
        )}
      </span>
    </span>
  ) : null;
}
