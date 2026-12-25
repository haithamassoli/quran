"use client";

import { Pointer } from "lucide-react";
import dynamic from "next/dynamic";
import { useTranslations } from "next-intl";
import {
  type ReactNode,
  useEffect,
  useEffectEvent,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { formatNumber } from "@/lib/format";
import { type Receipt, receiptKey, watchImports } from "./backup/tabs";
import type { ReaderActions } from "./chrome";
import { readData } from "./data";
import {
  loadAutoScrollBar,
  loadAyahSheet,
  loadChrome,
  loadDisplaySheet,
  loadDownloadOffer,
  loadHifz,
  loadIndexDrawer,
  loadListening,
  loadMediaSession,
  loadPager,
  loadPlayer,
  loadPractice,
  loadRecitationDock,
  loadSearchSheet,
  loadSettingsSheet,
  loadSharePage,
  loadSimilarPlaces,
  loadSimilarSheet,
  loadStudySheet,
  loadTafsirPage,
  loadTafsirPicker,
  loadTajweedKey,
  loadTextMushaf,
  loadTour,
} from "./features";
import type { Portion } from "./hifz/portion";
import { useListenMorph } from "./listen-morph";
import { useFollowRecitation } from "./listening/follow";
import type { Player } from "./listening/player";
import {
  isSession,
  type Mode,
  modes,
  reopenedSession,
  type SessionMode,
  savedMode,
  showsPages,
  showsText,
} from "./modes";
import { Mushaf } from "./mushaf";
import { useLibrary } from "./navigation/library";
import { Notices, notify } from "./notice";
// Counts the pointers pressed from the start; the sheets that read it load later (pointers.ts).
import "./pointers";
import { Continuous, loadPage, Retry } from "./pages";
import { within } from "./prepare";
import { recall, remember, usePreferences } from "./settings";
import { TwoPages } from "./sheet";
import { split, useSplit } from "./split";
import { takeQuranOnly, useTafsir } from "./study/choices";
import type { StudyChoices } from "./study/tabs";
import { TipCard, useCoarsePointer, useLearned, useTip } from "./tip";
import { readingKey } from "./turns";
import type { Ayah, Catalog, GoTo, Passage, ReaderPage, Word } from "./types";
import { useVoiceFollow } from "./voice-follow";
import { useWindowShape } from "./window-shape";
import "./reader.css";

const DownloadOffer = dynamic(loadDownloadOffer);
const Listening = dynamic(loadListening);
const Practice = dynamic(loadPractice);
const Hifz = dynamic(loadHifz);
const StudySheet = dynamic(loadStudySheet);
const TafsirPicker = dynamic(loadTafsirPicker);
const TafsirPage = dynamic(loadTafsirPage);
const IndexDrawer = dynamic(loadIndexDrawer);
const SearchSheet = dynamic(loadSearchSheet);
const AyahSheet = dynamic(loadAyahSheet);
const TextMushaf = dynamic(loadTextMushaf);
const TajweedKey = dynamic(loadTajweedKey);
const DisplaySheet = dynamic(loadDisplaySheet);
const AutoScrollBar = dynamic(loadAutoScrollBar);
const RecitationDock = dynamic(loadRecitationDock);
const SharePage = dynamic(loadSharePage);
const SimilarSheet = dynamic(loadSimilarSheet);
// Each in a Suspense boundary of its own: the tour opens with the reader on a first visit, which would otherwise
// wait for its code too.
const SettingsSheet = dynamic(loadSettingsSheet, { loading: () => null });
const Tour = dynamic(loadTour, { loading: () => null });

// The page does not wait for its controls, a quarter of the reader's own JavaScript with their menus and tooltips.
// Asked for as soon as this file runs: on a later visit the browser has them, and they are here before the page. The
// turning pages draw the page, for a reader who chose them, and go before the controls. While either is missing, a
// slow connection or a lost one, the reader still shows the page, alone, and what runs over it.
const chrome = split(loadChrome);
const pager = split(loadPager);
// The words with a line under them, asked for only once a page has them to show.
const similarPlaces = split(() => loadSimilarPlaces().then((load) => load()));
const turnsPages = () =>
  recall("reader-vertical") === "0" && showsPages(savedMode(recall("reader-mode")));
// How long a page that is ready waits for them at the most, not to be drawn alone first and again in their place.
const PAGER_WAIT_MS = 2000;
if (typeof window !== "undefined")
  (turnsPages() ? pager.ask() : Promise.resolve()).then(chrome.ask, chrome.ask).catch(() => {});

/**
 * Marks the history entries whose address the reader wrote itself ([reopenedSession]). A new object each time: Next.js
 * copies its router state into the one it is given, and skips its own bookkeeping for an object that already has it.
 */
const ownAddress = () => ({ reader: true });

interface Start {
  catalog: Catalog;
  page: ReaderPage;
  selected?: number;
  /** Memorization or listening, left open by the last visit. */
  reopen?: SessionMode;
}
async function start(surah?: number): Promise<Start | null> {
  const turning = turnsPages() ? pager.ask() : undefined;
  turning?.catch(() => {});
  const catalog = await readData<Catalog | null>("catalog");
  if (!catalog) return null;
  // The offline shell is the home page, even on a direct surah URL.
  surah ??= Number(/^\/surah\/(\d{1,3})$/.exec(location.pathname)?.[1]);
  const linkedPage = Number(/^#page-(\d{1,3})$/.exec(location.hash)?.[1]);
  let number =
    linkedPage || (surah ? catalog.surahs[surah - 1]?.page : Number(recall("reader-page")));
  let selected: number | undefined;
  const key = Number(/^#ayah-(\d{4,6})$/.exec(location.hash)?.[1]);
  if (key) {
    const { ayahs } = await readData<{ ayahs: Ayah[] }>(
      `search?q=${Math.floor(key / 1000)}:${key % 1000}`,
    );
    if (ayahs[0]) {
      number = ayahs[0].page;
      selected = ayahs[0].key;
    }
  }
  const page = await loadPage(
    number && Number.isInteger(number) && number >= 1 && number <= 604 ? number : 1,
  );
  // The reader writes its page into the address as it turns them: a reload of that address is the same visit going
  // on, not a link.
  const own = (window.history.state as { reader?: unknown } | null)?.reader === true;
  const linked = location.pathname !== "/" || (location.hash !== "" && !own);
  const reopen = reopenedSession(recall("reader-session"), linked);
  // A link ends the session it did not open: reading on from it and reloading must not bring memorization back.
  if (linked) remember("reader-session", "");
  if (turning && !reopen) await within(turning, PAGER_WAIT_MS).catch(() => {});
  return { catalog, page, selected, reopen };
}

export function Reader({ surah, children }: { surah?: number; children: ReactNode }) {
  const t = useTranslations("Reader");
  useEffect(watchImports, []);
  const [initial, set] = useState<Start | null>();
  const [error, fail] = useState(false);
  useEffect(() => {
    if (error) return;
    let current = true;
    start(surah).then(
      (value) => {
        if (current) set(value);
      },
      () => {
        if (current) fail(true);
      },
    );
    return () => {
      current = false;
    };
  }, [surah, error]);
  if (initial === null)
    return (
      <>
        <p className="text-center py-3 bg-muted">{t("missing")}</p>
        {children}
      </>
    );
  if (!initial)
    return (
      <div className="reader items-center justify-center">
        {error ? (
          <Retry retry={() => fail(false)} />
        ) : (
          // In the system's font: the interface font would load for this line alone, ahead of the page it announces.
          <p role="status" className="font-[system-ui]">
            {t("loading")}
          </p>
        )}
      </div>
    );
  return (
    <Session
      initial={initial}
      tour={location.pathname === "/" && !location.hash && !recall("reader-tour")}
    />
  );
}

/** The ayah sheet, or the study sheet: the word panel with a [word], the ayah's tafsirs without. */
type AyahOverlay = {
  type: "ayah" | "study";
  ayah: Ayah;
  source: ReaderPage;
  word?: Word;
  book?: number;
  /** A passage of that [book] to scroll to and flash: a row of «التظليلات» or a search result. */
  passage?: Passage;
};

/**
 * What opens over the reader. Each sheet's file says what it shows; `tajweed-key` is the palette beside the tajweed
 * mode, `display` the «العرض» button, `share` the share button of the ayah actions. Shared from the word panel's
 * «خيارات الآية», the share sheet opens over the panel, which stays [over] it as it was for the way back.
 */
type Overlay =
  | "index"
  | "search"
  | "settings"
  | "picker"
  | "voice"
  | "tour"
  | "display"
  | "hifz"
  | "tajweed-key"
  | AyahOverlay
  | { type: "similar"; ayah: Ayah; source: ReaderPage; word?: Word }
  | { type: "share"; ayah: Ayah; source: ReaderPage; over?: AyahOverlay };

/** The automatic scroll while it runs; `null` when it does not. */
type Auto = { paused: boolean } | null;

const noRecitation = () => undefined;
const noSubscription = () => () => {};

/**
 * The controls of what runs over the page, the recitation, the automatic scroll or the voice follow: one floating row
 * that stays while the bars hide. In a compact window it floats above the toolbar while the bars show ([raised]) and
 * comes down to the foot once they hide; in a wide one it keeps to the foot, between the rails. It is not part of the
 * bars' code: a recitation may start from the page before they have come, and must not play without its pause.
 */
function SessionRow({ raised, children }: { raised: boolean; children: ReactNode }) {
  return (
    <div className="reader-foot session" data-raised={raised ? "" : undefined}>
      <div className="reader-session settles">{children}</div>
    </div>
  );
}

function Session({ initial, tour }: { initial: Start; tour: boolean }) {
  const t = useTranslations("Reader");
  const { catalog } = initial;
  const [page, setPage] = useState(initial.page);
  // What failed to open, kept whole for «إعادة المحاولة»: the page, its ayah, and the tafsir a mark asked for.
  const [error, setError] =
    useState<[page: number, key?: number, book?: number, passage?: Passage]>();
  const [selected, select] = useState(initial.selected);
  const [bars, show] = useState(true);
  // A take of the memorization owns the keyboard: a turned page would throw it away.
  const [taking, setTaking] = useState(false);
  // The page the map of «حفظي» was asked to recite, until it opens; `asked` starts the mode again on a page it is on.
  const [testing, setTesting] = useState<number>();
  const [asked, setAsked] = useState(0);
  // Today's portion of «حفظي» while it is recited, page after page.
  const [portion, setPortion] = useState<Portion>();
  const [zoomed, zoom] = useState(
    () => matchMedia("(orientation: landscape) and (max-height: 530px)").matches,
  );
  const [mode, change] = useState<Mode>(() => {
    if (initial.reopen === "practice") return "practice";
    const stored = recall("reader-mode");
    // «نص القرآن» of the tafsir picker is the text mushaf now: a tafsir mode left on it opens as the text mushaf.
    if (stored === "tafsir" && takeQuranOnly()) {
      remember("reader-mode", "text");
      return savedMode("text");
    }
    return savedMode(stored);
  });
  const [overlay, setOverlay] = useState<Overlay | undefined>(tour ? "tour" : undefined);
  const [auto, setAuto] = useState<Auto>(null);
  const [modeMenu, setModeMenu] = useState(false);
  // One recitation for the whole reader, made on first use so that its code loads only then. The listening screen
  // and the dock show the same one, and it goes on while either closes.
  const [player, setPlayer] = useState<Player>();
  const making = useRef<Promise<Player>>(undefined);
  const request = useRef(0);
  const live = useRef(true);
  useEffect(() => {
    live.current = true;
    return () => {
      live.current = false;
    };
  }, []);
  const [docked, dock] = useState(false);
  const morph = useListenMorph();
  const Controls = useSplit(chrome);
  // The listening screen the last visit left open needs the player first: until it is made, a loading line stands in
  // for the mushaf, which would otherwise flash between the two.
  const [reopening, setReopening] = useState(initial.reopen === "listening");
  const recitation = useSyncExternalStore(
    player?.subscribe ?? noSubscription,
    player?.snapshot ?? noRecitation,
    noRecitation,
  );
  // The page that was open when the memorization began, until another one is turned to: no page that comes later may
  // show its words first, not even this one again.
  const [entered, enter] = useState<number>();
  const preferences = usePreferences();
  const { prefs, setValue } = preferences;
  const shape = useWindowShape();
  const paged = showsPages(mode);
  const vertical = prefs.vertical || auto !== null;
  const zoomable = shape.rails && paged && !vertical;
  const isZoomed = zoomed && zoomable;
  // The text mushaf keeps the direction chosen while it scrolls by itself: it goes on from page to page in both.
  const column = mode === "text" && prefs.vertical;
  // The modes whose bars leave the page to the reader; the tafsir keeps them.
  const hides = paged || mode === "text";
  const turns = paged && !vertical && !isZoomed;
  const Pager = useSplit(pager, turns);
  // One page on the stage by itself: enlarged, or until the turning pages have come. The reader turns it then.
  const alone = isZoomed || (turns && !Pager);
  const spread = shape.spread && turns && !alone;
  const step = spread ? 2 : 1;
  const firstPage = (n: number) => n - ((n - 1) % step);
  const first = firstPage(page.page);
  // Never on the pages of the memorization, which this does not reach (practice/index.tsx).
  const marking = prefs.similarMarks && (paged || mode === "text");
  const places = useSplit(similarPlaces, marking);
  const library = useLibrary(page.page);
  const tafsir = useTafsir(catalog);
  const [offer, setOffer] = useState<Receipt & { message: string }>();
  const backup = useTranslations("Backup");
  useEffect(() => {
    try {
      const raw = sessionStorage.getItem(receiptKey);
      if (!raw) return;
      sessionStorage.removeItem(receiptKey);
      const receipt: Receipt = JSON.parse(raw);
      const success = backup(receipt.undo ? "undone" : "success");
      const message = receipt.skipped
        ? `${success} ${backup("skipped", { count: receipt.skipped, formatted: formatNumber(receipt.skipped) })}`
        : success;
      // A modal download offer would hide a snackbar beneath it.
      if (receipt.books.length || receipt.reciters.length) setOffer({ ...receipt, message });
      else notify(message);
    } catch {
      // Storage can be disabled independently of the reader.
    }
  }, [backup]);
  // The word panel's tabs outlive the panel: the next one opens on the tabs chosen in this one (study/tabs.ts).
  const [studyChoices, setStudyChoices] = useState<StudyChoices>({ tabs: {} });
  const pending = useRef<Parameters<GoTo>>([page.page]);
  // What the latest request came from, while its page is loading (openPage).
  const coming = useRef<"jump" | "follow" | "scroll">(undefined);
  // The jumps that arrived, which the continuous view follows even to the page the reader already has.
  const [jumps, setJumps] = useState(0);
  const touch = useRef({ x: 0, y: 0 });
  const visible = !hides || bars;
  const voice = useVoiceFollow({
    catalog,
    page,
    facing: spread ? (page.page === first ? first + 1 : first) : undefined,
    onStart: () => {
      request.current++;
      player?.pause();
      setAuto(null);
      select(undefined);
    },
    onTurn: (n, signal) => void openPage(n, undefined, "follow", signal),
    intro: overlay === "voice",
    openIntro: () => open("voice"),
    close: () => close(),
  });
  const playing = voice.bar
    ? undefined
    : docked && recitation
      ? recitation.surah * 1000 + recitation.ayah
      : undefined;
  // The page turns with the recited ayah in the mushaf; the tafsir and the text mushaf only mark it.
  const following = useFollowRecitation({
    recitation,
    docked,
    page: page.page,
    shown: (n) => firstPage(n) === first,
    follow: paged && !voice.bar && !auto,
    view: `${mode}:${step}`,
    // The voice turns the page behind whatever is open: a note being written keeps its draft.
    goTo: (n) => turn(n),
  });
  const toggle = () => {
    select(undefined);
    // A tap before the bars have come asks for them: it must not hide them before they were ever seen.
    show((value) => !Controls || !value);
  };
  // Whatever opens over the page pauses the automatic scroll; it never resumes on its own.
  const open = (next: Overlay) => {
    setOverlay(next);
    setAuto((current) => current && { paused: true });
  };
  const close = () => setOverlay(undefined);
  // The page reached stays; the reader's own direction comes back with the bars.
  const endAuto = () => {
    setAuto(null);
    show(true);
  };
  // The system's media controls belong to a recitation under way, docked or on the listening screen: once it ends
  // they let go, and cannot start the hidden player again.
  const engaged = docked || mode === "listening";
  // A headset can resume the paused dock even while another session occupies the foot.
  const stopFollowing = useEffectEvent(() => {
    voice.end();
    if (auto) endAuto();
  });
  const phase = recitation?.phase;
  useEffect(() => {
    if (phase === "playing" || phase === "loading") {
      stopFollowing();
    }
  }, [phase]);
  useEffect(() => (engaged ? player?.connect() : undefined), [player, engaged]);
  // The system's media controls show the surah's artwork for a recitation docked in the mushaf too.
  useEffect(() => {
    if (!player || !engaged) return;
    let leave: (() => void) | undefined;
    let gone = false;
    void loadMediaSession().then((connect) => {
      if (!gone) leave = connect(player, catalog);
    });
    return () => {
      gone = true;
      leave?.();
    };
  }, [player, catalog, engaged]);
  function makePlayer() {
    if (player) return Promise.resolve(player);
    making.current ??= loadPlayer().then(
      (Made) => {
        const made = new Made(catalog, page.ayahs[0]?.surah ?? 1);
        if (live.current) setPlayer(made);
        return made;
      },
      (error) => {
        // A chunk that did not load (offline, a new deployment) is asked for again by the next action.
        making.current = undefined;
        throw error;
      },
    );
    return making.current;
  }
  /**
   * Runs [then] once the player is made, unless the reader moved on meanwhile: a later action that waits for it, a
   * change of mode or leaving the reader voids it, so a recitation never starts behind the memorization or after
   * the reader is gone.
   */
  function withPlayer(then: (made: Player) => void) {
    const token = ++request.current;
    makePlayer().then(
      (made) => {
        if (live.current && token === request.current) then(made);
      },
      () => {},
    );
  }
  // biome-ignore lint/correctness/useExhaustiveDependencies: once, on the first render; a later one must not open the listening screen again.
  useEffect(() => {
    if (!reopening) return;
    // Nothing else can ask for the player behind the loading line, so no later request voids this one. A player that
    // does not load (offline, a new deployment) leaves the reader in its view.
    makePlayer()
      .then(
        () => {
          if (live.current) apply("listening");
        },
        () => {},
      )
      .finally(() => {
        if (live.current) setReopening(false);
      });
  }, []);
  /** Recites from [ayah], the first of the page by default, in the dock at the foot of the page. */
  function listen(ayah = page.ayahs[0]) {
    close();
    if (!ayah) return;
    voice.end();
    // The recitation takes the automatic scroll's place at the foot of the page (native ReaderPanels.listen): left
    // running, the scroll would hide the dock and go on turning pages.
    if (auto) endAuto();
    // The dock's code, fetched beside the player's: «استماع», moving into the dock, waits for it (chrome.tsx).
    void loadRecitationDock();
    withPlayer((made) => {
      following.start();
      made.playFrom(ayah.surah, ayah.ayah, ayah.page);
      morph(true, () => dock(true));
    });
  }
  function apply(value: Mode) {
    request.current++;
    // Memorization ends the recitation, its timer included.
    if (value === "practice") {
      player?.end();
      dock(false);
    }
    if (isSession(value) || value === "tafsir") voice.end();
    change(value);
    setAuto(null);
    enter(value === "practice" ? page.page : undefined);
    show(true);
    close();
    if (modes[value].saved) remember("reader-mode", value);
    remember("reader-session", isSession(value) ? value : "");
  }
  /** The portion as it is now: begun, a step further, or back at one to correct it. */
  function followPortion(next: Portion) {
    setPortion(next);
    const at = next.steps[next.index]?.page;
    if (!next.finished && at && at !== pending.current[0]) goTo(at);
  }
  function endPortion() {
    if (!portion) return;
    setPortion(undefined);
    apply(portion.mode);
    open("hifz");
  }
  function choose(value: Mode) {
    if (value === mode) return;
    if (value === "listening") withPlayer(() => apply(value));
    else apply(value);
  }
  function leaveListening() {
    const phase = player?.snapshot().phase;
    if (phase === "playing" || phase === "loading") dock(true);
    apply("reading");
  }
  /**
   * Shows page [n]. Only the latest request may finish: two searches can address different ayahs on the same page.
   * A turn the reader asks for (`jump`) closes what is open and selects [key]; one the recitation makes in the
   * background (`follow`) leaves the sheets, their drafts and the selection as they are, and a page that fails to load
   * leaves the reader where it is, the dock offering the way back. The continuous view reports the page its scroll
   * settled on (`scroll`): that page failing is the view's own to show and retry (pages.tsx `Slot`), where the reader
   * may already have scrolled on, so it never takes the whole reader over. Resolves false when this request failed.
   */
  function openPage(
    n: number,
    key: number | undefined,
    how: "jump" | "follow" | "scroll",
    signal?: AbortSignal,
  ): Promise<boolean> {
    if (n < 1 || n > 604) return Promise.resolve(true);
    const target: Parameters<GoTo> = [n, key];
    const before = pending.current;
    pending.current = target;
    // A turn abandoned while its page loads (the scroll or the voice ended) hands the keys back the page they were
    // on, or the next arrow would skip the page that never came. The voice also aborts a turn that already arrived,
    // at its next word: that page stays.
    let loading = true;
    signal?.addEventListener(
      "abort",
      () => {
        if (loading && pending.current === target) pending.current = before;
      },
      { once: true },
    );
    coming.current = how;
    if (how !== "follow") setError(undefined);
    // A scroll reports its page once it has settled, by which time a sheet may have been opened on purpose.
    if (how === "jump") close();
    return loadPage(n).then(
      (next) => {
        loading = false;
        if (signal?.aborted || pending.current !== target) return true;
        coming.current = undefined;
        const hash = key ? `#ayah-${key}` : `#page-${n}`;
        if (location.hash !== hash) window.history.replaceState(ownAddress(), "", `/${hash}`);
        document.title = `${t("page", { page: formatNumber(n) })} · ${next.surahs.map((id) => catalog.surahs[id - 1]?.name).join("، ")}`;
        setPage(next);
        enter(undefined);
        // The text column stays where it is while the voice goes on in it (it keeps the recited line in view itself),
        // and starts again at a page it does not hold, or that the recitation's dock led back to.
        const held = voice.bar && document.querySelector(`.text-column [data-page="${n}"]`);
        if (how === "jump" || (how === "follow" && column && !held)) setJumps((value) => value + 1);
        if (how === "follow") return true;
        select(key);
        if (key) show(false);
        return true;
      },
      () => {
        loading = false;
        // A later request replaced this one: its own outcome is what counts.
        if (signal?.aborted || pending.current !== target) return true;
        coming.current = undefined;
        if (how === "jump") setError(target);
        return false;
      },
    );
  }
  const goTo: GoTo = (n, key) => void openPage(n, key, "jump");
  // A mark on a tafsir, from the index, or a passage the search found: the page turns to its ayah, so that closing the
  // tafsir finds the reader there, and the study sheet opens on that tafsir once the page is in.
  const openTafsir = (n: number, key: number, book: number, passage?: Passage) =>
    void openPage(n, key, "jump").then(async (opened) => {
      // A failure is the latest request's own (openPage): its retry opens the tafsir too, not the page alone.
      if (!opened) setError([n, key, book, passage]);
      if (!opened || pending.current[0] !== n || pending.current[1] !== key) return;
      const source = await loadPage(n);
      const ayah = source.ayahs.find((item) => item.key === key);
      if (ayah) open({ type: "study", ayah, source, book, passage });
    });
  const turn = (n: number) => openPage(n, undefined, "follow");
  // A page asked for elsewhere and still loading (the slider, the index, a key) wins over the place a fling settles
  // on: the scroller goes to that page once it arrives.
  const scrolledTo = (n: number) => {
    // Back on the page the reader has, only a page scrolled to before and still on its way is to be called off.
    if (coming.current === "jump" || (n === page.page && coming.current !== "scroll")) return;
    void openPage(n, undefined, "scroll");
  };
  useEffect(() => {
    const timer = setTimeout(() => remember("reader-page", String(page.page)), 500);
    return () => clearTimeout(timer);
  }, [page.page]);
  // On a touch screen the bars leave the page to the reader soon after it opens. A sheet that closes leaves them be:
  // the reader closed it to reach for another button, which the page would otherwise take for a tap on itself. The
  // memorization's controls leave when the reader goes on recalling, not by themselves.
  const practicing = mode === "practice";
  const sheetWasOpen = useRef(false);
  useEffect(() => {
    const closedSheet = sheetWasOpen.current && !overlay;
    sheetWasOpen.current = Boolean(overlay);
    if (
      !Controls ||
      overlay ||
      closedSheet ||
      !hides ||
      practicing ||
      auto ||
      !matchMedia("(pointer:coarse)").matches
    )
      return;
    const timer = setTimeout(() => show(false), 1200);
    return () => clearTimeout(timer);
  }, [Controls, overlay, hides, practicing, auto]);
  useEffect(() => {
    const listener = (e: KeyboardEvent) => {
      if (
        // The keys the turning pages took already (pager.tsx): the arrows, Home and End on the focused pages.
        e.defaultPrevented ||
        overlay ||
        taking ||
        document.querySelector('[role="menu"],dialog[open]') ||
        e.target instanceof HTMLInputElement ||
        e.target instanceof HTMLTextAreaElement ||
        e.ctrlKey ||
        e.altKey ||
        e.metaKey
      )
        return;
      if (e.key === "Escape") {
        if (auto) endAuto();
        else if (voice.bar) voice.end();
        else if (mode === "listening") leaveListening();
        else if (portion) endPortion();
        else if (mode === "practice") choose("reading");
        else show(true);
      }
      if (mode === "listening" || auto || portion) return;
      const at = firstPage(pending.current[0]);
      const turn = readingKey(e);
      // A button or a link takes Space itself, and a scroller the keys that scroll it.
      const focus = e.target instanceof Element ? e.target : null;
      if (e.key === " " && focus?.closest("button,a,summary,[role=button]")) return;
      if (turn === "next" || turn === "previous") {
        const forward = turn === "next";
        if (((paged && vertical) || column) && e.key !== "ArrowLeft" && e.key !== "ArrowRight") {
          // The vertical pages scroll a window at a time, smoothly, as the browser does in its own scroller; with
          // the focus in it the browser does it already.
          const scroller =
            document.querySelector<HTMLElement>(".text-pane") ??
            document.querySelector<HTMLElement>("[data-continuous],.reader-text");
          if (!scroller || (focus && scroller.contains(focus))) return;
          e.preventDefault();
          const by = e.key.startsWith("Arrow") ? 0.1 : 1;
          // The text column puts no page in above the text on its way (study/text-column.tsx).
          scroller.dispatchEvent(new Event("glide"));
          scroller.scrollBy({
            top: (forward ? by : -by) * scroller.clientHeight,
            behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth",
          });
          return;
        }
        // The enlarged page and the text modes scroll with these keys; the arrows across turn their page.
        if ((isZoomed || !paged) && !e.key.startsWith("Arrow")) return;
        if ((isZoomed || !paged) && (e.key === "ArrowUp" || e.key === "ArrowDown")) return;
        e.preventDefault();
        goTo(forward ? at + step : at - step);
      }
      if (turn === "first" || turn === "last") {
        e.preventDefault();
        goTo(turn === "first" ? 1 : firstPage(604));
      }
      if (mode !== "practice" && e.key === "/") {
        e.preventDefault();
        open("search");
      }
    };
    window.addEventListener("keydown", listener);
    return () => window.removeEventListener("keydown", listener);
  });
  const onAyah = (ayah: Ayah, source: ReaderPage = page) => open({ type: "ayah", ayah, source });
  const onWord = (word: Word, ayah: Ayah, source: ReaderPage) =>
    open({ type: "study", ayah, word, source });
  /**
   * The tip that teaches the page's two gestures, once: on the ordinary page (the tajweed one too) once it is ready,
   * with nothing over it, the menu of the modes included. The text mushaf has the same gestures, and its own tip about
   * the size of the text first. Closing it, or doing what it says, sends it away for good.
   */
  const sizeLearned = useLearned("reader-tip-text");
  const studyTip = useTip(
    "reader-tip-study",
    (paged || (mode === "text" && sizeLearned)) &&
      !overlay &&
      !modeMenu &&
      !error &&
      !auto &&
      !voice.bar,
  );
  const coarse = useCoarsePointer();
  // The ayah whose sheet is open keeps the tint of a selected one on the page beside it.
  const studied = typeof overlay === "object" ? overlay.ayah.key : undefined;
  // A sheet stands at the left edge, away from the rails that open most of them; of two facing pages, the even one is
  // at the left, and the sheet of an ayah on it goes to the right.
  const beside = (source: ReaderPage) => (spread && source.page % 2 === 0 ? "right" : "left");
  const nav = { catalog, page, library, goTo, openTafsir, onClose: close };
  // The study sheet stays mounted under the share sheet opened from its «خيارات الآية».
  const study =
    typeof overlay !== "object"
      ? undefined
      : overlay.type === "study"
        ? overlay
        : overlay.type === "share"
          ? overlay.over
          : undefined;
  // The presses of the drawn page and of the text mushaf alike, and the lines under words that one of them is about.
  const presses = {
    onAyah: (ayah: Ayah, source: ReaderPage) => {
      studyTip.dismiss();
      onAyah(ayah, source);
    },
    onWord: (word: Word, ayah: Ayah, source: ReaderPage) => {
      studyTip.dismiss();
      onWord(word, ayah, source);
    },
    onSimilar: (word: Word, ayah: Ayah, source: ReaderPage) =>
      open({ type: "similar", word, ayah, source }),
    onToggle: toggle,
    // A reader who recites to the microphone is not told what sets the ayah apart.
    marks: marking && !voice.bar ? places?.marks : undefined,
  };
  const mushaf = {
    catalog,
    page,
    topics: prefs.topics,
    selected: studied ?? selected,
    playing,
    voice: voice.mark,
    tajweed: mode === "tajweed",
    highlight: library.highlight,
    ...presses,
    reach: true,
  };
  if (reopening) {
    return (
      <div className="reader items-center justify-center">
        <p role="status">{t("loading")}</p>
      </div>
    );
  }
  if (mode === "listening" && player) {
    return <Listening catalog={catalog} page={page} player={player} onExit={leaveListening} />;
  }
  const actions: ReaderActions = {
    index: () => open("index"),
    search: () => open("search"),
    settings: () => open("settings"),
    display: () => open("display"),
    hifz: () => open("hifz"),
    listen: () => listen(),
    voice: (paged || mode === "text") && !voice.bar ? voice.entry : undefined,
    scroll:
      (paged || mode === "text") && !auto
        ? () => {
            // The automatic scroll pauses the recitation, and one asked for while the player still loads never
            // starts (native ReaderPanels): of the two, the later action wins.
            request.current++;
            player?.pause();
            voice.end();
            setAuto({ paused: false });
            show(false);
          }
        : undefined,
    zoom: zoomable ? { zoomed: isZoomed, toggle: () => zoom(!isZoomed) } : undefined,
    running: docked || auto !== null || !!voice.bar,
  };
  const speed = prefs.autoSpeed;
  const scrolling = auto
    ? {
        speed,
        paused: auto.paused,
        pause: () => setAuto((current) => current && { paused: true }),
        next:
          mode === "text" && !column && page.page < 604
            ? (signal: AbortSignal) => {
                void openPage(page.page + 1, undefined, "follow", signal).then((loaded) => {
                  if (!loaded && !signal.aborted) setAuto({ paused: true });
                });
              }
            : undefined,
      }
    : undefined;
  const session = auto ? (
    <AutoScrollBar
      speed={speed}
      paused={auto.paused}
      onSlower={() => setValue("autoSpeed", Math.round(speed * 2 - 1) / 2)}
      onFaster={() => setValue("autoSpeed", Math.round(speed * 2 + 1) / 2)}
      onPause={() => setAuto({ paused: true })}
      onResume={() => setAuto({ paused: false })}
      onEnd={endAuto}
    />
  ) : voice.bar ? (
    voice.bar
  ) : docked && player ? (
    <RecitationDock
      player={player}
      catalog={catalog}
      away={following.away}
      onOpenPlayer={() => choose("listening")}
      onReturn={following.returnTo}
      onEnd={() => {
        player.end();
        morph(false, () => dock(false));
      }}
    />
  ) : null;
  const slider = { page: page.page, catalog, goTo };
  const stacked = Boolean(session) && !shape.rails && visible && mode !== "practice";
  return (
    <div
      className="reader"
      data-rails={shape.rails && mode !== "practice" ? "" : undefined}
      data-docked={docked && !auto && !voice.bar ? "" : undefined}
      data-voice={voice.bar ? "" : undefined}
      // A session's row above the toolbar ([SessionRow]): what must stay clear of the foot keeps more room.
      data-stacked={stacked ? "" : undefined}
    >
      <h1 className="sr-only">
        {t("title")} · {t("page", { page: formatNumber(page.page) })}
      </h1>
      {/* The bars and the tip come before the page, whose every word is a stop of its own: Tab reaches them first.
          They float over it all the same (reader.css). */}
      {mode !== "practice" && (
        <>
          {Controls && (
            <Controls.Bars
              {...slider}
              rails={shape.rails}
              low={shape.low}
              visible={visible}
              previous={first - step}
              next={first + step}
              arrows={!auto}
              actions={actions}
              mode={{
                mode,
                tafsirTitle: tafsir.title,
                onChoose: choose,
                onTajweedKey: () => open("tajweed-key"),
                onPickTafsir: () => open("picker"),
                onMenu: setModeMenu,
              }}
            />
          )}
          {session && <SessionRow raised={stacked}>{session}</SessionRow>}
          {Controls && !shape.rails && (
            <Controls.BottomToolbar
              {...slider}
              visible={visible}
              actions={actions}
              docked={docked && !auto && !voice.bar}
            />
          )}
        </>
      )}
      {studyTip.state !== "hidden" && (
        <TipCard
          state={studyTip.state}
          onClose={studyTip.dismiss}
          icon={<Pointer aria-hidden="true" className="size-7" />}
        >
          {t(coarse === false ? "tipStudyMouse" : "tipStudy")}
        </TipCard>
      )}
      {error ? (
        <Retry
          retry={() => {
            const [n, key, book, passage] = error;
            if (key !== undefined && book !== undefined) openTafsir(n, key, book, passage);
            else goTo(n, key);
          }}
        />
      ) : mode === "practice" ? (
        <Practice
          key={portion ? `${portion.index}-${page.page}` : `${page.page}-${asked}`}
          page={page}
          catalog={catalog}
          goTo={goTo}
          onExit={() => choose("reading")}
          onIndex={() => open("index")}
          onSettings={() => open("settings")}
          onHifz={() => open("hifz")}
          controls={bars}
          onControls={show}
          onTake={setTaking}
          entering={entered === page.page}
          testing={testing === page.page}
          onTested={() => setTesting(undefined)}
          portion={portion}
          onPortion={followPortion}
          onPortionEnd={endPortion}
        />
      ) : (
        <div
          className={
            showsText(mode) ? "reader-text" : isZoomed ? "reader-stage zoomed" : "reader-stage"
          }
          // The text column holds many pages, and starts again at each page asked for elsewhere.
          key={column ? `column-${jumps}` : !paged || isZoomed ? page.page : "read"}
          // React hands this stage the touches of the sheets its tafsir cards open too, through their portals: a
          // swipe in a note being written must not turn the page and take the note's card, and its draft, away.
          onTouchStart={(e) => {
            const p = e.touches[0];
            if (p && e.currentTarget.contains(e.target as Node))
              touch.current = { x: p.clientX, y: p.clientY };
          }}
          onTouchEnd={(e) => {
            const p = e.changedTouches[0];
            if (!p || e.touches.length || !e.currentTarget.contains(e.target as Node)) return;
            const dx = p.clientX - touch.current.x;
            if (Math.abs(dx) < 55 || Math.abs(dx) < Math.abs(p.clientY - touch.current.y) * 1.4)
              return;
            if (dx < 0 && touch.current.x > innerWidth - 32 && visible) open("index");
            // The turning pages follow the finger themselves (pager.tsx); the vertical ones scroll.
            else if ((!paged && !column) || alone) goTo(first + (dx > 0 ? step : -step));
          }}
        >
          {mode === "tafsir" ? (
            <TafsirPage
              selected={selected}
              studied={studied}
              playing={playing}
              scale={prefs.tafsirScale}
              onScale={(next) => setValue("tafsirScale", next)}
              page={page}
              catalog={catalog}
              tafsir={tafsir}
              library={library}
              onAyah={onAyah}
              onPick={() => open("picker")}
            />
          ) : mode === "text" ? (
            <TextMushaf
              page={page}
              catalog={catalog}
              selected={selected}
              studied={studied}
              playing={playing}
              auto={scrolling}
              voice={voice.mark}
              hideTip={!!voice.bar || !!auto}
              scale={prefs.textScale}
              onScale={(next) => setValue("textScale", next)}
              highlight={library.highlight}
              column={column}
              onScrollTo={scrolledTo}
              {...presses}
            />
          ) : (
            <>
              {alone && (
                <button
                  type="button"
                  tabIndex={-1}
                  aria-label={t("bars")}
                  className="absolute inset-0"
                  onClick={toggle}
                />
              )}
              {vertical ? (
                <Continuous {...mushaf} onScrollTo={scrolledTo} jump={jumps} auto={scrolling} />
              ) : alone || !Pager ? (
                <Mushaf key={page.page} {...mushaf} />
              ) : (
                <>
                  <Pager
                    // One page or two make other views: the pager starts again on the page when the window turns.
                    key={step}
                    {...mushaf}
                    step={step}
                    jump={jumps}
                    onTurn={scrolledTo}
                  />
                  {/* The swipe from the right edge opens the index (the stage's touch handlers): over the pages,
                      which would turn with it, a strip takes that swipe while the bars show. */}
                  {visible && coarse && (
                    <div aria-hidden="true" className="index-edge" onClick={toggle} />
                  )}
                </>
              )}
            </>
          )}
        </div>
      )}
      {voice.dialog}
      {overlay === "tour" && (
        <Tour
          preferences={preferences}
          onClose={() => {
            remember("reader-tour", "1");
            close();
          }}
        />
      )}
      {overlay === "settings" && (
        <SettingsSheet
          catalog={catalog}
          preferences={preferences}
          onClose={close}
          practiceOnly={mode === "practice"}
        />
      )}
      {overlay === "display" && (
        <DisplaySheet
          preferences={preferences}
          scale={mode === "text" ? "textScale" : mode === "tafsir" ? "tafsirScale" : undefined}
          scrolling={auto !== null}
          endScroll={endAuto}
          onClose={close}
        />
      )}
      {overlay === "hifz" && (
        <Hifz
          catalog={catalog}
          onClose={close}
          onRead={(n, key) => {
            if (mode === "practice") apply("reading");
            goTo(n, key);
          }}
          onPortion={(steps, before) => {
            if (!steps.length) return;
            apply("practice");
            // A reload goes back to reading: what was graded is in the record, and the rest begins from the hub.
            remember("reader-session", "");
            followPortion({ steps, index: 0, before, given: {}, finished: false, mode });
          }}
          onRecite={(n) => {
            apply("practice");
            setTesting(n);
            setAsked((value) => value + 1);
            if (n !== page.page) goTo(n);
          }}
        />
      )}
      {overlay === "tajweed-key" && (
        <TajweedKey pages={spread ? [first, first + 1] : [page.page]} onClose={close} />
      )}
      <TwoPages value={spread}>
        {overlay === "index" && <IndexDrawer {...nav} />}
        {overlay === "search" && <SearchSheet {...nav} tafsir={tafsir} />}
        {overlay === "picker" && <TafsirPicker catalog={catalog} tafsir={tafsir} onClose={close} />}
        {study && (
          <StudySheet
            page={study.source}
            catalog={catalog}
            ayah={study.ayah}
            word={study.word}
            book={study.book}
            passage={study.passage}
            library={library}
            tafsir={tafsir}
            choices={studyChoices}
            onChoices={setStudyChoices}
            beside={beside(study.source)}
            onClose={close}
            onWordAudio={() => {
              // The word is heard alone: a recitation still waiting for its player never starts over it.
              request.current++;
              player?.pause();
            }}
            bridge={{
              onShare: (ayah, source) => open({ type: "share", ayah, source, over: study }),
              onStudy: (ayah, source) => open({ type: "study", ayah, source }),
              onListen: mode === "practice" ? undefined : listen,
              // What sets the ayah apart would answer for a reader who recites it from memory.
              onSimilar:
                mode === "practice"
                  ? undefined
                  : (ayah, source) => open({ type: "similar", ayah, source }),
              // The next page may come long after the press. The reader may have closed the panel by then, and be writing
              // a note in another sheet: the word goes nowhere then.
              onMove: (word, ayah, source) =>
                setOverlay((now) => (now === study ? { ...study, word, ayah, source } : now)),
            }}
          />
        )}
        {typeof overlay === "object" && overlay.type === "ayah" && (
          <AyahSheet
            catalog={catalog}
            library={library}
            onClose={close}
            ayah={overlay.ayah}
            beside={beside(overlay.source)}
            onStudy={() => open({ ...overlay, type: "study" })}
            onShare={(ayah) => open({ type: "share", ayah, source: overlay.source })}
            onListen={mode === "practice" ? undefined : listen}
            onSimilar={
              mode === "practice"
                ? undefined
                : () => open({ type: "similar", ayah: overlay.ayah, source: overlay.source })
            }
          />
        )}
        {typeof overlay === "object" && overlay.type === "similar" && (
          <SimilarSheet
            catalog={catalog}
            page={overlay.source}
            start={overlay.ayah.key}
            word={overlay.word?.key}
            beside={beside(overlay.source)}
            onClose={close}
          />
        )}
        {typeof overlay === "object" && overlay.type === "share" && (
          <SharePage
            catalog={catalog}
            ayah={overlay.ayah}
            tafsir={tafsir}
            ornaments={preferences.ornaments}
            onClose={close}
            onBack={() =>
              open(overlay.over ?? { type: "ayah", ayah: overlay.ayah, source: overlay.source })
            }
          />
        )}
      </TwoPages>
      <Notices />
      {offer && (
        <DownloadOffer
          receipt={offer}
          catalog={catalog}
          tafsir={tafsir}
          onClose={() => setOffer(undefined)}
        />
      )}
    </div>
  );
}
