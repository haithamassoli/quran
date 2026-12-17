import {
  Bookmark,
  BookOpen,
  Check,
  ChevronRight,
  Download,
  Eye,
  EyeOff,
  Info,
  type LucideIcon,
  Mic,
  Play,
  Search,
  Settings2,
  Share2,
  SlidersHorizontal,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { Fragment, useEffect, useId, useRef, useState, useSyncExternalStore } from "react";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { formatNumber } from "@/lib/format";
import { APP_LINKS } from "@/lib/site";
import { Offline } from "./offline";
import { PracticeSettings } from "./practice/settings";
import { Sheet } from "./sheet";
import "./settings.css";

export function recall(key: string) {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}
export function remember(key: string, value: string) {
  try {
    localStorage.setItem(key, value);
  } catch {
    /* Preferences still apply for this session in private browsing. */
  }
}
/** The numbers the reader keeps, with their default and the range a stored or stepped value is held to. */
const numbers = {
  /** The text mushaf's text size, a factor of its default. */
  textScale: { initial: 1, min: 0.8, max: 2.5 },
  /** The tafsir mode's text size. */
  tafsirScale: { initial: 1, min: 0.8, max: 2.5 },
  /** Automatic scroll: 1 is one page a minute. */
  autoSpeed: { initial: 1, min: 0.5, max: 3 },
};
type NumberKey = keyof typeof numbers;
const clamp = (key: NumberKey, value: number) =>
  Math.min(numbers[key].max, Math.max(numbers[key].min, value));
function recallNumber(key: NumberKey) {
  const saved = Number(recall(`reader-${key}`) ?? Number.NaN);
  return Number.isFinite(saved) ? clamp(key, saved) : numbers[key].initial;
}

/**
 * The reader's preferences, one object shared by Settings, the display sheet and the reader, so a change in either
 * sheet applies at once everywhere. Each is stored as `reader-<key>`.
 */
export function usePreferences() {
  const [prefs, set] = useState(() => ({
    black: recall("reader-black") === "1",
    wake: recall("reader-wake") === "1",
    vertical: recall("reader-vertical") === "1",
    topics: recall("reader-topics") !== "0",
    textScale: recallNumber("textScale"),
    tafsirScale: recallNumber("tafsirScale"),
    autoSpeed: recallNumber("autoSpeed"),
  }));
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    if (!prefs.wake) return;
    let lock: WakeLockSentinel | undefined;
    let cancelled = false;
    async function request() {
      if (document.hidden) return;
      try {
        const next = await navigator.wakeLock.request("screen");
        if (cancelled) await next.release();
        else {
          lock = next;
          setFailed(false);
        }
      } catch {
        setFailed(true);
      }
    }
    void request();
    document.addEventListener("visibilitychange", request);
    return () => {
      cancelled = true;
      document.removeEventListener("visibilitychange", request);
      void lock?.release();
    };
  }, [prefs.wake]);
  function toggle(key: BooleanKey) {
    const value = !prefs[key];
    remember(`reader-${key}`, value ? "1" : "0");
    set((current) => ({ ...current, [key]: value }));
  }
  function setValue(key: NumberKey, value: number) {
    const next = clamp(key, value);
    remember(`reader-${key}`, String(next));
    set((current) => ({ ...current, [key]: next }));
  }
  return { prefs, toggle, setValue, failed };
}

export type Preferences = ReturnType<typeof usePreferences>;
type BooleanKey = "black" | "wake" | "vertical" | "topics";

/**
 * Settings, shaped by the window as on Android and iOS (native `settings/SettingsScreen.kt` and
 * `SettingsListDetail.kt`). Where the window is wide enough for two panes ([wideQuery]) it is a list and its detail:
 * the sections as large rows with an icon on the right, the chosen one filled with the accent, and its rows on the
 * left under its name. «جولة في التطبيق» and «شارك التطبيق» keep doing what they do and never change the left pane, so
 * it is never empty. Elsewhere it is one list of segmented groups under their categories, as wide as a sheet.
 *
 * Both layouts draw the same rows ([SectionRows]), so a change in one shows in the other when the window turns.
 */
const wideQuery = "(min-width: 840px) and (orientation: landscape), (min-width: 1024px)";

function useWide() {
  return useSyncExternalStore(
    (change) => {
      const list = matchMedia(wideQuery);
      list.addEventListener("change", change);
      return () => list.removeEventListener("change", change);
    },
    () => matchMedia(wideQuery).matches,
    () => false,
  );
}

type Section = "interface" | "text" | "memorize" | "offline" | "tour" | "share" | "about";
/** The sections of the list pane, in the order of the single list; the gaps between groups part them. */
const sectionGroups: Section[][] = [
  ["interface", "text", "memorize"],
  ["offline", "tour", "share", "about"],
];
// The icons the same features carry elsewhere: the display button, the reading and memorization modes.
const sectionIcons: Record<Section, LucideIcon> = {
  interface: SlidersHorizontal,
  text: BookOpen,
  memorize: EyeOff,
  offline: Download,
  // A play symbol, never mirrored: the tour plays, it does not point anywhere.
  tour: Play,
  share: Share2,
  about: Info,
};
const sectionTitles = {
  interface: "Reader.interface",
  text: "Reader.font",
  memorize: "Reader.memorize",
  offline: "ScrollNav.offline",
  tour: "Reader.tour",
  share: "Reader.shareApp",
  about: "Reader.about",
} as const satisfies Record<Section, string>;
/** The sections that open something of their own instead of rows in the left pane. */
const opens = new Set<Section>(["tour", "share"]);

// Offline reading needs a service worker, which only the production build registers (offline.tsx).
const offlineSupported = () =>
  "serviceWorker" in navigator && "caches" in window && process.env.NODE_ENV === "production";

export function SettingsSheet({
  onClose,
  preferences,
  practiceOnly = false,
}: {
  onClose: () => void;
  preferences: ReturnType<typeof usePreferences>;
  practiceOnly?: boolean;
}) {
  const t = useTranslations();
  const wide = useWide() && !practiceOnly;
  const [chosen, choose] = useState<Section>("interface");
  const [panel, setPanel] = useState<"about" | "tour">();
  const share = useShareApp();
  const title = (section: Section) => t(sectionTitles[section]);
  const rows = (section: Section) => (
    <SectionRows section={section} preferences={preferences} share={share} />
  );
  return (
    <Sheet
      title={t(practiceOnly ? "Practice.settings" : "Reader.settings")}
      onClose={onClose}
      size={wide ? "full" : undefined}
    >
      {wide ? (
        <div className="settings settings-panes">
          <nav className="settings-sections" aria-label={t("ScrollNav.sections")}>
            {sectionGroups.map((group) => (
              <div className="settings-group" key={group[0]}>
                {group
                  .filter((section) => section !== "offline" || offlineSupported())
                  .map((section) => {
                    const Icon = sectionIcons[section];
                    const opening = opens.has(section);
                    return (
                      <button
                        key={section}
                        type="button"
                        className="settings-section"
                        aria-pressed={opening ? undefined : chosen === section}
                        onClick={() => {
                          if (section === "tour") setPanel("tour");
                          else if (section === "share") void share.run();
                          else choose(section);
                        }}
                      >
                        <Icon aria-hidden="true" />
                        <span className="flex-1">{title(section)}</span>
                        {opening && <Chevron />}
                      </button>
                    );
                  })}
                {group.includes("share") && <ShareStatus share={share} />}
              </div>
            ))}
          </nav>
          <div className="settings-detail settles" key={chosen}>
            <h3>{title(chosen)}</h3>
            {rows(chosen)}
          </div>
        </div>
      ) : (
        <div className="settings settings-list">
          {!practiceOnly &&
            (["interface", "text"] as const).map((section) => (
              <Fragment key={section}>
                <h3>{title(section)}</h3>
                {rows(section)}
              </Fragment>
            ))}
          <h3>{title("memorize")}</h3>
          {rows("memorize")}
          {!practiceOnly && (
            <>
              <h3>{t("Reader.other")}</h3>
              <div className="settings-group">
                <Offline />
                <LinkRow title={t("Reader.tour")} onClick={() => setPanel("tour")} />
                <ShareRow share={share} />
                <LinkRow title={t("Reader.about")} onClick={() => setPanel("about")} />
              </div>
            </>
          )}
        </div>
      )}
      {panel === "tour" && <Tour replay onClose={() => setPanel(undefined)} />}
      {panel === "about" && (
        <Sheet title={t("Reader.about")} onClose={() => setPanel(undefined)}>
          <div className="settings p-4">
            <div className="settings-group">
              <About />
            </div>
          </div>
        </Sheet>
      )}
    </Sheet>
  );
}

/** The rows of one section, in the single list as in the left pane. */
function SectionRows({
  section,
  preferences,
  share,
}: {
  section: Section;
  preferences: Preferences;
  share: ReturnType<typeof useShareApp>;
}) {
  const t = useTranslations();
  const { theme, setTheme } = useTheme();
  const { toggle, prefs, failed } = preferences;
  const option = (
    key: BooleanKey,
    summary: "blackSummary" | "wakeSummary" | "verticalSummary" | "topicsSummary",
  ) => (
    <SwitchRow
      title={t(`Reader.${key}`)}
      summary={t(`ScrollNav.${summary}`)}
      checked={prefs[key]}
      onChange={() => toggle(key)}
    />
  );
  switch (section) {
    case "interface":
      return (
        <div className="settings-group">
          <fieldset className="settings-row column">
            <legend className="sr-only">{t("Header.theme")}</legend>
            <span aria-hidden="true">{t("Header.theme")}</span>
            <div className="segmented">
              {THEME_OPTIONS.map((value) => (
                <button
                  type="button"
                  key={value}
                  aria-pressed={theme === value}
                  onClick={() => setTheme(value)}
                >
                  {t(`Header.themeOptions.${value}`)}
                </button>
              ))}
            </div>
          </fieldset>
          {option("black", "blackSummary")}
          {option("wake", "wakeSummary")}
          {prefs.wake && failed && (
            <p role="alert" className="settings-row text-destructive text-sm">
              {t("Reader.wakeError")}
            </p>
          )}
          {option("vertical", "verticalSummary")}
        </div>
      );
    case "text":
      return <div className="settings-group">{option("topics", "topicsSummary")}</div>;
    case "memorize":
      return (
        <div className="settings-group">
          <PracticeSettings />
        </div>
      );
    case "offline":
      return (
        <div className="settings-group">
          <Offline />
        </div>
      );
    case "share":
      return (
        <div className="settings-group">
          <ShareRow share={share} />
        </div>
      );
    case "tour":
    case "about":
      return (
        <div className="settings-group">
          <About />
        </div>
      );
  }
}

/** A whole row that turns its switch, its summary under the title; the switch is named by the title alone. */
function SwitchRow({
  title,
  summary,
  checked,
  onChange,
}: {
  title: string;
  summary: string;
  checked: boolean;
  onChange: () => void;
}) {
  const id = useId();
  return (
    <label className="settings-row cursor-pointer">
      <span className="flex-1">
        <span id={`${id}-title`} className="block">
          {title}
        </span>
        <small id={`${id}-summary`} className="block text-muted-foreground">
          {summary}
        </small>
      </span>
      <input
        role="switch"
        aria-checked={checked}
        aria-labelledby={`${id}-title`}
        aria-describedby={`${id}-summary`}
        type="checkbox"
        checked={checked}
        onChange={onChange}
      />
    </label>
  );
}

/** The chevron of a row that opens a screen: it points the way the page reads. */
function Chevron() {
  return <ChevronRight aria-hidden="true" className="size-5 shrink-0 rtl:rotate-180" />;
}

function LinkRow({ title, onClick }: { title: string; onClick: () => void }) {
  return (
    <button type="button" className="settings-row" onClick={onClick}>
      <span className="flex-1 text-start">{title}</span>
      <Chevron />
    </button>
  );
}

/** «عن التطبيق»: the app icon beside its name, what it is, and where its text and its pages come from. */
function About() {
  const t = useTranslations();
  return (
    <div className="settings-row column gap-3 py-4">
      <div className="flex items-center gap-4">
        {/* biome-ignore lint/performance/noImgElement: a fixed 56 px SVG, which next/image would not shrink. */}
        <img src="/icon.svg" alt="" width={56} height={56} className="size-14 rounded-2xl" />
        <span className="font-naskh text-2xl font-semibold">{t("Site.name")}</span>
      </div>
      <p>{t("Reader.aboutText")}</p>
      {(["aboutMushaf", "aboutAyah", "aboutSurah"] as const).map((key) => (
        <p key={key} className="text-muted-foreground text-sm">
          {t(`ScrollNav.${key}`)}
        </p>
      ))}
    </div>
  );
}

/**
 * «شارك التطبيق»: the site and both stores in one message, whatever device shares it, since the person it reaches
 * may read on another one. Browsers without the Web Share API copy the message instead; when neither works, the
 * message is shown to copy by hand. The list pane runs it from its own row, so the state lives above both.
 */
function useShareApp() {
  const t = useTranslations("Reader");
  const [status, setStatus] = useState<"shareAppCopied" | "shareAppError">();
  const text = t("shareAppText", APP_LINKS);
  async function run() {
    try {
      if (navigator.share) {
        await navigator.share({ text });
      } else {
        await navigator.clipboard.writeText(text);
        setStatus("shareAppCopied");
      }
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError"))
        setStatus("shareAppError");
    }
  }
  return { run, status, text };
}

function ShareStatus({ share }: { share: ReturnType<typeof useShareApp> }) {
  const t = useTranslations("Reader");
  if (!share.status) return null;
  return (
    <div role="status" className="settings-row column text-sm">
      {t(share.status)}
      {share.status === "shareAppError" && (
        <p className="wrap-anywhere whitespace-pre-line select-all">{share.text}</p>
      )}
    </div>
  );
}

function ShareRow({ share }: { share: ReturnType<typeof useShareApp> }) {
  const t = useTranslations();
  const id = useId();
  return (
    <>
      <button type="button" className="settings-row" aria-describedby={id} onClick={share.run}>
        <span className="flex-1 text-start">
          <span className="block">{t("Reader.shareApp")}</span>
          <small id={id} className="block text-muted-foreground">
            {t("ScrollNav.shareAppSummary")}
          </small>
        </span>
        <Share2 aria-hidden="true" className="size-5 shrink-0" />
      </button>
      <ShareStatus share={share} />
    </>
  );
}

const steps = [
  ["turn", BookOpen],
  ["find", Search],
  ["save", Bookmark],
  ["modes", Settings2],
  ["reveal", Eye],
  ["listen", Mic],
] as const;

export function Tour({ onClose, replay = false }: { onClose: () => void; replay?: boolean }) {
  const t = useTranslations("Reader");
  const [step, set] = useState(0);
  const [demo, show] = useState(false);
  const [marked, mark] = useState(false);
  const start = useRef(0);
  const [key, Icon] = steps[step] ?? steps[0];
  function next(index: number) {
    show(false);
    mark(false);
    set(index);
  }
  useEffect(() => {
    if (key !== "reveal" || !demo) return;
    const timeout = setTimeout(() => show(false), 2000);
    return () => clearTimeout(timeout);
  }, [demo, key]);
  const last = step === steps.length - 1;
  return (
    <Sheet title={t("tour")} onClose={onClose}>
      <div
        className="grid gap-4 p-5 text-center"
        onTouchStart={(e) => {
          start.current = e.touches[0]?.clientX ?? 0;
        }}
        onTouchEnd={(e) => {
          const dx = (e.changedTouches[0]?.clientX ?? 0) - start.current;
          if (dx > 65 && !last) next(step + 1);
          if (dx < -65 && step) next(step - 1);
        }}
      >
        <div className="flex items-center justify-center min-h-24 rounded-2xl bg-card gap-3 text-primary">
          {key === "find" ? (
            <label className="flex items-center gap-3">
              <Icon />
              <input
                className="rounded-full bg-muted px-4 py-2 w-44"
                type="text"
                inputMode="numeric"
                dir="auto"
                placeholder={t("trySearch")}
                aria-label={t("trySearch")}
              />
            </label>
          ) : (
            <button
              className={`pill ${marked ? "bg-accent" : ""}`}
              type="button"
              aria-label={t("demo")}
              onClick={() => show(!demo)}
              onDoubleClick={() => mark(!marked)}
            >
              {key === "reveal" ? (
                demo ? (
                  t("example")
                ) : (
                  "ــــــ"
                )
              ) : key === "save" && !demo ? (
                formatNumber(1)
              ) : (
                <Icon fill={demo ? "currentColor" : "none"} />
              )}
              {demo && key === "turn" && (
                <>
                  <Settings2 />
                  <Search />
                </>
              )}
              {demo && key === "modes" && t("tafsir")}
              {demo && key === "listen" && (
                <>
                  <Check />
                  {t("review")}
                </>
              )}
            </button>
          )}
        </div>
        <h3 className="text-xl font-semibold">{t(key)}</h3>
        <p className="min-h-16 leading-8 text-pretty">{t(`${key}Text`)}</p>
        <div className="flex items-center justify-center gap-1.5">
          {steps.map(([name], i) => (
            <span
              key={name}
              className={`h-2 rounded-full ${step === i ? "w-5 bg-primary" : "w-2 bg-border"}`}
            />
          ))}
        </div>
        <div className="flex justify-between">
          <button
            type="button"
            className="pill"
            onClick={() => (step ? next(step - 1) : onClose())}
          >
            {t(step ? "back" : "skip")}
          </button>
          <button
            type="button"
            className="primary-btn"
            onClick={() => (last ? onClose() : next(step + 1))}
          >
            {t(last ? (replay ? "finish" : "open") : "forward")}
          </button>
        </div>
      </div>
    </Sheet>
  );
}
