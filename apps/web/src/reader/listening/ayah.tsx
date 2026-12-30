/**
 * The ayahs of the listening screen: the whole surah as a list between the header and the controls and, while the
 * screen rests, the one being heard alone over all of it (native `ListeningAyahs.kt` and `RestingAyah.kt`). Their sizes
 * follow the rules the apps share (shared/core `AyahFit.kt`).
 */
import { ArrowDown, ArrowUp } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type CSSProperties,
  type KeyboardEvent,
  memo,
  type RefObject,
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { formatNumber } from "@/lib/format";
import { AyahWords, ayahListSize, restCaptionSize } from "@/lib/quran";
import { pageOf } from "../page-of";
import { loadText } from "../study/page-text";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { AyahScroller, type Browsing } from "./ayah-scroll";
import { type Player, progressOf, type RecitationState } from "./player";
import { useHold } from "./use-hold";

/** The ayahs of the page that [surah]:[ayah] is on, and the page. */
export async function pageWith(catalog: Catalog, surah: number, ayah: number) {
  const number = await pageOf(catalog, surah, ayah);
  const source = number ? await loadText(number) : undefined;
  const found = source?.ayahs.find((row) => row.surah === surah && row.ayah === ayah);
  if (!source || !found) throw new Error("No text");
  return { source, ayah: found };
}

/** [texts] with those of [ayahs]: the same map if it has them all, so that nothing is drawn again. */
const withAyahs = (texts: ReadonlyMap<number, string>, ayahs: Ayah[]) =>
  ayahs.every(({ key }) => texts.has(key))
    ? texts
    : new Map([...texts, ...ayahs.map(({ key, text }) => [key, text] as const)]);

/**
 * The texts of the ayahs, keyed `surah * 1000 + ayah`, from the data of the pages they are on: a few kilobytes each,
 * which the reader often has already. The page of the ayah being heard is read first, and what the voice comes to next
 * with it, so that its text is here before the voice, in another surah too: where that one was left, or one drawn by
 * lot. The others are asked for as the reader comes near them ([near]).
 */
function useVerses(player: Player, page: ReaderPage, state: RecitationState) {
  const { surah, ayah } = state;
  const [texts, setTexts] = useState(() => withAyahs(new Map(), page.ayahs));
  const [failed, setFailed] = useState<number>();
  const heard = surah * 1000 + ayah;
  const asking = failed !== heard;
  const { catalog } = player;
  const read = useCallback(
    async (surah: number, ayah: number) => {
      const { source } = await pageWith(catalog, surah, ayah);
      setTexts((texts) => withAyahs(texts, source.ayahs));
    },
    [catalog],
  );
  useEffect(() => {
    if (!asking) return;
    let current = true;
    read(surah, ayah).catch(() => {
      if (current) setFailed(heard);
    });
    return () => {
      current = false;
    };
  }, [asking, read, surah, ayah, heard]);
  // Another order, voice or timer changes what comes next within the ayah. One that fails is asked for again when it is
  // the one heard.
  useEffect(() => {
    const next = player.upcoming(state);
    read(next.surah, next.ayah).catch(() => {});
  }, [player, read, state]);
  // One that fails is asked for again the next time the reader comes near it.
  const near = useCallback((ayah: number) => void read(surah, ayah).catch(() => {}), [read, surah]);
  return {
    text: (key: number) => texts.get(key),
    failed: !asking,
    retry: () => setFailed(undefined),
    near,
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
 * Writes the ayah at rest in [room] as large as it can hold and keeps it so while the window changes. Before the paint:
 * an ayah must not arrive at one size and jump to another. The font may come later, and its widths with it.
 */
function useFit(room: RefObject<HTMLElement | null>, text: string | undefined) {
  useLayoutEffect(() => {
    const box = room.current;
    if (!box || !text) return;
    // Looked up each time: two ayahs of one text and number (40:1 and 41:1) change the element and not the text.
    const written = () => box.querySelector<HTMLElement>(".listen-verse");
    const first = written();
    if (!first) return;
    let words = wordsOf(text, first);
    const fit = () => {
      if (!words || !box.clientHeight) return;
      const style = getComputedStyle(box);
      const width = box.clientWidth - Number.parseFloat(style.paddingLeft) * 2;
      const height = box.clientHeight - Number.parseFloat(style.paddingTop) * 2;
      const scale = textScale();
      const found = words.atRest(width, height, scale);
      box.style.setProperty("--ayah-size", `${found.size}px`);
      box.style.setProperty("--ayah-width", `${found.width}px`);
      box.style.setProperty("--caption-size", `${restCaptionSize(width, height, scale)}px`);
      box.toggleAttribute("data-long", found.lines > 2);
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
  }, [room, text]);
}

/** The reader's own text size in the browser, 1 by default. */
const textScale = () => Number.parseFloat(getComputedStyle(document.documentElement).fontSize) / 16;

/** What an ayah says: its text and its number, which the font of the Quran draws in its frame. */
const written = (text: string | undefined, ayah: number) =>
  text && `${text}\u00a0${formatNumber(ayah)}`;

/** One ayah of the list. Until its text comes it holds about the room of it, with its number. */
const Row = memo(function Row({
  place,
  ayah,
  text,
  now,
  lit,
  chosen,
  retry,
}: {
  place: number;
  ayah: number;
  text: string | undefined;
  now: boolean;
  lit: boolean;
  chosen: boolean;
  /** Its text failed to load. The row itself stays: it is watched for coming into sight. */
  retry: (() => void) | undefined;
}) {
  const t = useTranslations("ListeningUi");
  const r = useTranslations("Reader");
  return (
    <li data-place={place} data-missing={text === undefined || undefined}>
      {retry ? (
        <button type="button" className="listen-retry" onClick={retry}>
          {t("unavailable")} · {r("retry")}
        </button>
      ) : (
        <button
          type="button"
          className="listen-text quran-font"
          aria-current={now || undefined}
          data-lit={lit || undefined}
          data-chosen={chosen || undefined}
          // Tab stops at the recited ayah alone, and the arrows go on from there: a surah has up to 286.
          tabIndex={now ? 0 : -1}
        >
          {written(text, ayah) ?? formatNumber(ayah)}
        </button>
      )}
    </li>
  );
});

/**
 * All that is recited, ayah by ayah, with the one being heard lit and in the middle (native `ListeningAyahs.kt`). It
 * goes along with the voice until the reader scrolls away (ayah-scroll.ts); a press on an ayah hears it, a long one
 * opens what else can be done with it. All ayahs are of one size, or the lines would jump from ayah to ayah.
 */
function AyahList({
  player,
  state,
  verses,
  chosen,
  scroller,
  onBrowsing,
  onPress,
  onHold,
}: {
  player: Player;
  state: RecitationState;
  verses: ReturnType<typeof useVerses>;
  chosen: readonly [from: number, to: number] | undefined;
  scroller: RefObject<AyahScroller | null>;
  onBrowsing: (state: Browsing) => void;
  onPress: (place: number) => void;
  onHold: (place: number) => void;
}) {
  const t = useTranslations("ListeningUi");
  const { catalog } = player;
  const { surah, excerpt } = state;
  const { at, count } = progressOf(state, catalog);
  const lit = state.phase === "playing";
  const list = useRef<HTMLDivElement>(null);
  const rows = useRef<HTMLOListElement>(null);
  const passage = `${surah} ${excerpt?.info.id ?? ""}`;
  useLayoutEffect(() => {
    const box = list.current;
    if (!box) return;
    const fit = () => {
      const style = getComputedStyle(box);
      const width = box.clientWidth - Number.parseFloat(style.paddingLeft) * 2;
      const size = ayahListSize(Math.min(innerWidth, innerHeight), width, textScale());
      box.style.setProperty("--ayah-size", `${size}px`);
    };
    fit();
    const observer = new ResizeObserver(fit);
    observer.observe(box);
    return () => observer.disconnect();
  }, []);
  // biome-ignore lint/correctness/useExhaustiveDependencies: another passage is another list, with rows of its own.
  useLayoutEffect(() => {
    if (!list.current || !rows.current) return;
    const voice = () => progressOf(player.snapshot(), catalog).at;
    const made = new AyahScroller(list.current, rows.current, voice, onBrowsing);
    scroller.current = made;
    return () => made.close();
  }, [passage, player, catalog, scroller, onBrowsing]);
  // Not as the list opens or changes to another surah, where a new scroller starts at the voice.
  const shown = useRef({ passage, at });
  useLayoutEffect(() => {
    const before = shown.current;
    shown.current = { passage, at };
    if (before.passage === passage && before.at !== at) scroller.current?.moved();
  }, [passage, at, scroller]);
  const { near } = verses;
  const ayahs = excerpt?.info.ayahs;
  // biome-ignore lint/correctness/useExhaustiveDependencies: another passage has other rows to watch.
  useEffect(() => {
    if (!rows.current) return;
    const coming = new IntersectionObserver(
      (entries) => {
        for (const { isIntersecting, target } of entries) {
          const row = target as HTMLElement;
          if (!isIntersecting || row.dataset.missing === undefined) continue;
          const place = Number(row.dataset.place);
          near(ayahs?.[place - 1] ?? place);
        }
      },
      { root: list.current, rootMargin: "150% 0px" },
    );
    for (const row of rows.current.children) coming.observe(row);
    return () => coming.disconnect();
  }, [passage, count, near, ayahs]);
  const placeOf = (target: Element) =>
    Number(target.closest<HTMLElement>("[data-place]")?.dataset.place) || undefined;
  const presses = useHold(
    (target) => {
      const place = target.closest(".listen-text") && placeOf(target);
      if (place) onPress(place);
    },
    (target) => {
      const place = placeOf(target);
      if (place) onHold(place);
    },
  );
  const onKeyDown = (e: KeyboardEvent) => {
    const step = { ArrowDown: 1, ArrowUp: -1 }[e.key];
    const place = placeOf(e.target as Element);
    if (!step || !place) return;
    e.preventDefault();
    rows.current?.children[place - 1 + step]?.querySelector<HTMLElement>(".listen-text")?.focus();
  };
  return (
    <div ref={list} className="listen-list">
      <ol
        key={passage}
        ref={rows}
        className="listen-rows"
        aria-label={t("ayahs")}
        onKeyDown={onKeyDown}
        {...presses}
      >
        {Array.from({ length: count }, (_, i) => {
          const place = i + 1;
          const ayah = ayahs?.[i] ?? place;
          const now = place === at;
          const text = verses.text(surah * 1000 + ayah);
          return (
            <Row
              key={place}
              place={place}
              ayah={ayah}
              text={text}
              now={now}
              lit={now && lit}
              chosen={chosen !== undefined && ayah >= chosen[0] && ayah <= chosen[1]}
              retry={now && verses.failed && !text ? verses.retry : undefined}
            />
          );
        })}
      </ol>
    </div>
  );
}

export function AyahStages({
  player,
  page,
  state,
  name,
  resting,
  browsing,
  chosen,
  scroller,
  onBrowsing,
  onPress,
  onHold,
  comeBack,
}: {
  player: Player;
  page: ReaderPage;
  state: RecitationState;
  name: string;
  resting: boolean;
  browsing: Browsing;
  /** The passage being chosen to repeat, lit up among the others. */
  chosen: readonly [from: number, to: number] | undefined;
  scroller: RefObject<AyahScroller | null>;
  onBrowsing: (state: Browsing) => void;
  onPress: (place: number) => void;
  onHold: (place: number) => void;
  comeBack: () => void;
}) {
  const verses = useVerses(player, page, state);
  const t = useTranslations("ListeningUi");
  const n = useTranslations("Recitation");
  const key = state.surah * 1000 + state.ayah;
  const [seen, setSeen] = useState({ key, direction: 1 });
  if (seen.key !== key) setSeen({ key, direction: key > seen.key ? 1 : -1 });
  const alone = written(verses.text(key), state.ayah);
  // It arrives from the side the recitation moves to.
  const arriving = { "--from": seen.direction } as CSSProperties;
  const lit = state.phase === "playing";
  const rest = useRef<HTMLDivElement>(null);
  useFit(rest, alone);
  // An ayah too long even for the whole screen shows the part it was scrolled to.
  useEffect(() => {
    const to = rest.current?.querySelector(".listen-verse");
    if (!resting || !to) return;
    to.scrollTop = (scroller.current?.part ?? 0) * (to.scrollHeight - to.clientHeight);
  }, [resting, scroller]);
  return (
    <>
      <div
        className="listen-stage"
        data-lit={(lit && !browsing.browsing) || undefined}
        data-choosing={chosen ? "" : undefined}
      >
        <AyahList
          player={player}
          state={state}
          verses={verses}
          chosen={chosen}
          scroller={scroller}
          onBrowsing={onBrowsing}
          onPress={onPress}
          onHold={onHold}
        />
        {browsing.away && (
          <button type="button" className="listen-return" onClick={comeBack}>
            <VoiceArrow above={browsing.above} />
            {n("return")}
          </button>
        )}
      </div>
      {/* The list says the ayah already. Inert, as Tab would stop at an ayah long enough to scroll. */}
      <div ref={rest} className="listen-rest" aria-hidden="true" inert>
        <div className="listen-ayah" key={key} data-lit={lit} style={arriving}>
          {alone ? (
            <p className="listen-verse quran-font">{alone}</p>
          ) : verses.failed ? (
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

/** Points up or down the list to the recited ayah. */
export function VoiceArrow({ above }: { above: boolean }) {
  const Icon = above ? ArrowUp : ArrowDown;
  return <Icon className="size-5 shrink-0" aria-hidden="true" />;
}
