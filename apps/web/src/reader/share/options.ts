import { currentTab } from "../backup/tabs";
/**
 * The share page's choices of how to share, remembered for the next share as on the phones (native
 * `SharePreferences`); the range is not, since it belongs to the ayah the page opened on. A value this version does
 * not know falls back to its default, so a saved choice can never break the page.
 */
import { type Script, scripts } from "./text";

export interface ShareOptions {
  format: "image" | "text";
  /** How the text is spelled and vocalised when shared as text; an image is always in Uthmani script. */
  script: Script;
  /** The tafsir book added after the ayahs shared as text; `null` for «بلا تفسير». */
  tafsir: number | null;
  imageTheme: "light" | "dark";
  /** The image ends with the app's icon and name. */
  showAppName: boolean;
}

export const defaultOptions: ShareOptions = {
  format: "image",
  script: "uthmani",
  tafsir: null,
  imageTheme: "light",
  showAppName: true,
};

const storageKey = "aywabayan.share";

export function parseOptions(raw: string | null): ShareOptions {
  let saved: Partial<Record<keyof ShareOptions, unknown>> = {};
  try {
    const value = JSON.parse(raw ?? "{}");
    if (value && typeof value === "object") saved = value;
  } catch {
    // A damaged entry is as good as none.
  }
  const pick = <T>(value: unknown, allowed: readonly T[], fallback: T): T =>
    allowed.includes(value as T) ? (value as T) : fallback;
  return {
    format: pick(saved.format, ["image", "text"] as const, defaultOptions.format),
    script: pick(saved.script, scripts, defaultOptions.script),
    tafsir: Number.isInteger(saved.tafsir) ? (saved.tafsir as number) : null,
    imageTheme: pick(saved.imageTheme, ["light", "dark"] as const, defaultOptions.imageTheme),
    showAppName:
      typeof saved.showAppName === "boolean" ? saved.showAppName : defaultOptions.showAppName,
  };
}

export function loadOptions(): ShareOptions {
  try {
    return parseOptions(localStorage.getItem(storageKey));
  } catch {
    return defaultOptions;
  }
}

/** Saves [options]; a browser that keeps nothing still shares as chosen for this visit. */
export function saveOptions(options: ShareOptions) {
  try {
    if (!currentTab()) return;
    localStorage.setItem(storageKey, JSON.stringify(options));
  } catch {
    // Storage disabled or full: the choice lasts as long as the page.
  }
}
