import { Check, NotebookPen, Quote, Trash2, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { notify, useCopy } from "../notice";
import { Sheet } from "../sheet";
import { anchorOf, segmentsText } from "../study/segments";
import {
  annotationState,
  clearSelection,
  quotation,
  type Selection,
  type Sheet as SheetState,
  setAnnotationState,
  toggledColor,
  useSurfaceState,
} from "./selection";
import {
  type Annotation,
  type AnnotationColor,
  annotationColors,
  annotationStore,
  useEntryAnnotations,
} from "./store";
import { AnnotationSurface } from "./text";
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
            {undo && <UndoNotice key={undo.serial} row={undo.row} />}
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
 * The annotation [span] of [target] becomes, with [change] on what it was: the one [annotation] names, or a new one.
 * Its anchor is taken again from the text as it reads now, so an annotation found elsewhere after an edit of the
 * source stays found there.
 */
function annotationFor(
  { target, span, annotation }: Pick<SheetState, "target" | "span" | "annotation">,
  change: Partial<Pick<Annotation, "color" | "note">>,
): Annotation {
  const now = Date.now();
  const old = annotation ? annotationStore().get(annotation) : undefined;
  return {
    id: old?.id ?? newId(),
    key: target.key,
    page: target.page,
    book: target.book,
    ...anchorOf(target.text, span.start, span.count),
    color: old?.color ?? null,
    note: old?.note ?? null,
    createdAt: old?.createdAt ?? now,
    ...change,
    updatedAt: now,
  };
}

function useStorageError() {
  const n = useTranslations("Navigation");
  return () => notify(n("storageError"));
}

function Toolbar({ selection }: { selection: Selection }) {
  const t = useTranslations("Annotations");
  const r = useTranslations("Reader");
  const storageError = useStorageError();
  // Subscribed, so that the swatches follow a colour chosen here or in another tab.
  const entry = useEntryAnnotations(selection.target.key, selection.target.book);
  const current = entry.find((row) => row.id === selection.annotation);
  const sheetOf = (kind: SheetState["kind"]) => ({
    kind,
    surface: selection.surface,
    target: selection.target,
    span: { start: selection.start, count: selection.count },
    annotation: current?.id,
  });

  async function paint(chosen: AnnotationColor) {
    const row = annotationFor(sheetOf("note"), { color: toggledColor(current?.color, chosen) });
    const kept = await annotationStore().save(row);
    if (!kept) return storageError();
    // The selection is now the annotation, or its segments alone once the annotation went with its colour.
    if (annotationState().selection === selection) {
      const stays = row.color !== null || !!row.note;
      setAnnotationState({ selection: { ...selection, annotation: stays ? row.id : undefined } });
    }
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
      {segmentsText(sheet.target.text, sheet.span.start, sheet.span.count)}
    </blockquote>
  );
}

const closeSheet = () => setAnnotationState({ sheet: undefined });

/** «حاشية»: the reader's own note on the passage. Deleting it closes the sheet and offers «تراجع». */
function NoteSheet({ sheet }: { sheet: SheetState }) {
  const t = useTranslations("Annotations");
  const n = useTranslations("Navigation");
  const storageError = useStorageError();
  const old = sheet.annotation ? annotationStore().get(sheet.annotation) : undefined;
  const [draft, setDraft] = useState(old?.note ?? "");
  const { target } = sheet;
  return (
    <Sheet title={t("note")} onClose={closeSheet}>
      <form
        className="grid gap-4 p-5"
        onSubmit={async (event) => {
          event.preventDefault();
          if (!draft.trim()) return;
          if (await annotationStore().save(annotationFor(sheet, { note: draft.trim() })))
            closeSheet();
          else storageError();
        }}
      >
        <p className="-mt-2 text-sm text-muted-foreground">
          {n("tafsirHeading", { name: target.name, reference: target.reference })}
        </p>
        <Passage sheet={sheet} color={old?.color} />
        <label className="grid gap-2 text-sm font-medium">
          {t("yourNote")}
          <textarea
            dir="auto"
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
                const row = { ...old, note: null, updatedAt: Date.now() };
                if (!(await annotationStore().save(row))) return storageError();
                setAnnotationState({
                  sheet: undefined,
                  undo: { surface: sheet.surface, row: old, serial: Date.now() },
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
        <p className="annotation-quote-card font-naskh">{text}</p>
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

/** «حُذفت الحاشية» with «تراجع», in the toolbar's place: the reader's notice cannot hold a button a modal can reach. */
function UndoNotice({ row }: { row: Annotation }) {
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
          if (!(await annotationStore().save({ ...row, updatedAt: Date.now() }))) storageError();
        }}
      >
        {t("undo")}
      </button>
    </div>
  );
}
