import { NotebookPen } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  createContext,
  type KeyboardEvent,
  type MouseEvent,
  type ReactNode,
  startTransition,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { type Block, type Run, segmentCount, segmented } from "../study/segments";
import {
  annotationState,
  clearSelection,
  type EntryTarget,
  overlaps,
  placeAnnotations,
  type Selection,
  selectSegment,
  setAnnotationState,
  stepSelection,
  useEntrySelection,
  useReveal,
} from "./selection";
import { type Annotation, useEntryAnnotations, useStoreLoaded } from "./store";

/** The place whose toolbar a tafsir's text answers to: the tafsir mode or the study sheet (selection.ts). */
export const AnnotationSurface = createContext<string | undefined>(undefined);

/** A quotation of the Quran: in Amiri, which has its signs and is drawn smaller than the interface face around it. */
export function Quotation({
  className = "",
  children,
}: {
  className?: string;
  children: ReactNode;
}) {
  return <span className={`font-naskh text-[1.25em] leading-none ${className}`}>{children}</span>;
}

/** The text of a passage without markup, as an annotation keeps it, with the quotations it holds (`﴿…﴾`) set apart. */
export function PassageText({ text }: { text: string }) {
  return text.split(/(﴿[^﴿﴾]*﴾)/).map((part, i) =>
    // Every other part is what the pattern matched.
    // biome-ignore lint/suspicious/noArrayIndexKey: the parts of a passage never move.
    i % 2 ? <Quotation key={i}>{part}</Quotation> : part,
  );
}

/** One tafsir entry with its run styled ([Styled]) and nothing to annotate it with: the word panel's texts. */
export function Styled({ run, text = run.text }: { run: Run; text?: string }) {
  switch (run.kind) {
    case "quote":
      return <Quotation className="text-[var(--quotation)]">{text}</Quotation>;
    case "heading":
      return <strong className="text-primary">{text}</strong>;
    case "emphasis":
      return <strong>{text}</strong>;
    case "footnote":
      return <sup className="text-primary">[{text}]</sup>;
    default:
      return text;
  }
}

function BlockText({ block, runs }: { block: Block; runs: Run[] }) {
  const pieces = block.pieces.map((piece, i) => {
    const run = runs[piece.run];
    // biome-ignore lint/suspicious/noArrayIndexKey: the pieces of a block never move; the text is fixed.
    return run ? <Styled key={i} run={run} text={piece.text} /> : null;
  });
  return block.segment < 0 ? pieces : <span data-segment={block.segment}>{pieces}</span>;
}

/*
 * A tap must not count when it was not one: the click that ends a drag or a text selection, or that follows a pinch
 * (study/use-text-zoom.ts) or a swipe (reader.tsx) on a touch screen. One listener for the whole page notes whether
 * the last press moved or had company; the text's own click handler asks.
 */
const gesture = { x: 0, y: 0, moved: false, fingers: 0, crowded: false };
if (typeof window !== "undefined") {
  window.addEventListener(
    "pointerdown",
    (e) => {
      if (gesture.fingers === 0)
        Object.assign(gesture, { x: e.clientX, y: e.clientY, moved: false, crowded: false });
      else gesture.crowded = true;
      gesture.fingers++;
    },
    { capture: true, passive: true },
  );
  window.addEventListener(
    "pointermove",
    (e) => {
      if (gesture.fingers > 0 && Math.hypot(e.clientX - gesture.x, e.clientY - gesture.y) > 10)
        gesture.moved = true;
    },
    { capture: true, passive: true },
  );
  for (const type of ["pointerup", "pointercancel"])
    window.addEventListener(type, () => (gesture.fingers = Math.max(0, gesture.fingers - 1)), {
      capture: true,
      passive: true,
    });
}

function wasTap(root: HTMLElement) {
  if (gesture.moved || gesture.crowded) return false;
  const selection = getSelection();
  return !selection || selection.isCollapsed || !root.contains(selection.anchorNode);
}

/** Moves the focus to the toolbar's first colour, once it is drawn. */
/*
 * Focus moves to the toolbar once it is drawn, without scrolling to it. A tapped passage near the bottom would stay
 * under the toolbar, which covers the last lines of the text (on a phone on its side, most of what is left of them):
 * it scrolls up just enough, the text's scroll padding (annotations.css) keeping it clear of the toolbar.
 */
function focusToolbar(tapped?: HTMLElement) {
  requestAnimationFrame(() => {
    document
      .querySelector<HTMLElement>("[data-annotation-toolbar] button")
      ?.focus({ preventScroll: true });
    tapped?.scrollIntoView({ block: "nearest" });
  });
}

type Entry = Omit<EntryTarget, "text">;

/*
 * The tafsir mode draws every entry of a page at once, up to 330,000 characters on page 30 with the six bundled books.
 * Cutting all of them into segments up front made the page slower to show and tripled its DOM, so an entry is drawn
 * as its plain runs, as before, and cut into segments only once it comes within a screen of the view of its
 * scroller: one observer per scroller watches every entry in it.
 *
 * The scrollers are held weakly, and an observer goes once it watches nothing: a page turned or a sheet closed leaves
 * no scroller behind in memory.
 */
interface Watching {
  observer: IntersectionObserver;
  near: Map<Element, () => void>;
}
const observers = new WeakMap<Element, Watching>();
/** The observer of entries that no scroller holds: the page itself scrolls. */
let viewport: Watching | undefined;

function scrollerOf(element: Element) {
  for (let parent = element.parentElement; parent; parent = parent.parentElement) {
    const { overflowY } = getComputedStyle(parent);
    if (overflowY === "auto" || overflowY === "scroll") return parent;
  }
  return null;
}

function watchingOf(root: Element | null) {
  const found = root ? observers.get(root) : viewport;
  if (found) return found;
  const near = new Map<Element, () => void>();
  const observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        observer.unobserve(entry.target);
        near.get(entry.target)?.();
        near.delete(entry.target);
      }
      if (!near.size) forget(root, made);
    },
    { root, rootMargin: "100% 0px" },
  );
  const made = { observer, near };
  if (root) observers.set(root, made);
  else viewport = made;
  return made;
}

function forget(root: Element | null, watching: Watching) {
  watching.observer.disconnect();
  if (root) {
    if (observers.get(root) === watching) observers.delete(root);
  } else if (viewport === watching) viewport = undefined;
}

function whenNear(element: Element, then: () => void) {
  const root = scrollerOf(element);
  const watching = watchingOf(root);
  watching.near.set(element, then);
  watching.observer.observe(element);
  return () => {
    if (!watching.near.delete(element)) return;
    watching.observer.unobserve(element);
    if (!watching.near.size) forget(root, watching);
  };
}

const whenIdle = (then: () => void) =>
  typeof requestIdleCallback === "function"
    ? requestIdleCallback(then, { timeout: 500 })
    : window.setTimeout(then, 1);
const cancelIdle = (id: number) =>
  typeof cancelIdleCallback === "function" ? cancelIdleCallback(id) : clearTimeout(id);

/**
 * The entry's text, as its plain [runs] until it comes near the view (or is the one the collection opened), then
 * cut into segments the reader can pick ([SegmentedText]). It takes the focus already: a Tab reaches it either way.
 */
export function AnnotatedText({ raw, runs, entry }: { raw: string; runs: Run[]; entry: Entry }) {
  const t = useTranslations("Annotations");
  const surface = useContext(AnnotationSurface) ?? "";
  const reveal = useReveal();
  const plain = useRef<HTMLDivElement>(null);
  const [near, setNear] = useState(false);
  const [focused, setFocused] = useState(false);
  useEffect(() => {
    const element = plain.current;
    if (near || !element) return;
    let idle = 0;
    const stop = whenNear(element, () => {
      // The text is cut in a task of its own, while the reader is idle; drawing its segments is another, which
      // React can interrupt.
      idle = whenIdle(() => {
        segmented(raw);
        startTransition(() => setNear(true));
      });
    });
    return () => {
      stop();
      cancelIdle(idle);
    };
  }, [near, raw]);
  const revealed =
    reveal?.surface === surface && reveal.key === entry.key && reveal.book === entry.book;
  // Once cut, an entry stays cut: the reveal it was cut for is taken as soon as it is drawn.
  if (revealed && !near) setNear(true);
  if (near || revealed) return <SegmentedText raw={raw} entry={entry} focus={focused} />;
  return (
    // biome-ignore lint/a11y/useSemanticElements: a fieldset would break the text's inline flow; this is a group of segments.
    <div
      ref={plain}
      role="group"
      aria-label={entry.name}
      aria-description={t("textHint")}
      // biome-ignore lint/a11y/noNoninteractiveTabindex: the same Tab stop as the segmented text it becomes.
      tabIndex={0}
      className="annotated"
      onFocus={() => {
        setFocused(true);
        setNear(true);
      }}
    >
      {runs.map((run) => (
        <Styled key={run.offset} run={run} />
      ))}
    </div>
  );
}

/**
 * A tafsir entry the reader can highlight and annotate: each segment a `<span data-segment>`, each annotation found
 * in it wrapping its segments in a `<span class="annotation">` of its colour, with the reader's note marker after
 * it. A tap on a segment selects it (selection.ts); the toolbar of the [AnnotationSurface] acts on the selection.
 *
 * One click handler for the whole entry, none per segment: الطبري's longest entry has over a thousand. The segments
 * are drawn once per text; a change of the entry's annotations or selection only wraps them again.
 *
 * Keyboard and screen reader: a Tab stop per entry, not per segment. With the focus on the text, ← and → (the page
 * reads right to left, so ← goes forward) select the next or the previous segment and Shift extends the selection;
 * the toolbar shows, its status reads the segment out, and Enter moves the focus to it. Escape lets go.
 */
function SegmentedText({ raw, entry, focus }: { raw: string; entry: Entry; focus: boolean }) {
  const t = useTranslations("Annotations");
  const surface = useContext(AnnotationSurface) ?? "";
  const root = useRef<HTMLDivElement>(null);
  // The plain text had the focus when it became this one.
  // biome-ignore lint/correctness/useExhaustiveDependencies: once, as it replaces the plain text.
  useEffect(() => {
    if (focus) root.current?.focus({ preventScroll: true });
  }, []);
  const text = useMemo(() => segmented(raw), [raw]);
  const annotations = useEntryAnnotations(entry.key, entry.book);
  const placed = useMemo(() => placeAnnotations(text, annotations), [text, annotations]);
  const selection = useEntrySelection(surface, entry.key, entry.book);
  const reveal = useReveal();
  const loaded = useStoreLoaded();
  const blocks = useMemo(
    () =>
      text.blocks.map((block, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: the blocks of a text never move; a new text is a new list.
        <BlockText key={i} block={block} runs={text.runs} />
      )),
    [text],
  );
  const target = (): EntryTarget => ({ ...entry, text });

  function select(next: Selection | undefined) {
    setAnnotationState({ selection: next });
  }

  function onClick(event: MouseEvent<HTMLDivElement>) {
    const element = event.target as Element;
    const marker = element.closest<HTMLElement>("[data-note-marker]");
    if (marker) {
      const id = marker.dataset.annotation;
      const found = placed.find((item) => item.annotation.id === id);
      if (found)
        setAnnotationState({
          selection: undefined,
          sheet: {
            kind: "note",
            surface,
            target: target(),
            span: found,
            annotation: found.annotation.id,
          },
        });
      return;
    }
    const node = root.current;
    if (!node || !wasTap(node)) return;
    const segment = element.closest<HTMLElement>("[data-segment]");
    if (!segment) {
      clearSelection(surface);
      return;
    }
    const next = selectSegment(
      annotationState().selection,
      surface,
      target(),
      Number(segment.dataset.segment),
      placed,
    );
    select(next);
    if (next) focusToolbar(segment);
  }

  function onKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.target !== event.currentTarget) return;
    const total = segmentCount(text);
    if (event.key === "Enter" && selection) {
      event.preventDefault();
      focusToolbar();
      return;
    }
    if ((event.key !== "ArrowLeft" && event.key !== "ArrowRight") || !total) return;
    event.preventDefault();
    const forward = event.key === "ArrowLeft";
    if (!selection) {
      select(selectSegment(undefined, surface, target(), forward ? 0 : total - 1, placed));
      return;
    }
    select(stepSelection(selection, forward ? 1 : -1, event.shiftKey, placed, total));
  }

  // The keyboard's selection stays in sight as it moves.
  useEffect(() => {
    const node = root.current;
    if (!selection || !node || document.activeElement !== node) return;
    node.querySelector("[data-selected]")?.scrollIntoView({ block: "nearest" });
  }, [selection]);

  // Opened from the collection or the search: once the entry is drawn, and for an annotation once they are read, the
  // passage scrolls into view and flashes, once. One that cannot be found any more opens the entry without a flash.
  const here =
    reveal?.surface === surface && reveal.key === entry.key && reveal.book === entry.book
      ? reveal.passage
      : undefined;
  const drawn =
    here !== undefined &&
    ("segment" in here || placed.some((item) => item.annotation.id === here.annotation));
  useEffect(() => {
    if (here === undefined || !(drawn || loaded)) return;
    setAnnotationState({ reveal: undefined });
    const element = root.current?.querySelector<HTMLElement>(
      "segment" in here
        ? `[data-segment="${text.keys.indexOf(here.segment)}"]`
        : `[data-annotation="${CSS.escape(here.annotation)}"]`,
    );
    if (!element) return;
    element.scrollIntoView({ block: "center" });
    const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
    element.dataset.flash = still ? "still" : "";
    // Not cleared with the effect, which runs again as soon as the reveal is taken.
    setTimeout(() => delete element.dataset.flash, still ? 1000 : 800);
  }, [here, drawn, loaded, text]);

  // A selection that is an annotation no longer drawn (its colour taken off, its passage gone) is its segments alone.
  // Segments another tab has annotated since are that annotation when it covers them exactly, and are drawn as that
  // annotation alone otherwise: two marks over one segment would wrap nothing after them.
  const own = selection && placed.find((item) => item.annotation.id === selection.annotation);
  const under = selection && !own ? placed.filter((item) => overlaps(item, selection)) : [];
  const same = under.find(
    (item) => item.start === selection?.start && item.count === selection.count,
  );
  const selected = selection && {
    start: selection.start,
    count: selection.count,
    annotation: (own ?? same)?.annotation.id,
  };
  const marks: { start: number; count: number; annotation?: Annotation }[] = [...placed];
  if (selected && !selected.annotation && !under.length)
    marks.push({ start: selected.start, count: selected.count });
  marks.sort((a, b) => a.start - b.start);

  const nodes: ReactNode[] = [];
  let next = 0;
  for (let i = 0; i < text.blocks.length; i++) {
    const mark = marks[next];
    if (!mark || text.blocks[i]?.segment !== mark.start) {
      nodes.push(blocks[i]);
      continue;
    }
    const last = mark.start + mark.count - 1;
    const inner: ReactNode[] = [];
    for (; i < text.blocks.length; i++) {
      inner.push(blocks[i]);
      if (text.blocks[i]?.segment === last) break;
    }
    next++;
    const { annotation } = mark;
    const isSelected = annotation ? selected?.annotation === annotation.id : true;
    nodes.push(
      <span
        key={`m${mark.start}`}
        className="annotation"
        data-annotation={annotation?.id}
        data-color={annotation?.color ?? undefined}
        data-selected={isSelected ? "" : undefined}
      >
        {inner}
      </span>,
    );
    if (annotation?.note)
      nodes.push(
        <button
          key={`n${mark.start}`}
          type="button"
          className="annotation-note"
          data-note-marker=""
          data-annotation={annotation.id}
          aria-label={t("noteMarker")}
          title={t("noteMarker")}
        >
          <NotebookPen aria-hidden="true" />
        </button>,
      );
  }

  return (
    // biome-ignore lint/a11y/useSemanticElements: a fieldset would break the text's inline flow; this is a group of segments.
    <div
      ref={root}
      role="group"
      aria-label={entry.name}
      aria-description={t("textHint")}
      // biome-ignore lint/a11y/noNoninteractiveTabindex: one Tab stop per entry for the keyboard's selection of segments, in place of one per segment (see above).
      tabIndex={0}
      className="annotated"
      onClick={onClick}
      onKeyDown={onKeyDown}
    >
      {nodes}
    </div>
  );
}
