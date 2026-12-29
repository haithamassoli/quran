import { Toggle } from "@ui-sdk/react/toggle";
import { Bookmark, ChevronLeft, ChevronRight, Ellipsis, Square, Volume2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import { AyahActions, AyahHeaderActions } from "../navigation/actions";
import { useSlotName } from "../navigation/bookmarks";
import { reference, StorageError } from "../navigation/common";
import { isOn, lastUsedSlot, toggledOn, type useLibrary } from "../navigation/library";
import { type Beside, Sheet } from "../sheet";
import type { Ayah, Catalog, Passage, ReaderPage, Word } from "../types";
import type { Tafsir } from "./choices";
import { Library } from "./library";
import { Manager } from "./manager";
import { Panel } from "./panel";
import { type Segment, type StudyChoices, segments } from "./tabs";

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
        />
      ) : (
        <Sheet
          title={t("title", { reference: reference(catalog, ayah.key) })}
          beside={beside}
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
 * stays open. Once pressed, the panel keeps offering that same bookmark, even when taking it off makes another one
 * the last used: [pinned] is that bookmark's id, which the panel holds for its whole visit (native pins it the same
 * way), since this button leaves with the segments that have no ayah of their own. Its state is what was saved: a
 * save that failed leaves it as it was, and the panel says why.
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
  const t = useTranslations("Study");
  const slotName = useSlotName();
  const slot = library.slots.find((item) => item.id === pinned) ?? lastUsedSlot(library.slots);
  // No bookmark at all: «فاصل آخر…» of «خيارات الآية» makes one.
  if (!slot) return null;
  const on = isOn(slot, ayah.key);
  const label = t(on ? "quickBookmarkRemove" : "quickBookmarkPlace", { name: slotName(slot) });
  const color = `var(--bookmark-${slot.color})`;
  // The bookmark's hue in both states, so the reader knows which bookmark a tap moves: outlined while it is
  // elsewhere, filled once it marks this ayah. The icon's shade is the one that keeps 3:1 (navigation/bookmarks.css).
  const ink = `var(--bookmark-${slot.color}-ink)`;
  return (
    <button
      type="button"
      className="icon-btn size-12 min-h-12 data-on:rounded-[0.9rem]"
      data-on={on ? "" : undefined}
      aria-pressed={on}
      disabled={disabled}
      aria-label={label}
      title={label}
      style={{
        backgroundColor: on ? `color-mix(in srgb, ${color} 20%, transparent)` : "var(--secondary)",
      }}
      onClick={() => {
        onPin(slot.id);
        library.saveSlot(toggledOn(slot, ayah));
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
}: {
  catalog: Catalog;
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
}) {
  const t = useTranslations("Study");
  const [focus, setFocus] = useState(initial);
  const [segment, setSegment] = useState<Segment>(opensOn);
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const [pinned, pin] = useState<number>();
  // «خيارات الآية» turns this sheet into the ayah actions. The panel stays mounted underneath, hidden, so that the
  // way back finds its segment, its tab and its loaded text as they were; the scroll position is kept by hand,
  // since both share the sheet's body. The actions keep the ayah and page they were opened for: a note being written
  // there must be saved on that ayah whatever the panel underneath does.
  const [actions, showActions] = useState<{ ayah: Ayah; page: ReaderPage }>();
  const body = useRef<HTMLDivElement>(null);
  const scrolled = useRef<number>(undefined);
  const backButton = useRef<HTMLButtonElement>(null);
  const optionsButton = useRef<HTMLButtonElement>(null);
  useLayoutEffect(() => {
    const scroller = body.current;
    if (actions) {
      scroller?.scrollTo({ top: 0 });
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
    setBusy(true);
    setFailed(false);
    try {
      const next = target === page.page ? page : await readData<ReaderPage>(`page/${target}`);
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
      setFailed(true);
    } finally {
      setBusy(false);
    }
  }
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
      // The bar under the segments shows the reference: the header would say it a second time.
      hideTitle={!actions && bridged}
      beside={beside}
      onClose={onClose}
      bodyRef={body}
      back={
        actions
          ? { label: t("returnToWord"), onBack: () => showActions(undefined), ref: backButton }
          : undefined
      }
      actions={actionProps ? <AyahHeaderActions {...actionProps} /> : undefined}
    >
      {actionProps && <AyahActions {...actionProps} />}
      <div className="p-4 pt-0" hidden={!!actions}>
        {/* The segments and the ayah's actions stay at hand however far the reader has scrolled. */}
        <div className="sticky top-0 z-10 -mx-4 bg-(--sheet) px-4 pt-4 pb-1">
          <ChoiceGroup
            className="flex items-center gap-0.5 rounded-full bg-secondary p-1"
            aria-label={t("segments")}
            disabled={busy}
            value={segment}
            onChange={(item) => setSegment(item as typeof segment)}
          >
            {segments.map((item) => (
              <Toggle
                key={item}
                value={item}
                className="min-h-10 flex-1 rounded-full px-1 text-xs font-medium whitespace-nowrap aria-pressed:bg-primary aria-pressed:text-primary-foreground sm:text-sm"
              >
                {t(item)}
              </Toggle>
            ))}
          </ChoiceGroup>
          {bridged && (
            <div className="mt-3 flex min-h-12 items-center gap-2">
              <span className="min-w-0 flex-1 truncate ps-1 font-semibold text-primary">
                {where}
              </span>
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
                disabled={busy}
                className="pill min-h-12 bg-(--primary-container) text-(--on-primary-container) hover:bg-(--primary-container) hover:brightness-95"
                onClick={() => {
                  scrolled.current = body.current?.scrollTop ?? 0;
                  showActions({ ayah, page });
                }}
              >
                {/* "More", as on Android and iOS: a list would read as the index. */}
                <Ellipsis aria-hidden="true" />
                {t("actions")}
              </button>
            </div>
          )}
          {bridged && library.error && <StorageError />}
        </div>
        <div className="my-3 flex items-center justify-between gap-1">
          <button
            className="icon-btn shrink-0"
            type="button"
            disabled={!destination(-1) || busy}
            onClick={() => move(-1)}
            aria-label={t("previous")}
          >
            <ChevronLeft className="rtl:rotate-180" size={20} />
          </button>
          {segment === "word" ? (
            <div className="flex flex-wrap items-center justify-center gap-1">
              <span className="quran-font text-3xl text-primary">{word.text}</span>
              {/* Gone while the ayah actions take the panel's place, so that its recording stops there, playing or
                  still loading, as on Android and iOS: the panel stays mounted underneath, its player with it. */}
              {!actions && <AudioButton key={word.key} word={word} onPlay={onWordAudio} />}
            </div>
          ) : (
            // The ayah's reference is in the row above when the panel offers its actions.
            !bridged && <span className="text-sm text-muted-foreground">{title}</span>
          )}
          <button
            className="icon-btn shrink-0"
            type="button"
            disabled={!destination(1) || busy}
            onClick={() => move(1)}
            aria-label={t("next")}
          >
            <ChevronRight className="rtl:rotate-180" size={20} />
          </button>
        </div>
        {failed && (
          <p role="alert" className="text-destructive">
            {t("failed")}
          </p>
        )}
        {segment === "ayah" && <p className="quran-font mb-3 text-2xl leading-[2]">{ayah.text}</p>}
        <Panel
          page={page}
          ayah={ayah}
          word={word}
          segment={segment}
          tafsir={tafsir}
          onManage={onManage}
          choices={choices}
          onChoices={onChoices}
        />
      </div>
    </Sheet>
  );
}
