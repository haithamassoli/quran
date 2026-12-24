/**
 * The ayah of the listening screen, on its stage between the header and the controls and, while the screen rests,
 * alone over all of it (native `ListeningAyahs.kt` and `RestingAyah.kt`). Both write it as large as their room can
 * hold, by the rule the apps share (`AyahWords` of shared/core).
 */
import { LoaderCircle } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type CSSProperties,
  type RefObject,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { formatNumber } from "@/lib/format";
import { AyahWords, restCaptionSize } from "@/lib/quran";
import { readData } from "../data";
import type { Ayah, ReaderPage } from "../types";
import type { Player } from "./player";

type State = ReturnType<Player["snapshot"]>;

/** The text of every ayah, keyed `surah * 1000 + ayah`, from the reader's lookup (cached for offline use). */
function useVerses(page: ReaderPage) {
  const [index, set] = useState<Map<number, string>>();
  const [failed, fail] = useState(false);
  useEffect(() => {
    if (failed || index) return;
    const controller = new AbortController();
    readData<Ayah[]>("lookup", controller.signal).then(
      (rows) => {
        if (!controller.signal.aborted) set(new Map(rows.map((row) => [row.key, row.text])));
      },
      () => {
        if (!controller.signal.aborted) fail(true);
      },
    );
    return () => controller.abort();
  }, [failed, index]);
  return {
    text: (key: number) => index?.get(key) ?? page.ayahs.find((row) => row.key === key)?.text,
    settled: failed || index !== undefined,
    retry: () => {
      fail(false);
      set(undefined);
    },
  };
}

/** Any size will do to measure at: the widths grow with it. */
const measuredAt = 100;

/** The widths of the words of [text] in the font of [verse]. The number at the end stays with the last word. */
function wordsOf(text: string, verse: HTMLElement): AyahWords | undefined {
  const pen = document.createElement("canvas").getContext("2d");
  if (!pen) return undefined;
  pen.font = `${measuredAt}px ${getComputedStyle(verse).fontFamily}`;
  const width = (part: string) => pen.measureText(part).width / measuredAt;
  return new AyahWords(Float64Array.from(text.split(" "), width), width(" "));
}

/**
 * Writes the verse in [room] as large as it can hold and keeps it so while the window changes. Before the paint: an
 * ayah must not arrive at one size and jump to another. The font may come later, and its widths with it.
 */
function useFit(room: RefObject<HTMLElement | null>, text: string | undefined, rest: boolean) {
  useLayoutEffect(() => {
    const box = room.current;
    if (!box || !text) return;
    // Looked up each time: two ayahs of one text and number (40:1 and 41:1) change the element and not the text.
    const written = () => box.querySelector<HTMLElement>(".listen-verse");
    const first = written();
    if (!first) return;
    let words = wordsOf(text, first);
    const fit = () => {
      const verse = written();
      if (!words || !verse || !box.clientHeight) return;
      const style = getComputedStyle(box);
      const width = box.clientWidth - Number.parseFloat(style.paddingLeft) * 2;
      const height = box.clientHeight - Number.parseFloat(style.paddingTop) * 2;
      const scale = Number.parseFloat(getComputedStyle(document.documentElement).fontSize) / 16;
      const edge = Number.parseFloat(getComputedStyle(verse).paddingTop) * 2;
      const found = rest
        ? words.atRest(width, height, scale)
        : words.onStage(width, height - edge, scale);
      box.style.setProperty("--ayah-size", `${found.size}px`);
      box.style.setProperty("--ayah-width", `${found.width}px`);
      box.toggleAttribute("data-long", found.lines > 2);
      box.toggleAttribute("data-neighbours", found.neighbours);
      if (rest)
        box.style.setProperty("--caption-size", `${restCaptionSize(width, height, scale)}px`);
    };
    fit();
    const observer = new ResizeObserver(fit);
    observer.observe(box);
    let gone = false;
    document.fonts.load(`${measuredAt}px ${getComputedStyle(first).fontFamily}`, text).then(
      () => {
        const verse = written();
        if (gone || !verse) return;
        words = wordsOf(text, verse);
        fit();
      },
      () => {},
    );
    return () => {
      gone = true;
      observer.disconnect();
    };
  }, [room, text, rest]);
}

export function AyahStages({
  page,
  state,
  name,
  resting,
}: {
  page: ReaderPage;
  state: State;
  name: string;
  resting: boolean;
}) {
  const verses = useVerses(page);
  const t = useTranslations("ListeningUi");
  const r = useTranslations("Reader");
  const key = state.surah * 1000 + state.ayah;
  const [seen, setSeen] = useState({ key, direction: 1 });
  if (seen.key !== key) setSeen({ key, direction: key > seen.key ? 1 : -1 });
  const text = verses.text(key);
  const written = text && `${text}\u00a0${formatNumber(state.ayah)}`;
  // It arrives from the side the recitation moves to.
  const arriving = { "--from": seen.direction } as CSSProperties;
  const lit = state.phase === "playing";
  const stage = useRef<HTMLDivElement>(null);
  const rest = useRef<HTMLDivElement>(null);
  useFit(stage, written, false);
  useFit(rest, written, true);
  // An ayah too long even for the whole screen shows the part it was scrolled to.
  useEffect(() => {
    const from = stage.current?.querySelector(".listen-verse");
    const to = rest.current?.querySelector(".listen-verse");
    if (!resting || !from || !to) return;
    const way = from.scrollHeight - from.clientHeight;
    to.scrollTop = way > 0 ? (from.scrollTop / way) * (to.scrollHeight - to.clientHeight) : 0;
  }, [resting]);
  return (
    <>
      <div ref={stage} className="listen-stage">
        <div className="listen-ayah" key={key} data-lit={lit} style={arriving}>
          <p className="listen-neighbour quran-font" aria-hidden="true">
            {verses.text(key - 1)}
          </p>
          {written ? (
            <p className="listen-verse quran-font" aria-live="polite">
              {written}
            </p>
          ) : verses.settled ? (
            <button type="button" className="listen-retry" onClick={verses.retry}>
              {t("unavailable")} · {r("retry")}
            </button>
          ) : (
            <LoaderCircle className="m-auto animate-spin" aria-label={r("loading")} />
          )}
          <p className="listen-neighbour quran-font" aria-hidden="true">
            {verses.text(key + 1)}
          </p>
        </div>
      </div>
      {/* The stage says the ayah already. Inert, as Tab would stop at an ayah long enough to scroll. */}
      <div ref={rest} className="listen-rest" aria-hidden="true" inert>
        <div className="listen-ayah" key={key} data-lit={lit} style={arriving}>
          {written ? (
            <p className="listen-verse quran-font">{written}</p>
          ) : verses.settled ? (
            <p>{t("unavailable")}</p>
          ) : null}
        </div>
        <p className="listen-caption">
          {t("atRest", { surah: name, ayah: formatNumber(state.ayah) })}
        </p>
      </div>
    </>
  );
}
