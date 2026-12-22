import { Check, Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { currentTab } from "../backup/tabs";
import { ReaderSwitch } from "../switch";

import { type Action, record, type Training, training } from "./progress";

const colors = ["orange", "blue", "green", "gray"] as const;
export type Color = (typeof colors)[number];
export type Preferences = Training & {
  color: Color;
  byWord: boolean;
  seconds: number;
  comparisons?: Record<string, string>;
  marks: Record<number, { page: number; color: Color }>;
};

const storageKey = "aywabayan.practice";
export const defaults: Preferences = { color: "orange", byWord: false, seconds: 1, marks: {} };

function load(): Preferences {
  try {
    const raw = localStorage.getItem(storageKey);
    if (!raw) return defaults;
    const p: Preferences = JSON.parse(raw);
    const parsed = training.safeParse(p);
    delete p.items;
    delete p.reports;
    delete p.plan;
    if (parsed.success) Object.assign(p, parsed.data);
    if (
      p.comparisons !== undefined &&
      (!p.comparisons ||
        typeof p.comparisons !== "object" ||
        Array.isArray(p.comparisons) ||
        Object.values(p.comparisons).some((v) => typeof v !== "string"))
    ) {
      delete p.comparisons;
    }
    if (
      colors.includes(p.color) &&
      typeof p.byWord === "boolean" &&
      Number.isInteger(p.seconds * 10) &&
      p.seconds >= 0.1 &&
      p.seconds <= 5 &&
      typeof p.marks === "object" &&
      !Array.isArray(p.marks) &&
      Object.entries(p.marks).every(
        ([key, mark]) =>
          /^\d{7,9}$/.test(key) &&
          Number.isInteger(mark.page) &&
          mark.page >= 1 &&
          mark.page <= 604 &&
          colors.includes(mark.color),
      )
    )
      return p;
  } catch {
    // An unavailable store should still allow practice in memory.
  }
  return defaults;
}

// Settings can open over the exercise. Keep the revealed words in place while preferences change.
let preferences: Preferences | undefined;
function snapshot() {
  preferences ??= load();
  return preferences;
}
function subscribe(notify: () => void) {
  function sync(event: StorageEvent) {
    if (event.key === null || event.key === storageKey) {
      preferences = load();
      notify();
    }
  }
  window.addEventListener("storage", sync);
  window.addEventListener(storageKey, notify);
  return () => {
    window.removeEventListener("storage", sync);
    window.removeEventListener(storageKey, notify);
  };
}

export function usePracticeSettings() {
  const options = useSyncExternalStore(subscribe, snapshot, () => defaults);
  function update(changes: Partial<Preferences>) {
    const next = { ...snapshot(), ...changes };
    let saved = true;
    try {
      if (!currentTab()) return false;
      localStorage.setItem(storageKey, JSON.stringify(next));
    } catch {
      // Report history drives the Save button. Keep a failed save retryable while other settings work in memory.
      if (changes.reports) return false;
      saved = false;
    }
    preferences = next;
    window.dispatchEvent(new Event(storageKey));
    return saved;
  }
  function mark(key: number, page: number, color?: Color) {
    const marks = { ...snapshot().marks };
    if (color) marks[key] = { page, color };
    else delete marks[key];
    const items = { ...snapshot().items };
    const id = Math.floor(key / 1000);
    if (color && items[id]?.mastered) items[id] = { ...items[id], mastered: false };
    update({ marks, items });
  }
  function track(action: Action, ...keys: number[]) {
    return update({ items: record(snapshot().items, action, keys) });
  }
  return { ...options, update, mark, track };
}

export function dot(color: Color) {
  return color === "gray" ? "var(--muted-foreground)" : `var(--bookmark-${color})`;
}

export function Swatches({ chosen, choose }: { chosen?: Color; choose: (color: Color) => void }) {
  const t = useTranslations("Practice");
  return colors.map((color) => (
    <button
      type="button"
      className="icon-btn"
      key={color}
      aria-label={t(color)}
      aria-pressed={color === chosen}
      onClick={() => choose(color)}
    >
      <span
        className="grid size-7 place-items-center rounded-full text-white"
        style={{ backgroundColor: dot(color) }}
      >
        {color === chosen && <Check aria-hidden size={19} strokeWidth={3} />}
      </span>
    </button>
  ));
}

export function Pace({ playing = false }: { playing?: boolean }) {
  const t = useTranslations("Practice");
  const { seconds, update } = usePracticeSettings();
  return (
    <div className="flex shrink-0 items-center gap-1">
      <button
        type="button"
        className={playing ? "pill" : "icon-btn bg-muted"}
        aria-label={t(playing ? "slower" : "longer")}
        disabled={seconds >= 5}
        onClick={() => update({ seconds: Math.min(50, Math.round(seconds * 10) + 5) / 10 })}
      >
        {playing ? t("slower") : <Plus size={18} />}
      </button>
      <span aria-live="polite" className="min-w-12 text-center">
        {t("seconds", { value: formatNumber(seconds) })}
      </span>
      <button
        type="button"
        className={playing ? "pill" : "icon-btn bg-muted"}
        aria-label={t(playing ? "faster" : "shorter")}
        disabled={seconds <= 0.5}
        onClick={() => update({ seconds: Math.max(5, Math.round(seconds * 10) - 5) / 10 })}
      >
        {playing ? t("faster") : <Minus size={18} />}
      </button>
    </div>
  );
}

export function PracticeSettings() {
  const { color, byWord, update } = usePracticeSettings();
  const t = useTranslations("Practice");
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2 py-3">
        {t("defaultColor")}
        <div className="flex">
          <Swatches chosen={color} choose={(color) => update({ color })} />
        </div>
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 py-3">
        {t("pace")} <Pace />
      </div>
      <label className="flex cursor-pointer items-center justify-between gap-3 py-3">
        <span>
          {t("byWord")}
          <span className="block text-sm text-muted-foreground">{t("byWordSummary")}</span>
        </span>
        <ReaderSwitch checked={byWord} onChange={(on) => update({ byWord: on })} />
      </label>
    </>
  );
}
