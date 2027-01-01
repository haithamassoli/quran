"use client";

import { Pointer } from "lucide-react";
import {
  type ReactNode,
  useEffect,
  useEffectEvent,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { forgetReturn, hasAccount, type Return, takeReturn } from "@/account/present";
import { useFirstTranslations } from "@/i18n/use-first";
import { type Address, addressPath, ayahPlace, type Place, parseAddress } from "@/lib/address";
import { counted, formatNumber } from "@/lib/format";
import { type Receipt, receiptKey, watchImports } from "./backup/tabs";
import { Bars, BottomToolbar, type ReaderActions } from "./chrome";
import { askAtOnce, modeMenu as modesMenu, sizeMenu } from "./chrome-parts";
import { readData } from "./data";
import { entryOf, pushPlace, replacePlace, turnPlace } from "./entries";
import {
  loadAccount,
  loadBookOfSlug,
  loadMediaSession,
  loadPager,
  loadPlayer,
  loadReminders,
  loadSimilarMarks,
  loadWird,
} from "./features";
import { greeting, NEWS } from "./greeting";
import type { Portion } from "./hifz/portion";
import { loadTurn } from "./lines";
import { useListenMorph } from "./listen-morph";
import { useFollowRecitation } from "./listening/follow";
import type { Player, RecitationState } from "./listening/player";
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
import { type NavigationProps, useLibrary } from "./navigation/library";
import { useNextVisit } from "./next-deployment";
import { Notices, notify } from "./notice";
import { type Code, Coming, forget, forgetLeft, keepWish, useOpening } from "./opening";
import { hintedPage } from "./page-hint";
import { type PageSize, useEnlarges } from "./page-size";
import type { Going } from "./pager";
// Counts the pointers pressed from the start; the sheets that read it load later (pointers.ts).
import "./pointers";
import {
  Alone,
  askForLetters,
  Continuous,
  hasImages,
  leaveAwaited,
  loadAwaited,
  loadedPage,
  loadPage,
  prefetchPage,
  prepareReturn,
  Retry,
} from "./pages";
import {
  AutoScrollBar,
  AyahSheet,
  DisplaySheet,
  DownloadOffer,
  Hifz,
  IndexDrawer,
  Listening,
  MemorizationSheet,
  News,
  Practice,
  ProgressScreen,
  Radio,
  RecitationDock,
  SearchSheet,
  SettingsSheet,
  SharePage,
  SimilarSheet,
  StudySheet,
  SurahInfo,
  TafsirPage,
  TafsirPicker,
  TajweedKey,
  TextMushaf,
  Tour,
  WirdSheet,
} from "./parts";
import { leftPage, rememberPage } from "./place";
import { ahead, preload, savesData } from "./preload";
import { within } from "./prepare";
import { radioTurn } from "./radio/turn";
import { readerRuns } from "./recover";
import {
  type Door,
  forgetDoor,
  hasReminders,
  isDoor,
  remindersOffered,
  takeDoor,
} from "./reminders/present";
import { recall, remember, usePreferences } from "./settings";
import type { Way } from "./settings-sheet";
import { TwoPages } from "./sheet";
import { split, useSplit } from "./split";
import { useSteady } from "./steady";
import { takeQuranOnly, useTafsir } from "./study/choices";
import { loadText, pageText } from "./study/page-text";
import { textSight } from "./study/recited";
import type { Segment, StudyChoices } from "./study/tabs";
import { TipCard, useCoarsePointer, useLearned, useTip } from "./tip";
import { LEAFED_MS, QUICK_MS, readingKey } from "./turns";
import type { Ayah, Catalog, GoTo, Passage, ReaderPage, Word } from "./types";
import { useVoiceFollow } from "./voice-follow";
import { spreadQuery, useWindowShape } from "./window-shape";
import { hasWird, subscribeWird } from "./wird/present";
import "./reader.css";

// From here, although the home page alone passes it to the reader: every route then loads the same code, and a visit to
// any of them has all that the kept home page needs (public/sw.js `codeOf`).
export { SurahIndexLater } from "@/components/surah-index-later";

// The page does not wait for the turning pages, which a reader who chose them draws it with, nor for what the controls
// show at once with a mouse (chrome-parts.ts). Both are asked for as soon as this file runs: on a later visit the browser
// has them, and they are here before the page. While either is missing, a slow connection or a lost one, the reader
// still shows the page, alone, and what runs over it.
const pager = split(loadPager);
const chromeParts = split(askAtOnce);
// The count of «وردي» and its chip, asked for only once the reader has a record of it.
const wirdPart = split(loadWird);
// The words with a line under them, asked for only once a page has them to show.
const similarMarks = split(() => loadSimilarMarks().then((load) => load()));
const turnsPages = () =>
  recall("reader-vertical") === "0" &&
  showsPages(savedMode(parseAddress(location)?.mode ?? recall("reader-mode")));
// How long a page that is ready waits for them at the most, not to be drawn alone first and again in their place.
const PAGER_WAIT_MS = 2000;
// How long the listening screen that the last visit left open may take to come, before the page is shown instead.
const LISTENING_WAIT_MS = 15_000;
/** The code of the modes that are not the mushaf's own. */
const modeParts: Partial<Record<Mode, Code>> = {
  text: TextMushaf,
  tafsir: TafsirPage,
  practice: Practice,
  listening: Listening,
};

/**
 * Whether [mode] draws the page itself. In the text and tafsir modes only a wide window does, beside the text
 * (study/text-page.tsx): in another the page is read without its font, 113 KB. What draws it after all, once the mode or
 * the window has changed, prepares it first (pages.tsx `Slot`).
 */
const drawsPage = (mode: Mode) => !showsText(mode) || matchMedia(spreadQuery).matches;

/** The view the reader chose for themselves, which the next visit opens in too. */
function ownView(): Mode {
  const stored = recall("reader-mode");
  // «نص القرآن» of the tafsir picker is the text mushaf now: a tafsir mode left on it opens as the text mushaf.
  if (stored === "tafsir" && takeQuranOnly()) {
    remember("reader-mode", "text");
    return savedMode("text");
  }
  return savedMode(stored);
}

/** The mode this visit opens in: the one a link asks for, the session left open, or else the view chosen last. */
function opensIn(): Mode {
  const address = parseAddress(location);
  const linked = address !== undefined && !entryOf(window.history.state);
  return (
    address?.mode ??
    reopenedSession(recall("reader-session"), linked) ??
    savedMode(recall("reader-mode"))
  );
}
if (typeof window !== "undefined") {
  if (turnsPages()) pager.ask().catch(() => {});
  chromeParts.ask().catch(() => {});
  // Beside the page's data, not after it.
  const mode = opensIn();
  modeParts[mode]?.ask().catch(() => {});
  if (mode === "listening") loadPlayer().catch(() => {});
}

/** The page [place] starts on and the ayah to select there; no page for an ayah the mushaf does not have. */
async function locate(
  place: Place,
  catalog: Catalog,
): Promise<{ page?: number; key?: number; last?: number }> {
  switch (place.kind) {
    case "page":
      return { page: place.number };
    case "surah":
      return { page: catalog.surahs[place.number - 1]?.page };
    case "juz":
      return { page: catalog.juz[place.number - 1]?.page };
    case "hizb":
      // The catalog has the four quarters of each hizb.
      return { page: catalog.quarters[(place.number - 1) * 4]?.page };
    case "ayahs": {
      const { number, first, last } = place;
      const page =
        hintedPage(addressPath({ place })) ??
        (await readData<{ ayahs: Ayah[] }>(`search?q=${number}:${first}`)).ayahs[0]?.page;
      return page
        ? {
            page,
            key: number * 1000 + first,
            last: last > first ? number * 1000 + last : undefined,
          }
        : {};
    }
  }
}

interface Start {
  catalog: Catalog;
  page: ReaderPage;
  selected?: number;
  /** The last ayah of the range a link names, from `selected`. */
  last?: number;
  /** Memorization or listening, left open by the last visit or asked for by a link. */
  reopen?: SessionMode;
  /** The mode it opens in came with a link, and is not the one the last visit left. */
  lent: boolean;
  /** What the address asks for beside its place. */
  address?: Address;
  /** The address is a link that was opened, not the reader's own that was reloaded. */
  linked: boolean;
  /** The web's number of the tafsir a link names. */
  book?: number;
  /** The page opens on the section of the account: a sign-in came back, or a link leads there. */
  back?: Return;
  /** A notification opened the page. */
  door?: Door;
}
async function start(surah?: number): Promise<Start | null> {
  // First, and before anything is waited for: a token leaves the address at once.
  const back = takeReturn();
  const door = takeDoor();
  const turning = turnsPages() ? pager.ask() : undefined;
  turning?.catch(() => {});
  const catalog = await readData<Catalog | null>("catalog");
  if (!catalog) return null;
  // Read from the browser rather than given by the page: the offline shell is the home page at every address.
  const entry = entryOf(window.history.state);
  const left = leftPage();
  const address = parseAddress(location);
  const place = address?.place ?? (surah && ({ kind: "surah", number: surah } as const));
  const slug = address?.tafsir;
  const [found, book] = await Promise.all([
    place
      ? locate(place, catalog)
      : // Back on the home page's address, from a page that was reloaded meanwhile: the page it was left on.
        { page: entry?.page ?? left, key: entry?.key },
    // A link whose tafsir is not known here, or cannot be looked up, still opens its place.
    slug
      ? loadBookOfSlug()
          .then((find) => find(slug))
          .catch(() => undefined)
      : undefined,
  ]);
  const number = found.page;
  const mode = opensIn();
  // The listening screen shows the text of the page alone, and the page only once the reader leaves it.
  const listens = mode === "listening";
  const load = mode === "practice" ? loadTurn : drawsPage(mode) && !listens ? loadPage : loadText;
  const page = await load(
    number && Number.isInteger(number) && number >= 1 && number <= 604 ? number : 1,
  );
  askForLetters(showsText(mode) || listens ? "Hafs" : "Markers");
  if (listens && drawsPage(savedMode(recall("reader-mode")))) prepareReturn(page.page);
  // The reader writes its page into the address as it turns them: a reload of that address is the same visit going
  // on, not a link.
  const linked = place !== undefined && !entry;
  const session = address?.mode && isSession(address.mode) ? address.mode : undefined;
  const reopen =
    session ?? reopenedSession(recall("reader-session"), linked || address?.mode !== undefined);
  // A link ends the session it did not open: reading on from it and reloading must not bring memorization back.
  if (linked) remember("reader-session", "");
  if (turning && !reopen) await within(turning, PAGER_WAIT_MS).catch(() => {});
  return {
    catalog,
    page,
    selected: found.key,
    last: "last" in found ? found.last : undefined,
    reopen,
    lent: reopen
      ? recall("reader-session") !== reopen
      : address?.mode !== undefined && address.mode !== (recall("reader-mode") || "reading"),
    address,
    linked,
    book,
    back,
    door,
  };
}

/**
 * The mushaf, over the whole window. [children] say in words what the address is about: in place of the mushaf on a
 * site without the pack, with [index] under them, else for who gets the page before the mushaf is open, or never opens
 * it (`.reader-words` in reader.css).
 */
export function Reader({
  surah,
  index,
  children,
}: {
  surah?: number;
  index?: ReactNode;
  children: ReactNode;
}) {
  const t = useFirstTranslations("Reader");
  useEffect(readerRuns, []);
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
        {index}
      </>
    );
  return (
    <>
      {initial ? (
        <Opened initial={initial} />
      ) : (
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
      )}
      {/* In the server's HTML: it is all that a crawler or a browser without scripts gets of the page. Not beside the
          open mushaf, which has its own words: these would stay as the reader turns on, and would read out the ayahs
          hidden while memorizing. */}
      <section className="reader-words" hidden={Boolean(initial)}>
        {children}
      </section>
    </>
  );
}

function Opened({ initial }: { initial: Start }) {
  const opening = greeting({
    path: location.pathname,
    hash: location.hash,
    back: Boolean(initial.back || initial.door),
    reopens: Boolean(initial.reopen),
    toured: recall("reader-tour"),
    news: recall("reader-news"),
  });
  return <Session initial={initial} opening={opening} />;
}

/** The ayah sheet, or the study sheet: the word panel with a [word], the ayah's tafsirs without. */
type AyahOverlay = {
  type: "ayah" | "study";
  ayah: Ayah;
  source: ReaderPage;
  word?: Word;
  /** What the word panel opens on, for a card of a surah that leads to «السورة». */
  segment?: Segment;
  book?: number;
  /** A passage of that [book] to scroll to and flash: a row of «التظليلات» or a search result. */
  passage?: Passage;
  press?: Press;
};

/** A press on the page that opened a sheet, one object for each. */
interface Press {
  /** In the left half of the window. */
  left: boolean;
  /** The page leaves no room at its left: a sheet at that edge stands over a part of it. */
  tight: boolean;
}

/** The narrowest a sheet beside the page is (reader.css `--beside-page`). */
const BESIDE_REM = 26;

/** A press at [x] on the page [n]. */
function pressOn(n: number, x: number): Press {
  const page = document.querySelector(`[data-page="${n}"]`)?.getBoundingClientRect();
  const room = BESIDE_REM * Number.parseFloat(getComputedStyle(document.documentElement).fontSize);
  return { left: x < innerWidth / 2, tight: page !== undefined && page.left < room };
}

/**
 * What opens over the reader. Each sheet's file says what it shows; `tajweed-key` is the palette beside the tajweed
 * mode, `display` the «العرض» button, `share` the share button of the ayah actions. Shared from the word panel's
 * «خيارات الآية», the share sheet opens over the panel, which stays [over] it as it was for the way back. So does
 * Settings under `hifz-plan` and `wird-edit`, the two rows of its «خطتي», and under `progress`, «تقدّمي», which stays
 * in its turn under `wird-progress` and `hifz-progress`, the two that it leads to; and the index under the card of a
 * surah opened from it. `hifz-tests` is «حفظي» on its tests.
 */
type Overlay =
  | "index"
  | "search"
  | "settings"
  | "account"
  | "reminders"
  | "picker"
  | "voice"
  | "tour"
  | "news"
  | "display"
  | "hifz"
  | "hifz-tests"
  | "hifz-plan"
  | "hifz-progress"
  | "wird"
  | "wird-edit"
  | "wird-progress"
  | "progress"
  | "tajweed-key"
  | AyahOverlay
  | { type: "surah"; surah: number; source: ReaderPage; over?: "index" }
  | { type: "similar"; ayah: Ayah; source: ReaderPage; word?: Word; press?: Press }
  | { type: "share"; ayah: Ayah; source: ReaderPage; over?: AyahOverlay; press?: Press };

/** The code behind each of them. The dialog of the voice follow comes with the reader (voice-follow.tsx). */
const sheets: Record<
  Extract<Overlay, string> | Exclude<Overlay, string>["type"],
  Code | undefined
> = {
  index: IndexDrawer,
  search: SearchSheet,
  settings: SettingsSheet,
  account: SettingsSheet,
  reminders: SettingsSheet,
  picker: TafsirPicker,
  voice: undefined,
  tour: Tour,
  news: News,
  display: DisplaySheet,
  hifz: Hifz,
  "hifz-tests": Hifz,
  "hifz-plan": Hifz,
  "hifz-progress": Hifz,
  wird: WirdSheet,
  "wird-edit": WirdSheet,
  "wird-progress": WirdSheet,
  progress: ProgressScreen,
  "tajweed-key": TajweedKey,
  ayah: AyahSheet,
  study: StudySheet,
  surah: SurahInfo,
  similar: SimilarSheet,
  share: SharePage,
};

/** The automatic scroll while it runs; `null` when it does not. */
type Auto = { paused: boolean } | null;

/** Whether the voice is heard, or about to be. */
const sounds = (phase?: RecitationState["phase"]) => phase === "playing" || phase === "loading";

/** The panel of an ayah or a word that stands beside the page and leaves it in use (sheet.tsx `free`). */
const panelBeside = () => document.querySelector("dialog[open][data-free]");

const nothing = () => undefined;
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

function Session({ initial, opening }: { initial: Start; opening?: "tour" | "news" }) {
  const t = useFirstTranslations("Reader");
  const { catalog } = initial;
  const [page, setPage] = useState(initial.page);
  // What failed to open, kept whole for «إعادة المحاولة»: the page, its ayah, and the tafsir a mark asked for.
  const [error, setError] =
    useState<[page: number, key?: number, book?: number, passage?: Passage]>();
  const [selected, mark] = useState(initial.selected);
  // A link may name several ayahs: they are tinted together until anything else is selected.
  const [last, extend] = useState(initial.last);
  const select = (key?: number) => {
    mark(key);
    extend(undefined);
  };
  const [bars, show] = useState(true);
  // The mode came with a link: closing its session leads back to the mode the reader chose, which stays saved.
  const lent = useRef(initial.lent);
  // A take of the memorization owns the keyboard: a turned page would throw it away.
  const [taking, setTaking] = useState(false);
  // The page the map of «حفظي» was asked to recite, until it opens; `asked` starts the mode again on a page it is on.
  const [testing, setTesting] = useState<number>();
  const [asked, setAsked] = useState(0);
  // Today's portion of «حفظي» while it is recited, page after page.
  const [portion, setPortion] = useState<Portion>();
  // Until the reader chooses one, the size that the window and the motion of the pages give (page-size.tsx).
  const [chosenSize, setChosenSize] = useState<PageSize>();
  const [mode, change] = useState<Mode>(() => {
    if (initial.reopen === "practice") return "practice";
    // For this visit alone: the reader's own mode stays the one they chose.
    const asked = initial.address?.mode;
    return asked && asked !== "listening" ? savedMode(asked) : ownView();
  });
  // The view under a session, for the way back: a link may have lent it. Unknown when the visit opened in the session.
  const covered = useRef<Mode>(undefined);
  const [overlay, setOverlay] = useState<Overlay | undefined>(
    initial.back ? "account" : (initial.door ?? opening),
  );
  const { waiting, waitFor, wishFor, whenHere } = useOpening();
  // For what runs once some code is here: the page may have turned since it was asked for.
  const latest = useSteady({ apply, arrived });
  const [auto, setAuto] = useState<Auto>(null);
  const [modeMenu, setModeMenu] = useState(false);
  // What the toolbar opens above itself, the card of the surahs or the tools.
  const [unfolded, setUnfolded] = useState(false);
  // One recitation for the whole reader, made on first use so that its code loads only then. The listening screen
  // and the dock show the same one, and it goes on while either closes.
  const [player, setPlayer] = useState<Player>();
  const making = useRef<Promise<Player>>(undefined);
  /** Drops a recitation that waits for its player. */
  const callOff = useRef(() => {});
  const live = useRef(true);
  useEffect(() => {
    live.current = true;
    return () => {
      live.current = false;
    };
  }, []);
  const [docked, dock] = useState(false);
  // The listening screen was asked for one of its sheets, by the search of Settings.
  const [choosing, setChoosing] = useState<"reciter" | "speed">();
  /** «الإذاعة» stands over the listening screen. */
  const [tuned, tune] = useState(false);
  const morph = useListenMorph();
  // Whether the bars can be drawn whole.
  const drawsBars = useSplit(chromeParts);
  useEffect(() => {
    void preload();
  }, []);
  // The listening screen the last visit left open needs the player first: until it is made, a loading line stands in
  // for the mushaf, which would otherwise flash between the two.
  const [reopening, setReopening] = useState(initial.reopen === "listening");
  const recitation = useSyncExternalStore(
    player?.subscribe ?? noSubscription,
    player?.snapshot ?? nothing,
    nothing,
  );
  // The page that was open when the memorization began, until another one is turned to: no page that comes later may
  // show its words first, not even this one again.
  const [entered, enter] = useState<number>();
  const preferences = usePreferences();
  const { prefs, setValue } = preferences;
  const shape = useWindowShape();
  const paged = showsPages(mode);
  const vertical = prefs.vertical || auto !== null;
  // Beside rails alone: in a compact window the page has the whole width already.
  const sizable = shape.rails && paged;
  const [gains, sizes] = useEnlarges(sizable);
  const enlarged =
    sizable && gains && (chosenSize ?? (shape.low ? "enlarged" : undefined)) === "enlarged";
  const isZoomed = enlarged && !vertical;
  // The text mushaf keeps the direction chosen while it scrolls by itself: it goes on from page to page in both.
  const column = mode === "text" && prefs.vertical;
  // The modes whose bars leave the page to the reader; the tafsir keeps them.
  const hides = paged || mode === "text";
  const turns = paged && !vertical && !isZoomed;
  const Pager = useSplit(pager, turns);
  // One page on the stage by itself: enlarged, or until the turning pages have come. The reader turns it then.
  const alone = isZoomed || (turns && !Pager);
  const faces = shape.spread && turns && chosenSize !== "whole";
  const spread = faces && !alone;
  const step = spread ? 2 : 1;
  const firstPage = (n: number) => n - ((n - 1) % step);
  const first = firstPage(page.page);
  // Never on the pages of the memorization, which this does not reach (practice/index.tsx).
  const marking = prefs.similarMarks && (paged || mode === "text");
  const similar = useSplit(similarMarks, marking);
  // Among what the reader memorized; none for one who memorized nothing, whose lines are of the whole Quran.
  const known = marking ? similar : undefined;
  const memorizedMarks = useSyncExternalStore(
    known?.subscribe ?? noSubscription,
    known?.memorized ?? nothing,
    nothing,
  );
  const library = useLibrary(page.page);
  const keepsWird = useSyncExternalStore(subscribeWird, hasWird, () => false);
  const Wird = useSplit(wirdPart, keepsWird);
  const tafsir = useTafsir(catalog, mode === "tafsir" ? initial.book : undefined);
  // Only a reader with an account pays for the sync, once the page is there. Without its code it waits for the next visit.
  const { back } = initial;
  useEffect(() => {
    forgetReturn();
    if (back || hasAccount())
      loadAccount().then(
        ({ startAccount }) => startAccount(back),
        () => {},
      );
  }, [back]);
  // The reminders are planned anew at each visit, or they would end.
  useEffect(() => {
    forgetDoor();
    if (hasReminders())
      loadReminders().then(
        (keepReminders) => keepReminders(),
        () => {},
      );
  }, []);
  // A notification pressed while the reader is open (public/sw.js), Settings on another section among it.
  const [knocks, setKnocks] = useState(0);
  const openDoor = useEffectEvent((door: Door) => {
    setKnocks(knocks + 1);
    open(door);
  });
  // From a hub that may have Settings under it, on whatever section led there.
  const openReminders = () => {
    setKnocks(knocks + 1);
    open("reminders");
  };
  useEffect(() => {
    const told = ({ data }: MessageEvent) => {
      if (isDoor(data?.door)) openDoor(data.door);
    };
    navigator.serviceWorker?.addEventListener("message", told);
    return () => navigator.serviceWorker?.removeEventListener("message", told);
  }, []);
  const [offer, setOffer] = useState<Receipt & { message: string }>();
  const backup = useFirstTranslations("Backup");
  useEffect(() => {
    try {
      const raw = sessionStorage.getItem(receiptKey);
      if (!raw) return;
      sessionStorage.removeItem(receiptKey);
      const receipt: Receipt = JSON.parse(raw);
      const success = backup(receipt.undo ? "undone" : "success");
      const message = receipt.skipped
        ? `${success} ${backup("skipped", counted(receipt.skipped))}`
        : success;
      // A modal download offer would hide a notice beneath it.
      if (receipt.books.length || receipt.reciters.length) setOffer({ ...receipt, message });
      else notify(message);
    } catch {
      // Storage can be disabled independently of the reader.
    }
  }, [backup]);
  // The word panel's tabs outlive the panel: the next one opens on the tabs chosen in this one (study/tabs.ts).
  const [studyChoices, setStudyChoices] = useState<StudyChoices>({ tabs: {} });
  const pending = useRef<Parameters<GoTo>>([page.page]);
  // What the address names: the place of the link that was opened, until the reader turns the page.
  const place = useRef<Place | undefined>(initial.address?.place);
  // A portion of «حفظي» is not written into the address: what was graded is in the record, and a reload goes back to
  // reading.
  const reciting = useRef(false);
  // The place [pending] goes back to when the page on its way is called off.
  const stood = useRef(pending.current);
  // What the latest request came from, while its page is loading, whether the reader asked for that very place
  // (openPage), and where the pages came to rest in the meantime.
  const coming = useRef<{ how: "jump" | "follow" | "scroll"; asked: boolean; passed?: number }>(
    undefined,
  );
  // How many pages the reader has asked for or scrolled to: a place still being looked up gives way to a later one, not
  // to a page the voice turned to.
  const choices = useRef(0);
  // The requests that are over, their page here or not: whose the page is now is asked again (listening/follow.ts).
  const [settled, settle] = useState(0);
  // The jumps that arrived, which the continuous view follows even to the page the reader already has.
  const [jumps, setJumps] = useState(0);
  // The page the reader asked for while it is on its way, or that they turned to in the turning pages.
  const [going, setGoing] = useState<Going>();
  // The one asked for. The turning pages go to it at once (pager.tsx) and show its number there. The others keep the page
  // they have, to read and press, until it comes: the number of the one on its way stands over it ([away]).
  const asks = going && !going.turned ? going : undefined;
  const heading = turns ? asks : undefined;
  // One that did not come has its slide in the turning pages, and nothing elsewhere.
  const awaits = going?.failed && !turns ? undefined : going;
  const away = turns && Pager ? undefined : awaits?.page;
  const slides = useRef<() => number>(null);
  const lastTurn = useRef(Number.NEGATIVE_INFINITY);
  const touch = useRef({ x: 0, y: 0 });
  // Where the last press was, from the left edge of the window.
  const pressedAt = useRef(0);
  const visible = !hides || bars;
  const voice = useVoiceFollow({
    catalog,
    page,
    facing: spread ? (page.page === first ? first + 1 : first) : undefined,
    onStart: () => {
      callOff.current();
      forget();
      player?.pause();
      radioTurn.end();
      setAuto(null);
      select(undefined);
    },
    onTurn: (n, signal) => void openPage(n, undefined, "follow", signal),
    intro: overlay === "voice",
    openIntro: () => open("voice"),
    close: () => close(),
  });
  const playing =
    docked && recitation && !voice.bar ? recitation.surah * 1000 + recitation.ayah : undefined;
  const repeat = playing === undefined ? undefined : recitation?.repeat;
  const repeating = {
    repeatFrom: repeat && repeat.fromSurah * 1000 + repeat.fromAyah,
    repeatTo: repeat && repeat.toSurah * 1000 + repeat.toAyah,
  };
  // The page turns with the recited ayah in the mushaf, and the text mushaf scrolls to it; the tafsir only marks it.
  const following = useFollowRecitation({
    recitation,
    docked,
    page: page.page,
    shown: (n) => firstPage(n) === first,
    follow: (paged || mode === "text") && !voice.bar && !auto,
    text: mode === "text" ? textSight : undefined,
    view: `${mode}:${step}:${column}`,
    // The voice turns the page behind whatever is open: a note being written keeps its draft.
    settled,
    going: () => coming.current !== undefined && coming.current.how !== "follow",
    stay: () => {
      if (coming.current) backToStood();
    },
    goTo: (n, signal, asked) => openPage(n, undefined, asked ? "return" : "follow", signal),
  });
  const toggle = () => {
    select(undefined);
    // A tap before the bars have come asks for them: it must not hide them before they were ever seen.
    show((value) => !drawsBars || !value);
  };
  // Whatever opens over the page pauses the automatic scroll; it never resumes on its own.
  const open = (next: Overlay) => {
    setAuto((current) => current && { paused: true });
    const sheet =
      next === "settings" && mode === "practice"
        ? MemorizationSheet
        : sheets[typeof next === "string" ? next : next.type];
    whenHere(
      sheet,
      () => setOverlay(next),
      typeof next === "object" ? next.source.page : undefined,
    );
  };
  const close = () => {
    forget();
    setOverlay(undefined);
  };
  // A panel beside the page fades out while the page is in use: what was asked for meanwhile opens after it.
  const closePanel = () => {
    if (document.querySelector("dialog[data-free][data-leaving]")) setOverlay(undefined);
    else close();
  };
  // The tour has shown a new reader what the news would tell.
  const endTour = () => {
    remember("reader-tour", "1");
    remember("reader-news", NEWS);
  };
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
    if (!sounds(phase)) return;
    radioTurn.end();
    stopFollowing();
  }, [phase]);
  // «الإذاعة» takes them over with the speaker, from wherever it is played, until the recitation is heard again.
  const radio = useSyncExternalStore(radioTurn.subscribe, radioTurn.current, () => undefined);
  // Nothing on another page of the site could stop it.
  useEffect(() => radioTurn.end, []);
  const letGo = useEffectEvent(() => {
    callOff.current();
    player?.pause();
    voice.end();
  });
  useEffect(() => {
    if (!radio) return;
    letGo();
    return radio.connect();
  }, [radio]);
  useEffect(() => (engaged && !radio ? player?.connect() : undefined), [player, engaged, radio]);
  const titles = useFirstTranslations("Surah");
  // The system's media controls show the surah's artwork for a recitation docked in the mushaf too.
  useEffect(() => {
    if (!player || !engaged || radio) return;
    let leave: (() => void) | undefined;
    let gone = false;
    void loadMediaSession().then((connect) => {
      if (!gone) leave = connect(player, catalog, (name) => titles("name", { name }));
    });
    return () => {
      gone = true;
      leave?.();
    };
  }, [player, catalog, engaged, radio, titles]);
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
  /** The player, made once the code of [parts] is here too, which show it. */
  const playerFor = (...parts: Code[]) =>
    Promise.all([...parts.map((part) => part.ask()), loadPlayer()]).then(() => makePlayer());
  // With the dock, in which the recitation goes on once the screen closes: it never plays without its pause.
  const listeningScreen: Code = {
    current: () => player && Listening.current() && RecitationDock.current(),
    ask: () => playerFor(Listening, RecitationDock).then(() => {}),
  };
  // biome-ignore lint/correctness/useExhaustiveDependencies: once, on the first render; a later one must not open the listening screen again.
  useEffect(() => {
    if (!reopening) return;
    // Nothing else can ask for the player behind the loading line, so no later request voids this one. A player that
    // does not load (offline, a new deployment), or not in time, leaves the reader in its view.
    within(playerFor(Listening, RecitationDock), LISTENING_WAIT_MS)
      .then(
        (made) => {
          if (!live.current) return;
          const first = page.ayahs.find(({ key }) => key === selected) ?? page.ayahs[0];
          // A link's recitation waits at its place: only the reader starts the sound.
          if (initial.linked && first)
            made.cue(first.surah, first.ayah, initial.address?.reciter, first.page);
          apply("listening", !lent.current);
          // The numbers of the ayahs on the page to go back to (`prepareReturn`), which would have kept the code back.
          if (drawsPage(mode)) document.fonts.load("1em Markers").catch(() => {});
        },
        () => {},
      )
      .finally(() => {
        if (live.current) setReopening(false);
      });
  }, []);
  /**
   * Recites from [ayah], the first of the page by default, in the dock at the foot of the page. A later action that
   * takes the player, a change of mode or leaving the reader voids it while the player and the dock are on their way:
   * a recitation never starts behind the memorization or after the reader is gone, nor plays without its pause.
   */
  function listen(ayah: Pick<Ayah, "surah" | "ayah" | "page"> | undefined = page.ayahs[0]) {
    close();
    if (!ayah) return;
    // The voice is on the page there is, not on one that did not come.
    if (going?.failed) backToStood();
    voice.end();
    // The recitation takes the automatic scroll's place at the foot of the page (native ReaderPanels.listen): left
    // running, the scroll would hide the dock and go on turning pages.
    if (auto) endAuto();
    callOff.current();
    callOff.current = waitFor(playerFor(RecitationDock), (made) => {
      following.start();
      made.playFrom(ayah.surah, ayah.ayah, ayah.page);
      morph(true, () => dock(true));
    });
  }
  /** [keep] opens the next visit in this mode too, unless a link asked for it. */
  function apply(value: Mode, keep = true) {
    callOff.current();
    if (value !== "practice") reciting.current = false;
    // Memorization ends the recitation, its timer included, and the radio.
    if (value === "practice") {
      player?.end();
      radioTurn.end();
      dock(false);
    }
    if (isSession(value) || value === "tafsir") voice.end();
    if (isSession(value) && !isSession(mode)) covered.current = mode;
    change(value);
    setAuto(null);
    setChoosing(undefined);
    tune(false);
    enter(value === "practice" ? page.page : undefined);
    show(true);
    close();
    lent.current = !keep;
    if (keep) {
      if (modes[value].saved) remember("reader-mode", value);
      remember("reader-session", isSession(value) ? value : "");
    }
    write("replace", value);
  }
  /**
   * Writes where the reader is into the address, so that it can be copied, reloaded and returned to: the place a link
   * opened, else the page or the ayah that was asked for, and the mode when it is not plain reading. A `push` leaves
   * the place before it to the browser's Back, and a `turn` may be one of many (entries.ts). A page still on its way to
   * the voice is not where they are: it may not come.
   */
  function write(how: "push" | "replace" | "turn", value = mode) {
    const [n, key] = (coming.current?.how === "follow" ? stood : pending).current;
    const saved = recall("reader-mode");
    // Plain reading is what an address without a mode opens, but for someone who reads otherwise.
    const plain = value === "reading" && (!saved || saved === "reading");
    const path = addressPath({
      place: place.current ?? (key ? ayahPlace(key) : { kind: "page", number: n }),
      mode: plain || reciting.current ? undefined : value,
    });
    if (how === "push") pushPlace(path, n, key, { page: page.page, key: selected });
    else if (how === "turn") turnPlace(path, n, key);
    else replacePlace(path, n, key);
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
    apply(portion.mode, !portion.lent);
    open("hifz");
  }
  /** Goes to the mode [value] once its code is here, and with the player for the listening screen; [keep] as in [apply]. */
  function choose(value: Mode, keep = true) {
    // The mode it is in, chosen while another is on its way: to stay.
    if (value === mode) return forget();
    // The later action wins: a recitation still waiting for its player does not start in the meantime.
    callOff.current();
    whenHere(value === "listening" ? listeningScreen : modeParts[value], () =>
      latest.apply(value, keep),
    );
  }
  /** Where Settings leads outside itself. */
  function leaveSettings(way: Way) {
    if (way === "WIRD") open("wird-edit");
    else if (way === "HIFZ_PLAN") open("hifz-plan");
    else if (way === "PROGRESS") open("progress");
    else if (way === "TESTS") open("hifz-tests");
    else if (way === "TAFSIRS") open("picker");
    else {
      callOff.current();
      whenHere(listeningScreen, () => {
        latest.apply("listening");
        setChoosing(way === "SPEED" ? "speed" : "reciter");
      });
    }
  }
  function leaveListening() {
    if (sounds(player?.snapshot().phase)) dock(true);
    leaveSession();
  }
  /**
   * Out of memorization or listening, to the view it covered, or after a reload the reader's own. What they chose stays
   * saved where another shows instead: a view that needs the connection while there is none, or one that a link lent.
   */
  function leaveSession() {
    const view = covered.current ? savedMode(covered.current) : ownView();
    apply(view, view === (recall("reader-mode") || "reading"));
    remember("reader-session", "");
  }
  /** «حجم الصفحة»: facing pages turn, so they take «أفقية» with them; the other two keep the motion. */
  function resize(size: PageSize) {
    if (size === "facing") {
      if (auto) endAuto();
      if (prefs.vertical) preferences.toggle("vertical");
    }
    // The whole page is what «عمودية» shows by itself, but on a phone on its side; «أفقية» chosen later then has its
    // two.
    const own = size === "facing" || (size === "whole" && vertical && !shape.low);
    setChosenSize(own ? undefined : size);
  }
  /**
   * Shows page [n]. Only the latest request may finish: two searches can address different ayahs on the same page.
   * A turn the reader asks for (`jump`) closes what is open and selects [key]; one the recitation makes in the
   * background (`follow`) leaves the sheets, their drafts and the selection as they are, and a page that fails to load
   * leaves the reader where it is, the dock offering the way back. The continuous view reports the page its scroll
   * settled on (`scroll`): that page failing is the view's own to show and retry (pages.tsx `Slot`), where the reader
   * may already have scrolled on, so it never takes the whole reader over. Resolves false when this request failed.
   * A `visit` is a jump to a place chosen from a list or a search, which Back returns from, and a `return` a turn of the
   * recitation's that the reader asked for. What the reader asked for keeps the page from the moment they ask: neither
   * the recitation nor a scroll replaces it before it has arrived or failed.
   */
  function openPage(
    n: number,
    key: number | undefined,
    by: "visit" | "jump" | "return" | "follow" | "scroll",
    signal?: AbortSignal,
  ): Promise<boolean> {
    const how = by === "visit" ? "jump" : by === "return" ? "follow" : by;
    const asked = by !== "follow" && by !== "scroll";
    if (n < 1 || n > 604) return Promise.resolve(true);
    // Neither the voice nor a scroll takes the place of one the reader asked for.
    if (coming.current?.asked && !asked) return Promise.resolve(true);
    if (how !== "follow" || asked) choices.current++;
    // Where the pages stand if the way back does not come, also when it is asked for again; a jump leaves it.
    const before = by === "return" ? coming.current : undefined;
    const passed = before?.how === "scroll" ? pending.current[0] : before?.passed;
    // From here on, and not once the page is in: the voice may reach another page first.
    if (how !== "follow") following.leave(how);
    const target: Parameters<GoTo> = [n, key];
    pending.current = target;
    // A turn abandoned while its page loads (the scroll or the voice ended) hands the keys back the page they were
    // on, or the next arrow would skip the page that never came. The voice also aborts a turn that already arrived,
    // at its next word: that page stays.
    let loading = true;
    signal?.addEventListener(
      "abort",
      () => {
        if (loading && pending.current === target) backToStood();
      },
      { once: true },
    );
    coming.current = { how, asked, passed };
    const inColumn = column;
    if (how !== "follow") setError(undefined);
    // A scroll reports its page once it has settled, by which time a sheet may have been opened on purpose. A page
    // turned beside a panel leaves the panel, as a scroll does.
    if (how === "jump") {
      if (key === undefined && by === "jump" && panelBeside()) forget();
      else close();
    }
    // The scrolling views show the page they scrolled to themselves.
    const turned = how === "jump" || (how === "scroll" && turns);
    setGoing(turned ? { page: n, turned: how === "scroll" } : undefined);
    const now = performance.now();
    const leafs = turned && now - lastTurn.current < QUICK_MS;
    if (turned) lastTurn.current = now;
    const load = () =>
      mode === "practice"
        ? loadTurn(n, () => pending.current === target)
        : (drawsPage(mode) ? loadAwaited : loadText)(n);
    // Of the pages a reader leafs past only the one they stop on is loaded: it would come after all the others. Its
    // number shows meanwhile.
    const practises = mode === "practice";
    const known = drawsPage(mode) && !practises ? loadedPage(n) : pageText(n);
    const passes = leafs && !(known && (!practises || hasImages(known)));
    if (passes) leaveAwaited();
    const loaded = passes
      ? new Promise((resolve) => setTimeout(resolve, LEAFED_MS)).then(() =>
          pending.current === target ? load() : Promise.reject(new Error("Turned past")),
        )
      : load();
    return loaded.then(
      (next) => {
        loading = false;
        if (signal?.aborted || pending.current !== target) return true;
        latest.arrived(next, target, by, inColumn);
        return true;
      },
      () => {
        loading = false;
        // A later request replaced this one: its own outcome is what counts.
        if (signal?.aborted || pending.current !== target) return true;
        const slid = how === "scroll" && turns;
        // The slides have left it for another page, which they report once they rest.
        const left = how === "jump" && turns && (slides.current?.() ?? n) !== n;
        if (how === "follow") backToStood();
        else {
          coming.current = undefined;
          // The turning pages alone are at it: the other views go on from the page there is.
          if (slid || left) pending.current = stood.current;
          else stood.current = target;
          settle((value) => value + 1);
        }
        setGoing(slid ? { page: n, turned: true, failed: true } : undefined);
        if (how === "jump" && !left) setError(target);
        return false;
      },
    );
  }
  /**
   * The page of the latest request ([openPage]) is here. The reader may have chosen another mode or direction since: it
   * opens in the one of now. [inColumn] says whether the text column was there when it was asked for.
   */
  function arrived(
    next: ReaderPage,
    target: Parameters<GoTo>,
    by: Parameters<typeof openPage>[2],
    inColumn: boolean,
  ) {
    const [n, key] = target;
    coming.current = undefined;
    stood.current = target;
    settle((value) => value + 1);
    place.current = undefined;
    write(by === "visit" && (n !== page.page || key !== selected) ? "push" : "turn");
    nameTab(next);
    setPage(next);
    setGoing(undefined);
    enter(undefined);
    // Turned by the voice, or to a page asked for before what waits to open now.
    if (by !== "scroll") keepWish(n);
    // The text column stays where it is while a voice goes on in it (it keeps what is recited in view itself) and for
    // the page it scrolled to, and starts again at a page it does not hold or that other pages had scrolled to.
    const background = by === "follow" || by === "return";
    const held = document.querySelector(`.text-column [data-page="${n}"]`);
    const stays = background ? held : inColumn;
    if (by === "visit" || by === "jump" || (column && !stays)) setJumps((value) => value + 1);
    if (background) return;
    select(key);
    if (key) show(false);
  }
  /** The page on its way is not wanted any more: the keys and the address go on from where the reader is. */
  function backToStood() {
    // Where the reader scrolled the column in the meantime, and the pages stand.
    const rested = coming.current?.passed;
    // The turning pages are at it already.
    if (going && turns) setJumps((value) => value + 1);
    setGoing(undefined);
    pending.current = stood.current;
    coming.current = undefined;
    settle((value) => value + 1);
    if (rested) void openPage(rested, undefined, "scroll");
  }
  const goTo: GoTo = (n, key) => void openPage(n, key, "jump");
  const visit: GoTo = (n, key) => void openPage(n, key, "visit");
  /** Turns on, or back, from where the reader has turned to already, which need not be here yet. */
  const turnPage = (by: 1 | -1) => {
    // The turning pages may be on their way to one that they have not reported. One that the voice is turning to is not
    // one the reader has turned to.
    const from = coming.current?.how === "follow" ? stood : pending;
    goTo(firstPage(slides.current?.() ?? from.current[0]) + by * step);
  };
  // A mark on a tafsir, from the index, or a passage the search found: the page turns to its ayah, so that closing the
  // tafsir finds the reader there, and the study sheet opens on that tafsir once the page is in. By then the reader may
  // be writing a note in another sheet, which stays: also while an older catalog has the page looked up (page-of.ts).
  const openTafsir: NavigationProps["openTafsir"] = (n, key, book, passage) => {
    if (typeof n !== "number") {
      const found = Promise.resolve(n).then((page) => page ?? Promise.reject(new Error("No page")));
      wishFor(found, (page) => openTafsir(page, key, book, passage));
      return;
    }
    const turned = openPage(n, key, "visit").then((opened) => {
      // A failure is the latest request's own (openPage): its retry opens the tafsir too, not the page alone.
      if (!opened) setError([n, key, book, passage]);
      const here = pending.current[0] === n && pending.current[1] === key;
      return opened && here ? loadText(n) : undefined;
    });
    wishFor(turned, (source) => {
      const ayah = source?.ayahs.find((item) => item.key === key);
      if (source && ayah) open({ type: "study", ayah, source, book, passage });
    });
  };
  // Back and Forward, and a place typed over the address of the open page, which may have to be looked up: that too is
  // dropped by what the reader opens meanwhile.
  const returnTo = useEffectEvent((state: unknown) => {
    const go = (found?: { page?: number; key?: number }, asked?: Mode) => {
      if (!found?.page) return;
      if (mode === "listening") leaveListening();
      const turned = openPage(found.page, found.key, "jump");
      if (asked)
        wishFor(turned, (opened) => {
          if (opened) choose(asked, false);
        });
    };
    const entry = entryOf(state);
    if (entry) return go(entry);
    const address = parseAddress(location);
    if (!address) return;
    const token = choices.current;
    const lookup = locate(address.place, catalog).catch(() => undefined);
    wishFor(lookup, (found) => {
      if (token === choices.current) go(found, address.mode);
    });
  });
  useEffect(() => {
    const listener = (event: PopStateEvent) => void returnTo(event.state);
    window.addEventListener("popstate", listener);
    return () => window.removeEventListener("popstate", listener);
  }, []);
  const nameTab = (of: ReaderPage) => {
    document.title = `${t("page", { page: formatNumber(of.page) })} · ${of.surahs.map((id) => catalog.surahs[id - 1]?.name).join("، ")}`;
  };
  // The service worker may answer any place with the home page (public/sw.js), whose title is no place's.
  // biome-ignore lint/correctness/useExhaustiveDependencies: once, for the page the reader was opened on.
  useEffect(() => {
    if (initial.address && !hintedPage(location.pathname)) nameTab(page);
  }, []);
  // What a link asks for beside its place and its mode: a word's panel, or an ayah's tafsir.
  // biome-ignore lint/correctness/useExhaustiveDependencies: once, for the link the reader was opened with.
  useEffect(() => {
    const { address, linked, book } = initial;
    if (!address || !linked) return;
    // The forms of older versions become today's, so that what is copied from here on is one form.
    if (location.hash && !reopening) write("replace");
    const ayah = page.ayahs.find(({ key }) => key === initial.selected);
    if (!ayah || isSession(mode) || reopening) return;
    const word =
      address.word &&
      page.words.find((item) => item.key === ayah.key * 1000 + (address.word as number));
    if (word || (book !== undefined && mode !== "tafsir"))
      open({ type: "study", ayah, source: page, word: word || undefined, book });
  }, []);
  // A page asked for elsewhere and still loading (the slider, the index, a key) wins over the place a fling settles
  // on: the scroller goes to that page once it arrives.
  const scrolledTo = (n: number) => {
    // Back on the page the reader has, only a page scrolled to before and still on its way is to be called off.
    if (coming.current?.asked && !heading) {
      coming.current.passed = n === page.page ? undefined : n;
      return;
    }
    if (heading) {
      if (heading.page === n) return;
      // The turning pages were at the page asked for, and the reader turned on before it came.
      coming.current = undefined;
      pending.current = stood.current;
      setGoing(undefined);
      settle((value) => value + 1);
    }
    if (n === page.page && coming.current?.how !== "scroll") {
      // Back from a page that did not come.
      if (going?.failed) setGoing(undefined);
      return;
    }
    // The page beside it came first.
    if (coming.current?.how === "scroll" && pending.current[0] === n) return;
    // The other views say so while they scroll; the turning pages only here, at rest.
    forgetLeft();
    void openPage(n, undefined, "scroll");
  };
  useEffect(() => {
    const timer = setTimeout(() => rememberPage(page.page), 500);
    return () => clearTimeout(timer);
  }, [page.page]);
  // On a touch screen the bars leave the page to the reader soon after it opens. A sheet, the menu of the modes or what
  // the toolbar holds that closes leaves them be: the reader closed it to reach for another button, which the page would
  // otherwise take for a tap on itself. So does one that is still on its way, which the menu hangs on. The memorization's
  // controls leave when the reader goes on recalling, not by themselves.
  const practicing = mode === "practice";
  const opened = Boolean(overlay) || modeMenu || unfolded || waiting > 0;
  const sounding = docked || radio !== undefined;
  useNextVisit(
    !opened && !reopening && !error && !isSession(mode) && !sounding && !auto && !voice.bar,
  );
  const wasOpened = useRef(false);
  useEffect(() => {
    const closed = wasOpened.current && !opened;
    wasOpened.current = opened;
    if (
      !drawsBars ||
      opened ||
      closed ||
      !hides ||
      practicing ||
      auto ||
      !matchMedia("(pointer:coarse)").matches
    )
      return;
    const timer = setTimeout(() => show(false), 1200);
    return () => clearTimeout(timer);
  }, [drawsBars, opened, hides, practicing, auto]);
  useEffect(() => {
    const listener = (e: KeyboardEvent) => {
      // Beside a panel the keys are the page's while the focus is not in the panel.
      const panel = panelBeside();
      if (
        e.defaultPrevented ||
        (overlay && !panel) ||
        taking ||
        document.querySelector('[role="menu"],dialog[open]:not([data-free])') ||
        (panel && (e.key === "Escape" || panel.contains(e.target as Node))) ||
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
        else if (mode === "practice") leaveSession();
        else show(true);
      }
      if (mode === "listening" || auto || portion) return;
      const turn = readingKey(e);
      const across = e.key === "ArrowLeft" || e.key === "ArrowRight";
      // A button or a link takes Space itself, and a scroller the keys that scroll it.
      const focus = e.target instanceof Element ? e.target : null;
      if (e.key === " " && focus?.closest("button,a,summary,[role=button]")) return;
      if (turn === "next" || turn === "previous") {
        const forward = turn === "next";
        if (((paged && vertical) || column || practicing) && !across) {
          // The vertical pages scroll a window at a time, smoothly, as the browser does in its own scroller; with
          // the focus in it the browser does it already.
          const scroller =
            document.querySelector<HTMLElement>(".text-pane") ??
            document.querySelector<HTMLElement>("[data-continuous],.reader-text,.practice-stage");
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
        if ((isZoomed || !paged) && !across) return;
        e.preventDefault();
        turnPage(forward ? 1 : -1);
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
  // Steady for the page that stands beside the tafsir, as the presses below are for the others.
  const { onAyah } = useSteady({
    onAyah: (ayah: Ayah, source: ReaderPage = page) => {
      const press = pressOn(source.page, pressedAt.current);
      // The tafsirs open beside the page go on to the ayah pressed, in the book chosen there.
      if (sheet?.type === "study" && !sheet.word && panelBeside())
        open({ type: "study", ayah, source, press, book: sheet.book });
      else open({ type: "ayah", ayah, source, press });
    },
  });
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
  // The open sheet, when it is one about an ayah.
  const sheet = typeof overlay === "object" && overlay.type !== "surah" ? overlay : undefined;
  const surahInfo = typeof overlay === "object" && overlay.type === "surah" ? overlay : undefined;
  // The ayah whose sheet is open keeps the tint of a selected one on the page beside it.
  const studied = sheet?.ayah.key;
  // A sheet stands at the left edge, away from the rails that open most of them; of two facing pages, the even one is
  // at the left, and the sheet of an ayah on it goes to the right. So does that of what was pressed in the left half,
  // in a text that has it (study/text-page.tsx) or on a page as wide as the sheet would cover.
  const beside = ({ source, press }: Pick<AyahOverlay, "source" | "press">) =>
    (
      spread
        ? source.page % 2 === 0
        : press?.left && (press.tight || (shape.spread && showsText(mode)))
    )
      ? "right"
      : "left";
  const nav = {
    catalog,
    page,
    library,
    goTo: visit,
    openTafsir,
    onSurah: (surah: number) => open({ type: "surah", surah, source: page, over: "index" }),
    onClose: close,
  };
  /** «السورة» in the word panel, on the first word of the surah that [source] has, or else of the surah. */
  function studySurah(surah: number, source: ReaderPage) {
    const show = (from: ReaderPage) => {
      const word = from.words.find((item) => item.surah === surah);
      const ayah = from.ayahs.find(({ key }) => word && key === Math.floor(word.key / 1000));
      if (word && ayah) open({ type: "study", ayah, word, source: from, segment: "surah" });
      return Boolean(word && ayah);
    };
    const start = catalog.surahs[surah - 1]?.page;
    if (!show(source) && start) wishFor(loadText(start), show);
  }
  // «تقدّمي» stays mounted under the plan it led to, and Settings under it, as under a plan opened from its rows.
  const onProgress =
    overlay === "progress" || overlay === "wird-progress" || overlay === "hifz-progress";
  const onSettings = onProgress || overlay === "hifz-plan" || overlay === "wird-edit";
  // Over memorization Settings has its section alone, unless another one was asked for: all of it then stays, on the
  // way to what it leads to and back, until it closes.
  const [allSettings, setAllSettings] = useState(false);
  const asksSection = overlay === "account" || overlay === "reminders";
  const keepsAll = asksSection || (allSettings && (overlay === "settings" || onSettings));
  if (keepsAll !== allSettings) setAllSettings(keepsAll);
  // The study sheet stays mounted under the share sheet opened from its «خيارات الآية».
  const study = sheet?.type === "study" ? sheet : sheet?.type === "share" ? sheet.over : undefined;
  // The presses of the drawn page and of the text mushaf alike.
  const presses = useSteady({
    onAyah: (ayah: Ayah, source: ReaderPage) => {
      studyTip.dismiss();
      onAyah(ayah, source);
    },
    onWord: (word: Word, ayah: Ayah, source: ReaderPage) => {
      studyTip.dismiss();
      const press = pressOn(source.page, pressedAt.current);
      open({ type: "study", ayah, word, source, press });
    },
    onSimilar: (word: Word, ayah: Ayah, source: ReaderPage) =>
      open({
        type: "similar",
        word,
        ayah,
        source,
        press: pressOn(source.page, pressedAt.current),
      }),
    // While the page scrolls by itself a tap is for the bars, as on any other part of it.
    onSurah: (surah: number, source: ReaderPage, tap: boolean) =>
      tap && auto && !auto.paused ? toggle() : open({ type: "surah", surah, source }),
    onToggle: toggle,
  });
  // The lines under the words `onSimilar` is about. A reader who recites to the microphone is not told what sets the
  // ayah apart.
  const marks =
    marking && !voice.bar
      ? ((prefs.similarEverywhere ? undefined : memorizedMarks) ?? similar?.marks)
      : undefined;
  const mushaf = {
    catalog,
    page,
    topics: prefs.topics,
    selected: studied ?? selected,
    last: studied ? undefined : last,
    playing,
    ...repeating,
    voice: voice.mark,
    tajweed: mode === "tajweed",
    highlight: library.highlight,
    marks,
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
  const studySheet = study && (
    <StudySheet
      page={study.source}
      catalog={catalog}
      ayah={study.ayah}
      word={study.word}
      segment={study.segment}
      book={study.book}
      passage={study.passage}
      library={library}
      tafsir={tafsir}
      choices={studyChoices}
      onChoices={setStudyChoices}
      beside={beside(study)}
      press={study.press}
      // The memorization's page is an exercise, which waits.
      free={mode !== "practice"}
      onClose={closePanel}
      onWordAudio={() => {
        // The word is heard alone: a recitation still waiting for its player never starts over it.
        callOff.current();
        player?.pause();
        radioTurn.end();
      }}
      bridge={{
        onShare: (ayah, source) => open({ type: "share", ayah, source, over: study }),
        onStudy: (ayah, source) => open({ type: "study", ayah, source, press: study.press }),
        onListen: mode === "practice" ? undefined : listen,
        // What sets the ayah apart would answer for a reader who recites it from memory.
        onSimilar:
          mode === "practice"
            ? undefined
            : (ayah, source) => open({ type: "similar", ayah, source, press: study.press }),
        // The next page may come long after the press. The reader may have closed the panel by then, and be writing
        // a note in another sheet: the word goes nowhere then.
        onMove: (word, ayah, source) =>
          setOverlay((now) => (now === study ? { ...study, word, ayah, source } : now)),
      }}
    />
  );
  if (mode === "listening" && tuned) {
    return (
      <>
        <Radio onClose={() => tune(false)} />
        <Notices />
      </>
    );
  }
  if (mode === "listening" && player) {
    return (
      <>
        <Listening
          catalog={catalog}
          page={page}
          player={player}
          choosing={choosing}
          covered={study !== undefined}
          onTafsir={(ayah, source) => open({ type: "study", ayah, source })}
          onRadio={() =>
            whenHere(Radio, () => {
              tune(true);
              // The sheet it opened with is done with, and would be there again on the way back.
              setChoosing(undefined);
            })
          }
          onExit={leaveListening}
        />
        {studySheet}
        <Notices />
      </>
    );
  }
  const pageChoices: PageSize[] = sizable
    ? [
        "whole",
        ...(gains ? (["enlarged"] as const) : []),
        ...(shape.spread ? (["facing"] as const) : []),
      ]
    : [];
  const actions: ReaderActions = {
    index: () => open("index"),
    search: () => open("search"),
    settings: () => open("settings"),
    display: () => open("display"),
    hifz: () => open("hifz"),
    wird: () => open("wird"),
    wirdChip:
      Wird && keepsWird
        ? (rail, instead) => (
            <Wird.WirdChip rail={rail} instead={instead} onOpen={() => open("wird")} />
          )
        : undefined,
    tools: () => ahead([Hifz, WirdSheet]),
    onUnfold: setUnfolded,
    listen: () => listen(),
    voice: (paged || mode === "text") && !voice.bar ? voice.entry : undefined,
    scroll:
      (paged || mode === "text") && !auto
        ? () => {
            // The automatic scroll pauses the recitation, and one asked for while the player still loads never
            // starts (native ReaderPanels): of the two, the later action wins, the pause ended meanwhile too.
            callOff.current();
            player?.pause();
            voice.end();
            whenHere(AutoScrollBar, () => {
              if (sounds(player?.snapshot().phase)) return;
              setAuto({ paused: false });
              show(false);
            });
          }
        : undefined,
    size:
      pageChoices.length > 1
        ? {
            now: faces ? "facing" : enlarged ? "enlarged" : "whole",
            choices: pageChoices,
            choose: resize,
            onAsk: (then) => whenHere(sizeMenu, then),
          }
        : undefined,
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
        // Its screen may be on its way.
        forget();
        player.end();
        morph(false, () => dock(false));
      }}
    />
  ) : null;
  // The recitation has the foot, which the automatic scroll and the voice take from it.
  const dockShown = docked && !auto && !voice.bar;
  // The pages on the screen: one, or two that face each other.
  const inView = spread ? [first, first + 1] : [page.page];
  // What is read, for «وردي». A panel beside the page leaves it in sight: that of an ayah is no reading of its own,
  // and the words and the tafsir of one are read until the reader goes on to another page.
  const onPage = mode === "tafsir" ? "tafsir" : "mushaf";
  const studying =
    sheet?.type === "study" && !(shape.spread && !inView.includes(sheet.source.page));
  const reads = studying
    ? "tafsir"
    : overlay === undefined || (shape.spread && (sheet?.type === "ayah" || sheet?.type === "study"))
      ? onPage
      : null;
  // The controls go on from the page the reader sees, its number alone if it is still on its way.
  const at = awaits?.page ?? error?.[0] ?? page.page;
  const slider = { page: at, catalog, goTo };
  const stacked = Boolean(session) && !shape.rails && visible && mode !== "practice";
  return (
    <div
      className="reader"
      data-rails={shape.rails && mode !== "practice" ? "" : undefined}
      data-docked={dockShown ? "" : undefined}
      data-voice={voice.bar ? "" : undefined}
      // A session's row above the toolbar ([SessionRow]): what must stay clear of the foot keeps more room.
      data-stacked={stacked ? "" : undefined}
      onPointerDownCapture={(e) => {
        pressedAt.current = e.clientX;
      }}
      onKeyDownCapture={(e) => {
        pressedAt.current = (e.target as Element).getBoundingClientRect().left;
      }}
    >
      <h1 className="sr-only">
        {t("title")} · {t("page", { page: formatNumber(page.page) })}
      </h1>
      {/* The bars and the tip come before the page, whose every word is a stop of its own: Tab reaches them first.
          They float over it all the same (reader.css). */}
      {mode !== "practice" && (
        <>
          {drawsBars && (
            <Bars
              {...slider}
              rails={shape.rails}
              low={shape.low}
              visible={visible}
              previous={firstPage(at) - step}
              next={firstPage(at) + step}
              onTurn={auto ? undefined : turnPage}
              actions={actions}
              mode={{
                mode,
                tafsirTitle: tafsir.title,
                onChoose: choose,
                onTajweedKey: () => open("tajweed-key"),
                onPickTafsir: () => open("picker"),
                onAsk: (then) => whenHere(modesMenu, then),
                onMenu: (menu) => {
                  setModeMenu(menu);
                  if (!menu) return;
                  if (!drawsPage(mode) && !savesData()) prefetchPage(page.page);
                  ahead([TafsirPage, TextMushaf, Listening, RecitationDock, Practice]);
                },
              }}
            />
          )}
          {session && <SessionRow raised={stacked}>{session}</SessionRow>}
          {drawsBars && !shape.rails && (
            <BottomToolbar {...slider} visible={visible} actions={actions} docked={dockShown} />
          )}
        </>
      )}
      <TipCard
        state={studyTip.state}
        onClose={studyTip.dismiss}
        icon={<Pointer aria-hidden="true" className="size-7" />}
      >
        {t(coarse === false ? "tipStudyMouse" : "tipStudy")}
      </TipCard>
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
          at={at}
          onTurn={turnPage}
          onExit={leaveSession}
          onIndex={() => open("index")}
          onSettings={() => open("settings")}
          onHifz={() => open("hifz")}
          onTests={() => open("hifz-tests")}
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
            else if ((!paged && !column) || alone) turnPage(dx > 0 ? 1 : -1);
          }}
        >
          {mode === "tafsir" ? (
            <TafsirPage
              selected={selected}
              last={last}
              studied={studied}
              playing={playing}
              {...repeating}
              scale={prefs.tafsirScale}
              onScale={(next) => setValue("tafsirScale", next)}
              page={page}
              catalog={catalog}
              tafsir={tafsir}
              library={library}
              onAyah={onAyah}
              onSurah={presses.onSurah}
              onPick={() => open("picker")}
            />
          ) : mode === "text" ? (
            <TextMushaf
              page={page}
              catalog={catalog}
              selected={selected}
              last={last}
              studied={studied}
              playing={playing}
              {...repeating}
              auto={scrolling}
              voice={voice.mark}
              hideTip={!!voice.bar || !!auto}
              scale={prefs.textScale}
              onScale={(next) => setValue("textScale", next)}
              highlight={library.highlight}
              column={column}
              onScrollTo={scrolledTo}
              marks={marks}
              following={following.text}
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
                <Continuous
                  {...mushaf}
                  onScrollTo={scrolledTo}
                  jump={jumps}
                  auto={scrolling}
                  enlarged={enlarged}
                />
              ) : alone || !Pager ? (
                <Alone key={page.page} jump={jumps} {...mushaf} />
              ) : (
                <>
                  <Pager
                    // One page or two make other views: the pager starts again on the page when the window turns.
                    key={step}
                    {...mushaf}
                    step={step}
                    jump={jumps}
                    going={heading}
                    start={going?.page ?? page.page}
                    onTurn={scrolledTo}
                    at={slides}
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
      {away !== undefined && (
        <p aria-hidden="true" className="page-away">
          {t("page", { page: formatNumber(away) })}
        </p>
      )}
      {sizes}
      {voice.dialog}
      {Wird && keepsWird && (
        <Wird.WirdCount
          doing={
            // A recitation that plays is listening, the memorization is recalling: neither is reading.
            error || mode === "practice" || modeMenu || sounds(phase) ? null : reads
          }
          pages={inView}
          moving={auto !== null || !!voice.bar}
        />
      )}
      {overlay === "tour" && (
        <Tour
          preferences={preferences}
          onClose={() => {
            endTour();
            close();
          }}
          onSignIn={() => {
            endTour();
            open("account");
          }}
        />
      )}
      {overlay === "news" && (
        <News
          onClose={() => {
            remember("reader-news", NEWS);
            close();
          }}
          onOpen={(place) => {
            remember("reader-news", NEWS);
            open(place);
          }}
        />
      )}
      {(overlay === "settings" || asksSection || onSettings) &&
        (mode === "practice" && !keepsAll ? (
          <MemorizationSheet onClose={close} onLeave={leaveSettings} />
        ) : (
          <SettingsSheet
            // Kept under what it led to, and made anew for a section that is asked for from there.
            key={knocks}
            catalog={catalog}
            preferences={preferences}
            onClose={close}
            onLeave={leaveSettings}
            initial={
              overlay === "account"
                ? "ACCOUNT"
                : overlay === "reminders" && remindersOffered
                  ? "NOTIFICATIONS"
                  : undefined
            }
          />
        ))}
      {overlay === "display" && (
        <DisplaySheet
          preferences={preferences}
          scale={mode === "text" ? "textScale" : mode === "tafsir" ? "tafsirScale" : undefined}
          memorized={memorizedMarks !== undefined}
          scrolling={auto !== null}
          endScroll={endAuto}
          onClose={close}
        />
      )}
      {onProgress && (
        <ProgressScreen
          onBack={() => open("settings")}
          onClose={close}
          onWird={() => open("wird-progress")}
          onHifz={() => open("hifz-progress")}
        />
      )}
      {(overlay === "hifz" ||
        overlay === "hifz-tests" ||
        overlay === "hifz-plan" ||
        overlay === "hifz-progress") && (
        <Hifz
          catalog={catalog}
          first={
            overlay === "hifz-tests"
              ? "tests"
              : overlay === "hifz-progress"
                ? "progress"
                : undefined
          }
          onBack={
            overlay === "hifz-plan"
              ? () => open("settings")
              : overlay === "hifz-progress"
                ? () => open("progress")
                : undefined
          }
          onReminders={openReminders}
          onClose={close}
          onRead={(n, key) => {
            if (mode === "practice") leaveSession();
            visit(n, key);
          }}
          onPortion={(steps, before) => {
            if (!steps.length) return;
            reciting.current = true;
            const wasLent = lent.current;
            apply("practice");
            // A reload goes back to reading: what was graded is in the record, and the rest begins from the hub.
            remember("reader-session", "");
            followPortion({
              steps,
              index: 0,
              before,
              given: {},
              finished: false,
              mode,
              lent: wasLent,
            });
          }}
          onRecite={(n) => {
            reciting.current = false;
            apply("practice");
            setTesting(n);
            setAsked((value) => value + 1);
            if (n !== page.page) visit(n);
          }}
        />
      )}
      {(overlay === "wird" || overlay === "wird-edit" || overlay === "wird-progress") && (
        <WirdSheet
          catalog={catalog}
          page={page.page}
          first={overlay === "wird-progress" ? "progress" : undefined}
          onBack={
            overlay === "wird-edit"
              ? () => open("settings")
              : overlay === "wird-progress"
                ? () => open("progress")
                : undefined
          }
          onReminders={openReminders}
          onClose={close}
          onRead={(n, toTafsir) => {
            // In a view whose time counts for the wird, lent and not kept as the reader’s own.
            if (toTafsir) {
              if (mode !== "tafsir") apply("tafsir", false);
            } else if (mode === "tafsir" || isSession(mode)) apply("reading", false);
            close();
            if (n !== undefined && n !== page.page) visit(n);
          }}
          onHifz={() => open("hifz")}
        />
      )}
      {overlay === "tajweed-key" && <TajweedKey pages={inView} onClose={close} />}
      <TwoPages value={spread}>
        {(overlay === "index" || surahInfo?.over) && <IndexDrawer {...nav} />}
        {surahInfo && (
          <SurahInfo
            catalog={catalog}
            surah={surahInfo.surah}
            onStudy={() => studySurah(surahInfo.surah, surahInfo.source)}
            onListen={
              mode === "practice"
                ? undefined
                : () =>
                    listen({
                      surah: surahInfo.surah,
                      ayah: 1,
                      page: catalog.surahs[surahInfo.surah - 1]?.page ?? surahInfo.source.page,
                    })
            }
            onClose={surahInfo.over ? () => open("index") : close}
          />
        )}
        {overlay === "search" && <SearchSheet {...nav} tafsir={tafsir} />}
        {overlay === "picker" && <TafsirPicker catalog={catalog} tafsir={tafsir} onClose={close} />}
        {studySheet}
        {sheet?.type === "ayah" && (
          <AyahSheet
            catalog={catalog}
            library={library}
            onClose={closePanel}
            ayah={sheet.ayah}
            beside={beside(sheet)}
            press={sheet.press}
            free={mode !== "practice"}
            onStudy={() => open({ ...sheet, type: "study" })}
            onShare={(ayah) =>
              open({ type: "share", ayah, source: sheet.source, press: sheet.press })
            }
            onListen={mode === "practice" ? undefined : listen}
            onSimilar={
              mode === "practice"
                ? undefined
                : () =>
                    open({
                      type: "similar",
                      ayah: sheet.ayah,
                      source: sheet.source,
                      press: sheet.press,
                    })
            }
          />
        )}
        {sheet?.type === "similar" && (
          <SimilarSheet
            catalog={catalog}
            page={sheet.source}
            start={sheet.ayah.key}
            word={sheet.word?.key}
            byPage={sheet.ayah.page}
            beside={beside(sheet)}
            onClose={close}
          />
        )}
        {sheet?.type === "share" && (
          <SharePage
            catalog={catalog}
            ayah={sheet.ayah}
            tafsir={tafsir}
            mode={mode}
            ornaments={preferences.ornaments}
            onClose={close}
            onBack={() =>
              open(
                sheet.over ?? {
                  type: "ayah",
                  ayah: sheet.ayah,
                  source: sheet.source,
                  press: sheet.press,
                },
              )
            }
          />
        )}
      </TwoPages>
      <Notices />
      <Coming waiting={waiting} />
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
