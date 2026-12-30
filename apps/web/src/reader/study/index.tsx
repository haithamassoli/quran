import { Toggle } from "@ui-sdk/react/toggle";
import { Bookmark, ChevronLeft, ChevronRight, Ellipsis, Square, Volume2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import { AyahActions, AyahHeaderActions } from "../navigation/actions";
import { useSlotAction, useToggleSlot } from "../navigation/bookmarks";
import { reference, StorageError } from "../navigation/common";
import { isOn, lastUsedSlot, type useLibrary } from "../navigation/library";
import { type Beside, Sheet } from "../sheet";
import { useSwipe } from "../swipe";
import type { Ayah, Catalog, Passage, ReaderPage, Word } from "../types";
import type { Tafsir } from "./choices";
import { Library } from "./library";
import { Manager } from "./manager";
import { Panel } from "./panel";
import { type Edge, type Segment, type StudyChoices, segments, swiped } from "./tabs";
import "./panel.css";

export { TafsirPage } from "./library";
export { TafsirPicker } from "./picker";

/** A word's own recording. [onPlay] runs first, so the reader's recitation does not talk over it. */
function AudioButton({ word, onPlay }: { word: Word; onPlay: () => void }) {
  const t = useTranslations("Study");
  const [playing, setPlaying] = useState(false);
  const [failed, setFailed] = useState(false);
  const player = useRef<HTMLAudioElement>(null);
  const file = [word.surah, word.ayah, word.word].map((n) => String(n).padStart(3, "0")).join("");
  async function toggle() {
    // Create the audio only on demand. Its transcript is the word beside this button.
    const audio =
      player.current ??
      new Audio(`https://resources.surahpedia.com/Word_by-Word/${word.surah}/${file}.mp3`);
    player.current = audio;
    audio.onplaying = () => setPlaying(true);
    audio.onpause = audio.onended = () => setPlaying(false);
    audio.onerror = () => {
      setFailed(true);
      setPlaying(false);
      player.current = null;
    };
    if (playing) audio.pause();
    else {
      setFailed(false);
      onPlay();
      try {
        audio.currentTime = 0;
        await audio.play();
      } catch {
        setFailed(true);
      }
    }
  }
  useEffect(() => () => player.current?.pause(), []);
  return (
    <>
      <button
        type="button"
        className="icon-btn shrink-0"
        aria-label={t(playing ? "stop" : "play")}
        onClick={toggle}
      >
        {playing ? <Square size={18} /> : <Volume2 size={20} />}
      </button>
      {failed && (
        <span role="alert" className="text-xs text-destructive">
          {t("audioFailed")}
        </span>
      )}
    </>
  );
}

/**
 * What the reader does for the word panel's «خيارات الآية» (navigation/actions.tsx): each takes the ayah the panel
 * shows and the page it is on, which may be another than the one the panel opened on.
 */
interface Bridge {
  onShare: (ayah: Ayah, source: ReaderPage) => void;
  /** «تفسير الآية»: the study sheet of the ayah. */
  onStudy: (ayah: Ayah, source: ReaderPage) => void;
  /** «استمع من هنا». */
  onListen?: (ayah: Ayah) => void;
  /** «المتشابهات»: the similar passages of the ayah. */
  onSimilar?: (ayah: Ayah, source: ReaderPage) => void;
  /** The panel went to another word: the page tints the ayah it shows. */
  onMove: (word: Word, ayah: Ayah, source: ReaderPage) => void;
}

interface Props {
  catalog: Catalog;
  page: ReaderPage;
  ayah: Ayah;
  word?: Word;
  /** What the word panel opens on, «الكلمة» unless told otherwise. */
  segment?: Segment;
  onClose: () => void;
  tafsir: Tafsir;
  /** Runs before a word's recording plays: the reader pauses its recitation. */
  onWordAudio: () => void;
  /** The reader's marks, which the tafsirs carry too. */
  library: ReturnType<typeof useLibrary>;
  /** The tafsir to open on: the one a mark in the index or a search result names. */
  book?: number;
  /** The passage of [book] to scroll to and flash. */
  passage?: Passage;
  /** The word panel's tabs, which the reader keeps from one panel to the next (tabs.ts). */
  choices: StudyChoices;
  onChoices: (choices: StudyChoices) => void;
  /** The word panel's way to the ayah actions. */
  bridge: Bridge;
  beside: Beside;
  /** The press on the page that opened it, and whether it leaves the page in use (sheet.tsx). */
  press?: object;
  free: boolean;
}

export function StudySheet({
  catalog,
  page,
  ayah,
  word,
  segment,
  onClose,
  tafsir,
  onWordAudio,
  library,
  book,
  passage,
  choices,
  onChoices,
  bridge,
  beside,
  press,
  free,
}: Props) {
  const t = useTranslations("Study");
  const [manager, setManager] = useState(false);
  const onManage = () => setManager(true);
  return (
    <>
      {word ? (
        <StudyPanel
          catalog={catalog}
          initial={{ page, ayah, word }}
          opensOn={segment}
          onClose={onClose}
          onManage={onManage}
          tafsir={tafsir}
          onWordAudio={onWordAudio}
          library={library}
          choices={choices}
          onChoices={onChoices}
          bridge={bridge}
          beside={beside}
          press={press}
          free={free}
        />
      ) : (
        <Sheet
          title={t("title", { reference: reference(catalog, ayah.key) })}
          beside={beside}
          press={press}
          free={free}
          onClose={onClose}
        >
          <div className="p-4">
            <p className="quran-font mb-4 rounded-2xl bg-card p-4 text-2xl leading-[2]">
              {ayah.text}
            </p>
            <Library
              page={page}
              ayah={ayah}
              tafsir={tafsir}
              onManage={onManage}
              library={library}
              catalog={catalog}
              initialBook={book}
              reveal={passage}
            />
          </div>
        </Sheet>
      )}
      {manager && <Manager catalog={catalog} tafsir={tafsir} onClose={() => setManager(false)} />}
    </>
  );
}

interface Focus {
  page: ReaderPage;
  ayah: Ayah;
  word: Word;
}

/**
 * The last used bookmark, put on the ayah or taken off it in one press (navigation/library.ts [toggledOn]); the panel
 * stays open, and what was moved can be put back from the notice. Once pressed, the panel keeps offering that same
 * bookmark, even when taking it off makes another one the last used: [pinned] is that bookmark's id, which the panel
 * holds for its whole visit (native pins it the same way), since this button leaves with the segments that have no ayah
 * of their own. Its state is what was saved: a save that failed leaves it as it was, and the panel says why.
 */
function QuickBookmark({
  ayah,
  library,
  disabled,
  pinned,
  onPin,
}: {
  ayah: Ayah;
  library: ReturnType<typeof useLibrary>;
  disabled: boolean;
  pinned?: number;
  onPin: (id: number) => void;
}) {
  const action = useSlotAction();
  const toggle = useToggleSlot(library);
  const slot = library.slots.find((item) => item.id === pinned) ?? lastUsedSlot(library.slots);
  // No bookmark at all: «فاصل آخر…» of «خيارات الآية» makes one.
  if (!slot) return null;
  const on = isOn(slot, ayah.key);
  const label = action(slot, ayah.key);
  // The bookmark's hue in both states, so the reader knows which bookmark a tap moves: outlined while it is
  // elsewhere, filled once it marks this ayah. The icon's shade is the one that keeps 3:1 (navigation/bookmarks.css).
  const ink = `var(--bookmark-${slot.color}-ink)`;
  return (
    <button
      type="button"
      className="icon-btn data-on:rounded-[0.9rem]"
      data-on={on ? "" : undefined}
      aria-pressed={on}
      disabled={disabled}
      aria-label={label}
      title={label}
      style={{
        backgroundColor: on
          ? `color-mix(in srgb, var(--bookmark-${slot.color}) 20%, transparent)`
          : undefined,
      }}
      onClick={() => {
        onPin(slot.id);
        toggle(slot, ayah);
      }}
    >
      <Bookmark aria-hidden="true" color={ink} fill={on ? ink : "none"} />
    </button>
  );
}

function StudyPanel({
  catalog,
  initial,
  opensOn = "word",
  onClose,
  onManage,
  tafsir,
  onWordAudio,
  library,
  choices,
  onChoices,
  bridge,
  beside,
  press,
  free,
}: {
  catalog: Catalog;
  /** What the panel opens on, and goes to with the next [press]. */
  initial: Focus;
  opensOn?: Segment;
  onClose: () => void;
  onManage: () => void;
  tafsir: Tafsir;
  onWordAudio: () => void;
  library: ReturnType<typeof useLibrary>;
  choices: StudyChoices;
  onChoices: (choices: StudyChoices) => void;
  bridge: Bridge;
  beside: Beside;
  press?: object;
  free: boolean;
}) {
  const t = useTranslations("Study");
  const [focus, setFocus] = useState(initial);
  const [segment, setSegment] = useState<Segment>(opensOn);
  // Set by a swipe from the segment beside this one, until its tabs are there (panel.tsx).
  const [edge, setEdge] = useState<Edge>();
  const tabs = useRef<{ labels: string[]; selected?: string }>(undefined);
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const [pinned, pin] = useState<number>();
  // «خيارات الآية» turns this sheet into the ayah actions. The panel stays mounted underneath, hidden, so that the way
  // back finds its segment, its tab and its loaded text as they were; the scroll position is kept by hand, since not
  // every browser gives it back to what was hidden. The actions keep the ayah and page they were opened for: a note
  // being written there must be saved on that ayah whatever the panel underneath does.
  const [actions, showActions] = useState<{ ayah: Ayah; page: ReaderPage }>();
  const text = useRef<HTMLDivElement>(null);
  const scrolled = useRef<number>(undefined);
  const backButton = useRef<HTMLButtonElement>(null);
  const optionsButton = useRef<HTMLButtonElement>(null);
  // A word pressed beside the panel, in the segment that is open. What the last one still waits for does not come over
  // it.
  const [shown, setShown] = useState(press);
  if (shown !== press) {
    setShown(press);
    setFocus(initial);
    showActions(undefined);
    setBusy(false);
    setFailed(false);
  }
  const moves = useRef(0);
  // biome-ignore lint/correctness/useExhaustiveDependencies: each press ends the moves of the one before.
  useLayoutEffect(() => {
    moves.current++;
    scrolled.current = undefined;
  }, [press]);
  useLayoutEffect(() => {
    const scroller = text.current;
    if (actions) {
      backButton.current?.focus();
    } else if (scrolled.current !== undefined) {
      if (scroller) scroller.scrollTop = scrolled.current;
      scrolled.current = undefined;
      optionsButton.current?.focus({ preventScroll: true });
    }
  }, [actions]);
  const { page, ayah, word } = focus;
  const where = reference(catalog, ayah.key);
  const surah = catalog.surahs[ayah.surah - 1];
  const title =
    segment === "page"
      ? t("pageTitle", { number: formatNumber(page.page) })
      : segment === "surah"
        ? t("surahTitle", { name: surah?.name ?? "" })
        : where;
  const bridged = segment === "word" || segment === "ayah";

  // Try within the current page before loading the neighboring page. At a
  // surah boundary the first word can still be on the page already open.
  function destination(step: number) {
    if (segment === "surah") return catalog.surahs[ayah.surah - 1 + step]?.page;
    const units = segment === "ayah" ? page.ayahs : page.words;
    const i = units.findIndex((unit) => unit.key === (segment === "ayah" ? ayah.key : word.key));
    if (segment !== "page" && units[i + step]) return page.page;
    const target = page.page + step;
    return target >= 1 && target <= 604 ? target : undefined;
  }
  async function move(step: number) {
    const target = destination(step);
    if (!target || busy) return;
    const own = ++moves.current;
    setBusy(true);
    setFailed(false);
    try {
      const next = target === page.page ? page : await readData<ReaderPage>(`page/${target}`);
      if (own !== moves.current) return;
      const at = step === 1 ? 0 : -1;
      let nextWord: Word | undefined;
      if (segment === "page") nextWord = next.words[0];
      else if (segment === "surah")
        nextWord = next.words.find((item) => item.surah === ayah.surah + step);
      else if (segment === "word")
        nextWord =
          next === page
            ? page.words[page.words.findIndex((w) => w.key === word.key) + step]
            : next.words.at(at);
      else {
        const nextAyah =
          next === page
            ? page.ayahs[page.ayahs.findIndex((a) => a.key === ayah.key) + step]
            : next.ayahs.at(at);
        nextWord = next.words.find((w) => Math.floor(w.key / 1000) === nextAyah?.key);
      }
      const key = nextWord && Math.floor(nextWord.key / 1000);
      const nextAyah = next.ayahs.find((a) => a.key === key);
      if (nextWord && nextAyah) {
        setFocus({ page: next, word: nextWord, ayah: nextAyah });
        bridge.onMove(nextWord, nextAyah, next);
      } else setFailed(true);
    } catch {
      if (own === moves.current) setFailed(true);
    } finally {
      if (own === moves.current) setBusy(false);
    }
  }
  // The tabs and the tafsirs are rows that scroll sideways themselves.
  const swipe = useSwipe((step) => {
    // A segment still on its way is not one with nothing to show, which a swipe passes over.
    if (busy || !tabs.current) return;
    const to = swiped(segment, tabs.current.labels, tabs.current.selected, step);
    if (!to) return;
    if ("label" in to) onChoices({ ...choices, tabs: { ...choices.tabs, [segment]: to.label } });
    else {
      setSegment(to.segment);
      setEdge(to.edge);
    }
    // The swipe may have begun far down a long text: the next one starts at its top.
    text.current?.scrollTo({ top: 0 });
  }, ".overflow-x-auto");
  const similar = bridge.onSimilar;
  const actionProps = actions && {
    catalog,
    ayah: actions.ayah,
    library,
    onClose,
    onStudy: () => bridge.onStudy(actions.ayah, actions.page),
    onShare: (shared: Ayah) => bridge.onShare(shared, actions.page),
    onListen: bridge.onListen,
    onSimilar: similar && (() => similar(actions.ayah, actions.page)),
  };
  return (
    <Sheet
      title={actions ? reference(catalog, actions.ayah.key) : title}
      beside={beside}
      press={press}
      free={free}
      onClose={onClose}
      back={
        actions
          ? { label: t("returnToWord"), onBack: () => showActions(undefined), ref: backButton }
          : undefined
      }
      actions={
        actionProps ? (
          <AyahHeaderActions {...actionProps} />
        ) : (
          bridged && (
            <>
              {/* While a move is pending, the ayah shown is about to change: neither may act on it meanwhile. */}
              <QuickBookmark
                ayah={ayah}
                library={library}
                disabled={busy}
                pinned={pinned}
                onPin={pin}
              />
              <button
                ref={optionsButton}
                type="button"
                className="icon-btn"
                disabled={busy}
                aria-label={t("actions")}
                title={t("actions")}
                onClick={() => {
                  scrolled.current = text.current?.scrollTop ?? 0;
                  showActions({ ayah, page });
                }}
              >
                {/* "More", as on Android and iOS: a list would read as the index. */}
                <Ellipsis aria-hidden="true" />
              </button>
            </>
          )
        )
      }
    >
      {actionProps && <AyahActions {...actionProps} />}
      <div className="study-panel" hidden={!!actions}>
        <ChoiceGroup
          className="study-segments"
          aria-label={t("segments")}
          disabled={busy}
          value={segment}
          onChange={(item) => {
            setSegment(item as typeof segment);
            setEdge(undefined);
          }}
        >
          {segments.map((item) => (
            <Toggle key={item} value={item}>
              {t(item)}
            </Toggle>
          ))}
        </ChoiceGroup>
        <div ref={text} className="study-text overflow-y-auto" {...swipe}>
          {bridged && library.error && <StorageError />}
          {failed && (
            <p role="alert" className="pb-3 text-destructive">
              {t("failed")}
            </p>
          )}
          {segment === "ayah" && (
            <p className="quran-font mb-3 text-2xl leading-[2]">{ayah.text}</p>
          )}
          <Panel
            page={page}
            ayah={ayah}
            word={word}
            segment={segment}
            tafsir={tafsir}
            onManage={onManage}
            choices={choices}
            onChoices={onChoices}
            edge={edge}
            onEntered={() => setEdge(undefined)}
            shown={tabs}
          />
        </div>
        <div className="study-steps">
          <button
            className="icon-btn"
            type="button"
            disabled={!destination(-1) || busy}
            onClick={() => move(-1)}
            aria-label={t("previous")}
          >
            <ChevronLeft className="rtl:rotate-180" />
          </button>
          <div className="study-step">
            {/* Read out as the steps change it: the title of a dialog is not. */}
            <p aria-live="polite" className="min-w-0">
              {segment === "word" ? (
                <>
                  <span className="sr-only">{where}، </span>
                  <span className="quran-font text-2xl leading-normal text-primary">
                    {word.text}
                  </span>
                </>
              ) : segment === "ayah" ? (
                t("ayahNumber", { number: formatNumber(ayah.ayah) })
              ) : (
                title
              )}
            </p>
            {/* Gone while the ayah actions take the panel's place, so that its recording stops there, playing or
                still loading, as on Android and iOS: the panel stays mounted underneath, its player with it. */}
            {segment === "word" && !actions && (
              <AudioButton key={word.key} word={word} onPlay={onWordAudio} />
            )}
          </div>
          <button
            className="icon-btn"
            type="button"
            disabled={!destination(1) || busy}
            onClick={() => move(1)}
            aria-label={t("next")}
          >
            <ChevronRight className="rtl:rotate-180" />
          </button>
        </div>
      </div>
    </Sheet>
  );
}
