import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { type CSSProperties, type MouseEvent, type ReactNode, useRef, useState } from "react";
import { Mushaf } from "../mushaf";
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
  /** The ayah being recited, `surah * 1000 + ayah`. */
  playing?: number;
  voice?: VoiceMark;
  hideTip?: boolean;
  /** The text size, a factor of the default (0.8 to 2.5). */
  scale: number;
  /** A pinch, the wheel or a key asks for another size; the reader clamps and stores it. */
  onScale?: (next: number) => void;
  onAyah: (ayah: Ayah, page: ReaderPage) => void;
  /** The tint of a marked ayah on the page beside the text: the reader's bookmarks, stars and notes. */
  highlight?: (key: number) => string | undefined;
}

/**
 * What the text mushaf and the tafsir mode share (native `reader/TafsirPanes.kt` and `study/StudySheets.kt`
 * `TafsirReading`): the text at the size the reader sets with two fingers, Ctrl/⌘ and the wheel, or + and − while
 * it has the focus ([useTextZoom]); the tip that teaches it, once per mode; and, on a wide landscape window, the
 * mushaf page in the right half beside the text in the left half.
 *
 * On two panes a click on a word or an ayah's number on the page selects that ayah, on the page and in the text,
 * and scrolls the text to it; the number still opens the ayah's sheet, as on the mushaf.
 *
 * @param children the rows, given the ayah to highlight, which scroll to it themselves ([revealRow]); each row the
 *   line under the fingers may be on is marked `data-zoom-anchor`.
 */
export function TextPage({
  mode,
  page,
  catalog,
  selected,
  playing,
  voice,
  hideTip,
  scale,
  onScale,
  onAyah,
  highlight,
  children,
}: TextPageProps & { mode: "text" | "tafsir"; children: (selected?: number) => ReactNode }) {
  const t = useTranslations("TextMushaf");
  const panes = useWindowShape().spread;
  const content = useRef<HTMLDivElement>(null);
  const tip = usePinchTip(mode, Boolean(onScale) && !hideTip, scale);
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

  /** A word or a number on the page beside the text selects its ayah; a number goes on to open its sheet. */
  function choose(event: MouseEvent) {
    if (!(event.target instanceof Element)) return;
    const word = event.target.closest<HTMLElement>("[data-word]");
    const number = event.target.closest<HTMLElement>("[data-ayah]");
    const key = word ? Math.floor(Number(word.dataset.word) / 1000) : Number(number?.dataset.ayah);
    if (!key) return;
    // A word on the page would open its study; here it points at its ayah in the text.
    if (word) event.stopPropagation();
    press(key);
  }

  const text = (
    <div className={panes ? "text-pane text-zoom" : "text-zoom"}>
      {onScale && (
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
      )}
      <div className="text-zoom-clip">
        <div ref={content} style={{ "--text-scale": scale } as CSSProperties}>
          {children(shown)}
        </div>
      </div>
    </div>
  );
  const tipCard = <PinchTip state={tip.state} onClose={tip.dismiss} />;
  if (!panes)
    return (
      <>
        {text}
        {tipCard}
      </>
    );
  return (
    <div className="text-panes" data-panes="">
      <div className="page-pane" onClickCapture={choose}>
        <Mushaf
          page={page}
          catalog={catalog}
          selected={shown}
          playing={playing}
          voice={voice}
          highlight={highlight}
          onAyah={onAyah}
        />
      </div>
      {text}
      {tipCard}
    </div>
  );
}

/**
 * Scrolls the text to the highlighted ayah's row, as a callback ref: it runs again only when another row is
 * highlighted, and on a page whose rows load late, once they mount. Beside the page the reader has just pointed at
 * the ayah, so the text glides to it.
 */
export function revealRow(row: HTMLElement | null) {
  if (!row) return;
  const glide =
    row.closest(".text-pane") && !matchMedia("(prefers-reduced-motion: reduce)").matches;
  row.scrollIntoView({ block: "center", inline: "nearest", behavior: glide ? "smooth" : "auto" });
}
