/**
 * What the reader keeps in localStorage, and the preferences built on it, loaded with the reader on every page.
 * Settings itself ([SettingsSheet], settings-sheet.tsx) and the tour ([Tour], tour.tsx) are split points
 * (features.ts): Settings draws the memorization settings, whose progress store brings Zod and the Kotlin core, and
 * neither shows before a tap or the first visit's tour, so the reader's first load carries none of them.
 */
import { useEffect, useLayoutEffect, useState } from "react";
import { currentTab } from "./backup/tabs";
import { defaultOrnaments, type Ornaments, toOrnaments } from "./ornaments";
// Loaded with the reader rather than with Settings: the display sheet draws its rows with these rules too, and they
// keep their place before reader.css in the cascade.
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
    if (!currentTab()) return;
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
    white: recall("reader-white") === "1",
    wake: recall("reader-wake") === "1",
    // The web reads in one scrolling column unless the reader chose the turning pages: a scroll is what a browser
    // does already, with a wheel, a trackpad or the keys. The topics are a choice too. A choice already stored stays.
    vertical: recall("reader-vertical") !== "0",
    topics: recall("reader-topics") === "1",
    textScale: recallNumber("textScale"),
    tafsirScale: recallNumber("tafsirScale"),
    autoSpeed: recallNumber("autoSpeed"),
  }));
  const [ornaments, chooseOrnaments] = useState(() => toOrnaments(recall("reader-ornaments")));
  // Named on the page for reader.css; the default needs no name. Before the paint: a page drawn with the default
  // frames first would flash them.
  useLayoutEffect(() => {
    if (ornaments === defaultOrnaments) return;
    document.documentElement.dataset.ornaments = ornaments;
    return () => {
      delete document.documentElement.dataset.ornaments;
    };
  }, [ornaments]);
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
  function setOrnaments(style: Ornaments) {
    remember("reader-ornaments", style);
    chooseOrnaments(style);
  }
  return { prefs, toggle, setValue, ornaments, setOrnaments, failed };
}

export type Preferences = ReturnType<typeof usePreferences>;
export type BooleanKey = "black" | "white" | "wake" | "vertical" | "topics";
