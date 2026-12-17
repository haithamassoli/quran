/**
 * The tajweed mushaf on a page (native `rememberTajweedPage` and `TajweedRun`): while the mode is on, each line
 * the index colours is drawn with the page's QCF 4 font instead of the line image, in the same place. Only the
 * letters change: the word boxes, ayah markers, surah frames and highlights stay the reader's own, so selection,
 * word and ayah taps, bookmarks and the recited ayah work as on the ordinary page.
 *
 * Until a page's font is ready, and for good when it fails, the ordinary page shows, with a thin bar while it
 * loads and a message with «إعادة المحاولة» and a close button when it fails. A browser without COLRv1 colour
 * fonts keeps the ordinary page and says so once.
 *
 * The mushaf loads this module only in the tajweed mode (`TajweedPage`, features.ts): an ordinary page neither
 * carries the font code nor watches the theme.
 */
import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type CSSProperties,
  type ReactNode,
  useEffect,
  useState,
  useSyncExternalStore,
} from "react";
import type { ReaderPage } from "../types";
import {
  type ColouredPage,
  cachedPage,
  loadColouredPage,
  supportsColour,
  type Theme,
} from "./fonts";
import { BASELINE_CQW, FONT_CQW, layoutRuns, stretch, type TajweedRun } from "./layout";
import "./tajweed.css";

// The theme as a string, so React compares it by value: "1#dedfe1" is the dark page with its ink.
let themeKey: string | undefined;
function readTheme() {
  const html = document.documentElement;
  const night = html.dataset.theme === "dark";
  const context = document.createElement("canvas").getContext("2d");
  let ink = night ? "#dedfe1" : "#000000";
  if (context) {
    // The canvas writes any CSS colour as #rrggbb; reading --ink keeps reader.css the one place it is set.
    context.fillStyle = ink;
    context.fillStyle = getComputedStyle(html).getPropertyValue("--ink").trim() || ink;
    if (/^#[0-9a-f]{6}$/i.test(context.fillStyle)) ink = context.fillStyle;
  }
  return `${night ? 1 : 0}${ink}`;
}
// One observer for every page on screen: each learns of a new theme, not only the first to read it.
const themeListeners = new Set<() => void>();
let themeObserver: MutationObserver | undefined;
function subscribeTheme(change: () => void) {
  themeListeners.add(change);
  if (!themeObserver) {
    themeObserver = new MutationObserver(() => {
      const next = readTheme();
      if (next === themeKey) return;
      themeKey = next;
      for (const listener of themeListeners) listener();
    });
    themeObserver.observe(document.documentElement, {
      attributes: true,
      attributeFilter: ["data-theme", "class", "style"],
    });
  }
  return () => {
    themeListeners.delete(change);
    if (themeListeners.size) return;
    themeObserver?.disconnect();
    themeObserver = undefined;
    // Unobserved, the theme may change unseen: read it again next time.
    themeKey = undefined;
  };
}
const themeSnapshot = () => {
  themeKey ??= readTheme();
  return themeKey;
};
const toTheme = (key: string): Theme => ({ night: key[0] === "1", ink: key.slice(1) });

// One page at a time tells that the browser cannot colour the letters, not every page of a spread or a scroll.
const holders = new Set<object>();
const holderListeners = new Set<() => void>();
let noteDismissed = false;
function subscribeHolders(change: () => void) {
  holderListeners.add(change);
  return () => holderListeners.delete(change);
}
const emitHolders = () => {
  for (const listener of holderListeners) listener();
};
function useFirstHolder(active: boolean) {
  const [me] = useState(() => ({}));
  useEffect(() => {
    if (!active) return;
    holders.add(me);
    emitHolders();
    return () => {
      holders.delete(me);
      emitHolders();
    };
  }, [active, me]);
  return useSyncExternalStore(
    subscribeHolders,
    () => holders.values().next().value === me,
    () => false,
  );
}

interface Tajweed {
  /** The font and, per line, its runs and their widths; absent while the ordinary page shows. */
  page?: ColouredPage;
  lines?: TajweedRun[][];
  /** The message over the page. */
  status?: "loading" | "failed" | "unsupported";
  retry: () => void;
  dismiss: () => void;
}

/** Loads `page` in the tajweed colours of the current theme while `on`, and its neighbours after it. */
function useTajweed(page: ReaderPage, on: boolean): Tajweed {
  const theme = useSyncExternalStore(subscribeTheme, themeSnapshot, () => "");
  const [attempt, setAttempt] = useState(0);
  const [dismissed, setDismissed] = useState("");
  // State, not only the module flag: the React Compiler memoizes on what React tracks.
  const [noteClosed, setNoteClosed] = useState(noteDismissed);
  const [result, setResult] = useState<{ key: string; page?: ColouredPage }>();
  const active = on && theme !== "";
  const supported = active && supportsColour();
  const holder = useFirstHolder(active && !supported);
  const number = page.page;
  const key = `${number}|${theme}|${attempt}`;
  const kept = supported ? cachedPage(number, toTheme(theme)) : undefined;
  useEffect(() => {
    if (!supported) return;
    let live = true;
    const colours = toTheme(theme);
    const neighbours = () => {
      // The pages a turn or a scroll shows next, once this one is on screen.
      for (const next of [number + 1, number - 1])
        if (live && next >= 1 && next <= 604) loadColouredPage(next, colours).catch(() => {});
    };
    loadColouredPage(number, colours).then(
      (coloured) => {
        if (!live) return;
        setResult({ key, page: coloured });
        neighbours();
      },
      (error) => {
        if (!live) return;
        // Evicted by the pages a fast scroll passed while it loaded: this page, still on screen, asks again.
        if (error instanceof DOMException && error.name === "AbortError") setAttempt((n) => n + 1);
        else setResult({ key });
      },
    );
    return () => {
      live = false;
    };
  }, [supported, number, theme, key]);
  const retry = () => setAttempt((n) => n + 1);
  if (!active) return { retry, dismiss: () => {} };
  if (!supported)
    return {
      status: holder && !noteClosed ? "unsupported" : undefined,
      retry,
      dismiss: () => {
        noteDismissed = true;
        setNoteClosed(true);
      },
    };
  const dismiss = () => setDismissed(key);
  const coloured = kept ?? (result?.key === key ? result.page : undefined);
  const settled = kept !== undefined || result?.key === key;
  let lines: TajweedRun[][] | undefined;
  try {
    if (coloured) lines = layoutRuns(page, coloured.row);
  } catch {
    // The index and the pack disagree on this page: it stays ordinary, as on the phones.
  }
  if (lines && coloured) return { page: coloured, lines, retry, dismiss };
  return {
    status: !settled ? "loading" : dismissed === key ? undefined : "failed",
    retry,
    dismiss,
  };
}

/** The coloured runs of one line, each stretched over its ayah's words like the native `TajweedRun`. */
function TajweedLine({ index, tajweed }: { index: number; tajweed: Tajweed }) {
  const { page, lines } = tajweed;
  if (!page || !lines) return null;
  return (lines[index] ?? []).map((run, i) => (
    <span
      key={run.key}
      aria-hidden="true"
      className="tajweed-run"
      style={
        {
          fontFamily: `"${page.family}"`,
          insetInlineEnd: `${run.left * 100}%`,
          lineHeight: page.height,
          "--font": `${FONT_CQW}cqw`,
          "--baseline": `${BASELINE_CQW - page.ascent * FONT_CQW}cqw`,
          "--stretch": stretch(run, page.widths[index]?.[i] ?? 0),
        } as CSSProperties
      }
    >
      {run.glyphs}
    </span>
  ));
}

/** Whether line `index` (0-based) is drawn in colour, in place of its line image. */
const coloured = (tajweed: Tajweed, index: number) => Boolean(tajweed.lines?.[index]?.length);

/** The bar while a page's colours load, or the message when they could not be, over the foot of the page. */
function TajweedStatus({ tajweed }: { tajweed: Tajweed }) {
  const t = useTranslations("Tajweed");
  const close = useTranslations("Reader")("close");
  const { status } = tajweed;
  if (!status) return null;
  if (status === "loading")
    return <div className="tajweed-progress" role="progressbar" aria-label={t("loading")} />;
  return (
    <div className="tajweed-status" role="status">
      <p className="min-w-0 flex-1">{t(status === "failed" ? "failed" : "unsupported")}</p>
      {status === "failed" && (
        <button type="button" className="tajweed-action" onClick={tajweed.retry}>
          {t("retry")}
        </button>
      )}
      <button type="button" className="tajweed-close" aria-label={close} onClick={tajweed.dismiss}>
        <X aria-hidden="true" className="size-5" />
      </button>
    </div>
  );
}

/** What the mushaf draws of the tajweed mode on a page. */
export interface TajweedView {
  /** The coloured runs of line `index` (0-based), or nothing where the line image stays. */
  line: (index: number) => ReactNode;
  /** The bar while the colours load, or the message when they could not be. */
  status: ReactNode;
}

/** Loads `page`'s tajweed colours and hands the mushaf's drawing ([children]) what to draw with them. */
export function TajweedPage({
  page,
  children,
}: {
  page: ReaderPage;
  children: (view: TajweedView) => ReactNode;
}) {
  const tajweed = useTajweed(page, true);
  return children({
    line: (index) =>
      coloured(tajweed, index) ? <TajweedLine index={index} tajweed={tajweed} /> : undefined,
    status: <TajweedStatus tajweed={tajweed} />,
  });
}
