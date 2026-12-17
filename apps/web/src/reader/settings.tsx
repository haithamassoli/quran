import {
  Bookmark,
  BookOpen,
  Check,
  ChevronLeft,
  Eye,
  Info,
  Mic,
  Search,
  Settings2,
  Share2,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { useEffect, useRef, useState } from "react";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { formatNumber } from "@/lib/format";
import { APP_LINKS } from "@/lib/site";
import { Offline } from "./offline";
import { PracticeSettings } from "./practice/settings";
import { Sheet } from "./sheet";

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

export function SettingsSheet({
  onClose,
  preferences,
  practiceOnly = false,
}: {
  onClose: () => void;
  preferences: ReturnType<typeof usePreferences>;
  practiceOnly?: boolean;
}) {
  const { theme, setTheme } = useTheme();
  const t = useTranslations();
  const [panel, setPanel] = useState<"about" | "tour">();
  const { toggle, prefs, failed } = preferences;
  function option(key: BooleanKey) {
    return (
      <label className="flex items-center min-h-14 justify-between cursor-pointer gap-4">
        {t(`Reader.${key}`)}
        <input
          role="switch"
          aria-checked={prefs[key]}
          type="checkbox"
          checked={prefs[key]}
          onChange={() => toggle(key)}
          className="size-5 accent-primary"
        />
      </label>
    );
  }
  return (
    <Sheet title={t(practiceOnly ? "Practice.settings" : "Reader.settings")} onClose={onClose}>
      <div className="settings p-4 pt-0">
        {!practiceOnly && (
          <>
            <h3>{t("Reader.interface")}</h3>
            <section>
              <h4 className="pt-3 pb-2">{t("Header.theme")}</h4>
              <div className="grid grid-cols-[1.6fr_1fr_1fr_1fr] pb-4 gap-1 text-sm">
                {THEME_OPTIONS.map((value) => (
                  <button
                    type="button"
                    key={value}
                    aria-pressed={theme === value}
                    className="min-h-11 bg-muted rounded-full aria-pressed:bg-primary aria-pressed:text-primary-foreground"
                    onClick={() => setTheme(value)}
                  >
                    {t(`Header.themeOptions.${value}`)}
                  </button>
                ))}
              </div>
              {option("black")}
              {option("wake")}
              {prefs.wake && failed && (
                <p role="alert" className="text-destructive text-sm">
                  {t("Reader.wakeError")}
                </p>
              )}
              {option("vertical")}
            </section>
            <h3>{t("Reader.font")}</h3>
            <section>{option("topics")}</section>
          </>
        )}
        <h3>{t("Reader.memorize")}</h3>
        <section>
          <PracticeSettings />
        </section>
        {!practiceOnly && (
          <>
            <h3>{t("Reader.other")}</h3>
            <section>
              <Offline />
              <button
                type="button"
                className="w-full flex items-center justify-between min-h-14"
                onClick={() => setPanel("tour")}
              >
                {t("Reader.tour")}
                <ChevronLeft size={18} />
              </button>
              <ShareApp />
              <button
                type="button"
                className="w-full flex items-center justify-between min-h-14"
                onClick={() => setPanel("about")}
              >
                {t("Reader.about")}
                <ChevronLeft size={18} />
              </button>
            </section>
          </>
        )}
      </div>
      {panel === "tour" && <Tour replay onClose={() => setPanel(undefined)} />}
      {panel === "about" && (
        <Sheet title={t("Reader.about")} onClose={() => setPanel(undefined)}>
          <div className="grid justify-items-center gap-3 p-5 text-center">
            <Info className="text-primary" />
            <h3 className="font-naskh text-3xl">{t("Site.name")}</h3>
            <p>{t("Reader.aboutText")}</p>
          </div>
        </Sheet>
      )}
    </Sheet>
  );
}

/**
 * «شارك التطبيق»: the site and both stores in one message, whatever device shares it, since the person it reaches
 * may read on another one. Browsers without the Web Share API copy the message instead; when neither works, the
 * message is shown to copy by hand.
 */
function ShareApp() {
  const t = useTranslations("Reader");
  const [status, setStatus] = useState<"shareAppCopied" | "shareAppError">();
  const text = t("shareAppText", APP_LINKS);

  async function share() {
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

  return (
    <div>
      <button
        type="button"
        className="w-full flex items-center justify-between min-h-14"
        onClick={share}
      >
        {t("shareApp")}
        <Share2 size={18} aria-hidden="true" />
      </button>
      {status && (
        <div role="status" className="rounded-xl bg-muted p-3 mb-3 text-sm">
          {t(status)}
          {status === "shareAppError" && (
            <p className="mt-2 wrap-anywhere whitespace-pre-line select-all">{text}</p>
          )}
        </div>
      )}
    </div>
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
