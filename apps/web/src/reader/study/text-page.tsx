import { Minus, Plus } from "lucide-react";
import { type CSSProperties, type MouseEvent, type ReactNode, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { Slot } from "../pages";
import type { Ayah, Catalog, ReaderPage } from "../types";
import type { VoiceMark } from "../voice-position";
import { useWindowShape } from "../window-shape";
import { PinchTip, usePinchTip } from "./pinch-tip";
import { useTextZoom } from "./use-text-zoom";
import "./text-pages.css";

export interface TextPageProps {
  page: ReaderPage;
  catalog: Catalog;
  /** The ayah a link or a search result opened. */
  selected?: number;
  /** The last ayah of a range a link names, from `selected`. */
  last?: number;
  /** The ayah whose sheet is open, tinted on the page beside the text: the sheet may stand over the text itself. */
  studied?: number;
  /** The ayah being recited, `surah * 1000 + ayah`. */
  playing?: number;
  /** The first and the last ayah of the passage the recitation repeats. */
  repeatFrom?: number;
  repeatTo?: number;
  voice?: VoiceMark;
  hideTip?: boolean;
  /** The text size, a factor of the default (0.8 to 2.5). */
  scale: number;
  /** A pinch, the wheel or a key asks for another size; the reader clamps and stores it. */
  onScale: (next: number) => void;
  onAyah: (ayah: Ayah, page: ReaderPage) => void;
  /** The name of a surah was pressed, in the text or on the page beside it (mushaf.tsx `onSurah`). */
  onSurah?: (surah: number, page: ReaderPage, tap: boolean) => void;
  /** A tap beside the words of the page next to the text, in the mode whose bars hide. */
  onToggle?: () => void;
  /** The tint of a marked ayah on the page beside the text: the reader's bookmarks, stars and notes. */
  highlight?: (key: number) => string | undefined;
}

/** Whether [key] is highlighted: the [selected] ayah, or one of the range from it to [last]. */
export const tinted = (key: number, selected?: number, last = selected) =>
  selected !== undefined && last !== undefined && key >= selected && key <= last;

/**
 * What the text mushaf and the tafsir mode share (native `reader/TafsirPanes.kt` and `study/StudySheets.kt`
 * `TafsirReading`): the text at the size the reader sets with two fingers, Ctrl/⌘ and the wheel, or + and − while
 * it has the focus ([useTextZoom]); the tip that teaches it, once per mode; and, on a wide landscape window, the
 * mushaf page in the right half beside the text in the left half.
 *
 * On two panes a click on a word or an ayah's number on the page selects that ayah, on the page and in the text,
 * and scrolls the text to it; the number still opens the ayah's sheet, as on the mushaf.
 *
 * @param children the rows, given the ayah to highlight, which scroll to it themselves ([revealRow]), whether
 *   they scroll in a pane (asking the window themselves, they could hear of a rotation before the pane is there), and
 *   the last ayah of the range a link names ([tinted]).
 *   Each row the line under the fingers may be on is marked `data-zoom-anchor`.
 * @param stays the rows put themselves back when a rotation gives them another scroller. Others are drawn anew in
 *   it, which takes them to their highlighted ayah.
 */
export function TextPage({
  mode,
  page,
  catalog,
  selected,
  last,
  studied,
  playing,
  repeatFrom,
  repeatTo,
  voice,
  hideTip,
  scale,
  onScale,
  onAyah,
  onSurah,
  onToggle,
  highlight,
  stays,
  children,
}: TextPageProps & {
  mode: "text" | "tafsir";
  stays?: boolean;
  children: (selected: number | undefined, panes: boolean, last?: number) => ReactNode;
}) {
  const t = useFirstTranslations("TextMushaf");
  const panes = useWindowShape().spread;
  const content = useRef<HTMLDivElement>(null);
  const tip = usePinchTip(mode, !hideTip, scale);
  const { stepBy } = useTextZoom({
    content,
    scale,
    onScale,
    onResized: tip.dismiss,
    layout: panes,
  });
  // The ayah chosen on the page beside the text, while the reader's own selection is the one it was chosen over:
  // a new search result takes the highlight back.
  const [chosen, setChosen] = useState<{ key: number; over?: number }>();
  const pressed = chosen && chosen.over === selected ? chosen.key : undefined;
  const press = (key: number) => setChosen({ key, over: selected });
  const shown = pressed ?? selected;
  const until = pressed ? undefined : last;

  /** A word or a number on the page beside the text selects its ayah; a number goes on to open its sheet. */
  function choose(event: MouseEvent) {
    if (!(event.target instanceof Element)) return;
    const word = event.target.closest<HTMLElement>("[data-word]");
    const number = event.target.closest<HTMLElement>("[data-ayah]");
    const key = word ? Math.floor(Number(word.dataset.word) / 1000) : Number(number?.dataset.ayah);
    if (!key) return;
    // A word on the page would open its study; here it points at its ayah in the text.
    if (word) event.stopPropagation();
    // The text goes there for the reader, not for a recitation it may be on its way to (recited.ts).
    content.current?.closest(".text-pane")?.dispatchEvent(new Event("chosen"));
    press(key);
  }

  const text = (
    <div
      key={stays || !panes ? "text" : "pane"}
      className={panes ? "text-pane text-zoom" : "text-zoom"}
    >
      <fieldset className="text-size-keys">
        <legend className="sr-only">{t("size")}</legend>
        <button type="button" className="icon-btn tonal" onClick={() => stepBy(1)}>
          <Plus aria-hidden="true" />
          <span className="sr-only">{t("zoomIn")}</span>
        </button>
        <button type="button" className="icon-btn tonal" onClick={() => stepBy(-1)}>
          <Minus aria-hidden="true" />
          <span className="sr-only">{t("zoomOut")}</span>
        </button>
      </fieldset>
      <div className="text-zoom-clip">
        <div ref={content} style={{ "--text-scale": scale } as CSSProperties}>
          {children(shown, panes, until)}
        </div>
      </div>
    </div>
  );
  // One tree for both layouts, or a rotation would take the text apart.
  return (
    <div className={panes ? "text-panes" : "contents"} data-panes={panes ? "" : undefined}>
      {panes && (
        <div className="page-pane" onClickCapture={choose}>
          <Slot
            number={page.page}
            page={page}
            load
            onLoaded={() => {}}
            catalog={catalog}
            selected={studied ?? shown}
            last={studied ? undefined : until}
            playing={playing}
            repeatFrom={repeatFrom}
            repeatTo={repeatTo}
            voice={voice}
            highlight={highlight}
            onAyah={onAyah}
            onSurah={onSurah}
            onToggle={onToggle}
          />
        </div>
      )}
      {text}
      <PinchTip state={tip.state} onClose={tip.dismiss} />
    </div>
  );
}

/**
 * Scrolls the text to the highlighted ayah's row, as a callback ref: it runs again only when another row is
 * highlighted, and on a page whose rows load late, once they mount. Beside the page the reader has just pointed at
 * the ayah, so the text glides to it, unless it opens there ([opening]).
 */
export function revealRow(row: HTMLElement | null, opening = false) {
  if (!row) return;
  const glide =
    !opening &&
    row.closest(".text-pane") &&
    !matchMedia("(prefers-reduced-motion: reduce)").matches;
  // An ayah taller than the window shows its beginning, not its middle.
  const block = row.offsetHeight > innerHeight / 2 ? "start" : "center";
  row.scrollIntoView({ block, inline: "nearest", behavior: glide ? "smooth" : "auto" });
}
