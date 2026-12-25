import { Check, NotebookPen, Quote, Trash2, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { typedDirection } from "@/lib/typed-direction";
import { notify, useCopy } from "../notice";
import { Sheet } from "../sheet";
import { anchorOf, segmentsText } from "../study/segments";
import {
  annotationState,
  clashesWith,
  clearSelection,
  placeAnnotations,
  quotation,
  type Selection,
  type Sheet as SheetState,
  setAnnotationState,
  toggledColor,
  type Undo,
  useSurfaceState,
} from "./selection";
import {
  type Annotation,
  type AnnotationColor,
  annotationColors,
  annotationStore,
  restoredNote,
  type Saved,
  useEntryAnnotations,
  withoutNote,
} from "./store";
import { AnnotationSurface, PassageText } from "./text";
import "./annotations.css";

/**
 * The toolbar, the sheets and the undo of one place that shows annotated tafsirs (selection.ts `surface`): the tafsir
 * mode, or the study sheet. The toolbar is drawn outside the text, which the tafsir mode scales during a pinch: in the
 * reader in the tafsir mode, above its bottom bar (annotations.css), inside the study sheet's dialog there, since a
 * modal dialog leaves everything outside it inert. Escape lets go of the selection before the sheet under it hears
 * the key (sheet.tsx).
 */
export function AnnotationLayer({
  surface,
  scope,
  children,
}: {
  surface: string;
  /** What lets go of the selection when it changes: the tafsir mode's page. */
  scope?: number;
  children: ReactNode;
}) {
  const anchor = useRef<HTMLSpanElement>(null);
  const [host, setHost] = useState<Element>();
  const { selection, sheet, undo } = useSurfaceState(surface);

  useEffect(() => {
    setHost(
      anchor.current?.closest("dialog") ?? anchor.current?.closest(".reader") ?? document.body,
    );
  }, []);
  // A page turned or the sheet closed: the selection goes with the text it was in.
  // biome-ignore lint/correctness/useExhaustiveDependencies: [scope] is what ends the selection.
  useEffect(() => () => clearSelection(surface), [surface, scope]);

  useEffect(() => {
    if (!selection) return;
    function onEscape(event: KeyboardEvent) {
      if (event.key !== "Escape" || event.defaultPrevented) return;
      event.preventDefault();
      event.stopPropagation();
      clearSelection(surface);
    }
    // A click anywhere but a segment, a note marker or the toolbar lets go; the text's own handler has run by then.
    function away(event: MouseEvent) {
      const target = event.target as Element | null;
      if (target?.closest?.("[data-segment], [data-note-marker], [data-annotation-toolbar]"))
        return;
      clearSelection(surface);
    }
    window.addEventListener("keydown", onEscape, { capture: true });
    window.addEventListener("click", away);
    return () => {
      window.removeEventListener("keydown", onEscape, { capture: true });
      window.removeEventListener("click", away);
    };
  }, [selection, surface]);

  return (
    <AnnotationSurface value={surface}>
      <span ref={anchor} hidden />
      {children}
      {host &&
        createPortal(
          <>
            {selection && <Toolbar selection={selection} />}
            {undo && <UndoNotice key={undo.serial} undo={undo} />}
          </>,
          host,
        )}
      {sheet?.kind === "note" && <NoteSheet sheet={sheet} />}
      {sheet?.kind === "quote" && <QuoteSheet sheet={sheet} />}
    </AnnotationSurface>
  );
}

/** A random id, where `crypto.randomUUID` is missing (an origin that is not secure, such as a phone on the LAN). */
function newId() {
  if (typeof crypto.randomUUID === "function") return crypto.randomUUID();
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

/**
 * The annotation [id] over [span] of [target], with [change] on [current], the row as stored when the write runs
 * (store.ts `Edit`). Its anchor is taken again from the text as it reads now, so an annotation found elsewhere after
 * an edit of the source stays found there.
 */
function annotationFor(
  { target, span }: Pick<SheetState, "target" | "span">,
  id: string,
  current: Annotation | undefined,
  change: Partial<Pick<Annotation, "color" | "note">>,
): Annotation {
  const now = Date.now();
  return {
    id,
    key: target.key,
    page: target.page,
    book: target.book,
    ...anchorOf(target.text, span.start, span.count),
    color: current?.color ?? null,
    note: current?.note ?? null,
    createdAt: current?.createdAt ?? now,
    ...change,
    updatedAt: now,
  };
}

/**
 * After a write of the annotation [id] the selection of its passage follows: it is that annotation while the row is
 * kept, its segments alone once the row went. A row refused because another tab's annotation took the passage
 * meanwhile hands the selection to that one when it covers the same segments, and lets go of it otherwise.
 */
function followSelection(id: string, saved: Saved) {
  const selection = annotationState().selection;
  if (selection?.annotation !== id) return;
  const { key, book, text } = selection.target;
  if (saved === "overlap") {
    const placed = placeAnnotations(text, annotationStore().entry(key, book));
    const same = placed.find(
      (item) => item.start === selection.start && item.count === selection.count,
    );
    if (same) setAnnotationState({ selection: { ...selection, annotation: same.annotation.id } });
    else clearSelection(selection.surface);
    return;
  }
  if (!annotationStore().get(id))
    setAnnotationState({ selection: { ...selection, annotation: undefined } });
}

function useStorageError() {
  const n = useTranslations("Navigation");
  return (saved: Saved) => {
    if (saved === "failed") notify(n("storageError"));
  };
}

function Toolbar({ selection }: { selection: Selection }) {
  const t = useTranslations("Annotations");
  const r = useTranslations("Reader");
  const storageError = useStorageError();
  // Subscribed, so that the swatches follow a colour chosen here or in another tab.
  const entry = useEntryAnnotations(selection.target.key, selection.target.book);
  // Segments another tab has annotated since, exactly, are that annotation, as the text draws them (text.tsx).
  const current = useMemo(
    () =>
      selection.annotation
        ? entry.find((row) => row.id === selection.annotation)
        : placeAnnotations(selection.target.text, entry).find(
            (item) => item.start === selection.start && item.count === selection.count,
          )?.annotation,
    [entry, selection],
  );
  const sheetOf = (kind: SheetState["kind"]) => ({
    kind,
    surface: selection.surface,
    target: selection.target,
    span: { start: selection.start, count: selection.count },
    annotation: current?.id ?? selection.annotation,
  });

  async function paint(chosen: AnnotationColor) {
    // A passage not annotated yet gets its id now, before the write: a second click while the first is being kept
    // changes the same row instead of adding another over the same passage.
    // The selection as it is now, not as this render saw it: a click right after another may come before React
    // renders the id the first one gave.
    const live = annotationState().selection;
    const same = live?.target === selection.target && live.start === selection.start;
    const pending = same ? live.annotation : selection.annotation;
    const id = current?.id ?? pending ?? newId();
    if (same && !live.annotation) setAnnotationState({ selection: { ...live, annotation: id } });
    const sheet = sheetOf("note");
    const saved = await annotationStore().edit(
      id,
      (stored) => annotationFor(sheet, id, stored, { color: toggledColor(stored?.color, chosen) }),
      clashesWith(sheet.target.text, sheet.span),
    );
    storageError(saved);
    followSelection(id, saved);
  }

  return (
    <div
      data-annotation-toolbar=""
      role="toolbar"
      aria-label={t("tools")}
      className="annotation-toolbar"
      onKeyDown={(event) => {
        // The arrows move along the toolbar, as in a native one; the page reads right to left.
        if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
        const buttons = [...event.currentTarget.querySelectorAll("button")];
        const at = buttons.indexOf(document.activeElement as HTMLButtonElement);
        const step = event.key === "ArrowLeft" ? 1 : -1;
        buttons[(at + step + buttons.length) % buttons.length]?.focus();
        event.preventDefault();
      }}
    >
      <p role="status" className="sr-only">
        {segmentsText(selection.target.text, selection.start, selection.count)}
      </p>
      {annotationColors.map((color) => {
        const active = current?.color === color;
        const name = t(color);
        return (
          <button
            key={color}
            type="button"
            className="annotation-tool"
            aria-pressed={active}
            aria-label={
              active ? t("highlightActive", { color: name }) : t("highlight", { color: name })
            }
            title={active ? t("removeHighlight") : name}
            onClick={() => void paint(color)}
          >
            <span
              className="annotation-swatch"
              data-color={color}
              data-active={active ? "" : undefined}
            >
              {active && <Check aria-hidden="true" />}
            </span>
            <span className="annotation-tool-label">{name}</span>
          </button>
        );
      })}
      <span className="annotation-divider" aria-hidden="true" />
      <button
        type="button"
        className="annotation-tool"
        aria-label={t("noteOn")}
        title={t("noteOn")}
        onClick={() => setAnnotationState({ selection: undefined, sheet: sheetOf("note") })}
      >
        <NotebookPen aria-hidden="true" />
        <span className="annotation-tool-label">{t("note")}</span>
      </button>
      <button
        type="button"
        className="annotation-tool"
        aria-label={t("quoteOn")}
        title={t("quoteOn")}
        onClick={() => setAnnotationState({ selection: undefined, sheet: sheetOf("quote") })}
      >
        <Quote aria-hidden="true" />
        <span className="annotation-tool-label">{t("quote")}</span>
      </button>
      <button
        type="button"
        className="annotation-tool"
        title={r("close")}
        onClick={() => clearSelection(selection.surface)}
      >
        <X aria-hidden="true" />
        <span className="annotation-tool-label">{r("close")}</span>
      </button>
    </div>
  );
}

/** The passage as the sheets quote it, on its highlight's colour. */
function Passage({ sheet, color }: { sheet: SheetState; color?: AnnotationColor | null }) {
  return (
    <blockquote className="annotation-passage" data-color={color ?? undefined}>
      <PassageText text={segmentsText(sheet.target.text, sheet.span.start, sheet.span.count)} />
    </blockquote>
  );
}

const closeSheet = () => setAnnotationState({ sheet: undefined });

/** «ملاحظة»: the reader's own note on the passage. Deleting it closes the sheet and offers «تراجع». */
function NoteSheet({ sheet }: { sheet: SheetState }) {
  const t = useTranslations("Annotations");
  const n = useTranslations("Navigation");
  const storageError = useStorageError();
  // A note on a passage not annotated yet keeps the id it gets here: a second «حفظ» saves the same row again.
  const [id, setId] = useState(() => sheet.annotation ?? newId());
  const old = annotationStore().get(id);
  const [draft, setDraft] = useState(old?.note ?? "");
  const { target } = sheet;
  return (
    <Sheet title={t("note")} onClose={closeSheet}>
      <form
        className="grid gap-4 p-5"
        onSubmit={async (event) => {
          event.preventDefault();
          const note = draft.trim();
          if (!note) return;
          const saved = await annotationStore().edit(
            id,
            (stored) => annotationFor(sheet, id, stored, { note }),
            clashesWith(target.text, sheet.span),
          );
          storageError(saved);
          if (saved === "kept") return closeSheet();
          if (saved !== "overlap") return;
          // Another tab annotated the passage meanwhile: the sheet stays, with the draft, on that annotation when it
          // covers the same segments, and «حفظ» then keeps the note there.
          const same = placeAnnotations(
            target.text,
            annotationStore().entry(target.key, target.book),
          ).find((item) => item.start === sheet.span.start && item.count === sheet.span.count);
          if (same) setId(same.annotation.id);
          else closeSheet();
        }}
      >
        <p className="-mt-2 text-sm text-muted-foreground">
          {n("tafsirHeading", { name: target.name, reference: target.reference })}
        </p>
        <Passage sheet={sheet} color={old?.color} />
        <label className="grid gap-2 text-sm font-medium">
          {t("yourNote")}
          <textarea
            dir={typedDirection(draft)}
            rows={5}
            className="min-h-33 w-full resize-y rounded-xl border border-input bg-background p-3 text-base font-normal"
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
          />
        </label>
        <div className="flex items-center gap-2">
          {old?.note && (
            <button
              type="button"
              className="pill text-destructive"
              onClick={async () => {
                let deleted: Annotation | undefined;
                const saved = await annotationStore().edit(
                  id,
                  withoutNote(Date.now(), (row) => {
                    deleted = row;
                  }),
                );
                if (saved !== "kept") return storageError(saved);
                setAnnotationState({
                  sheet: undefined,
                  undo: deleted && {
                    surface: sheet.surface,
                    row: deleted,
                    clashes: clashesWith(target.text, sheet.span),
                    serial: Date.now(),
                  },
                });
              }}
            >
              <Trash2 aria-hidden="true" />
              {t("delete")}
            </button>
          )}
          <span className="flex-1" />
          <button type="button" className="pill" onClick={closeSheet}>
            {n("cancel")}
          </button>
          <button type="submit" className="primary-btn min-h-12" disabled={!draft.trim()}>
            {n("save")}
          </button>
        </div>
      </form>
    </Sheet>
  );
}

/** «اقتباس»: the passage with its tafsir and reference, to copy or to share as text. */
function QuoteSheet({ sheet }: { sheet: SheetState }) {
  const t = useTranslations("Annotations");
  const n = useTranslations("Navigation");
  const copy = useCopy();
  const { target, span } = sheet;
  const text = quotation(
    segmentsText(target.text, span.start, span.count),
    target.name,
    target.reference,
  );
  const canShare = typeof navigator !== "undefined" && typeof navigator.share === "function";
  return (
    <Sheet title={t("quote")} onClose={closeSheet}>
      <div className="grid gap-4 p-5">
        <p className="-mt-2 text-sm text-muted-foreground">{t("quoteHint")}</p>
        <p className="annotation-quote-card">
          <PassageText text={text} />
        </p>
        <div className="flex gap-3">
          <button
            type="button"
            className="annotation-copy"
            onClick={() => {
              // Closed first, so that the message is read out from the sheet beneath, or over the page.
              closeSheet();
              void copy(text, t("quoteCopied"));
            }}
          >
            {t("copy")}
          </button>
          {canShare && (
            <button
              type="button"
              className="primary-btn min-h-14 flex-1"
              onClick={async () => {
                try {
                  await navigator.share({ text });
                  closeSheet();
                } catch (error) {
                  // Dismissing the share sheet is no failure.
                  if ((error as Error).name !== "AbortError") notify(n("shareError"));
                }
              }}
            >
              {n("share")}
            </button>
          )}
        </div>
      </div>
    </Sheet>
  );
}

const UNDO_MS = 5000;

/** «حُذفت الملاحظة» with «تراجع», in the toolbar's place: the reader's notice cannot hold a button a modal can reach. */
function UndoNotice({ undo }: { undo: Undo }) {
  const t = useTranslations("Annotations");
  const storageError = useStorageError();
  useEffect(() => {
    const timer = setTimeout(() => setAnnotationState({ undo: undefined }), UNDO_MS);
    return () => clearTimeout(timer);
  }, []);
  return (
    <div className="annotation-undo">
      <span role="status">{t("noteDeleted")}</span>
      <button
        type="button"
        onClick={async () => {
          setAnnotationState({ undo: undefined });
          storageError(
            await annotationStore().edit(
              undo.row.id,
              restoredNote(undo.row, Date.now()),
              undo.clashes,
            ),
          );
        }}
      >
        {t("undo")}
      </button>
    </div>
  );
}
