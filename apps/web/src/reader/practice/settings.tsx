import { Check } from "lucide-react";
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { checkGroups, checkGroupsOf, checkLevelOf } from "@/lib/quran";
import { setAside } from "../aside";
import { currentTab } from "../backup/tabs";
import { Segmented } from "../segmented";
import type { SettingId } from "../settings-catalog";
import { ReaderSwitch } from "../switch";
import { canVibrate } from "./chime";
import {
  type Action,
  type PageResult,
  type Result,
  record,
  type Training,
  training,
} from "./progress";

const colors = ["orange", "blue", "green", "gray"] as const;
export type Color = (typeof colors)[number];
export type Preferences = Training & {
  color: Color;
  byWord: boolean;
  /**
   * The pace of the automatic reveal, which the mode no longer has. It is still read, checked and saved: a stored
   * preference or a backup that holds it must load, and a backup made here must still carry it: the backup format
   * shared with the Android and iOS apps has the field (backup/convert.ts).
   */
  seconds: number;
  comparisons?: Record<string, string>;
  marks: Record<number, { page: number; color: Color }>;
  /** No faint line under a hidden word: together the lines tell how long the ayah is. Absent in older stores. */
  hideGuides?: boolean;
  /** No marker at the end of an ayah that is still hidden: it tells where the ayah ends, and its number. */
  hideNumbers?: boolean;
  /** «وضع المعلّم»: a take stops at a missed word until the reader goes back to it. Absent in older stores. */
  teacher?: boolean;
  /** The phone vibrates at a mistake in the words, and where the teacher stops; on until it is turned off. */
  vibration?: boolean;
};

export const practiceKey = "aywabayan.practice";
export const defaults: Preferences = { color: "orange", byWord: false, seconds: 1, marks: {} };

const size = (value: unknown) => Object.keys(value ?? {}).length;

/**
 * What the stored text [raw] holds. A part of it that cannot be read is left out, and it is not `whole` then: the sync
 * must not take what is missing for deleted.
 */
export function readPractice(raw: string): { preferences: Preferences; whole: boolean } {
  try {
    const p: Preferences = JSON.parse(raw);
    const { reports, pages, comparisons } = p;
    const parsed = training.safeParse(p);
    delete p.items;
    delete p.reports;
    delete p.plan;
    delete p.checks;
    delete p.pages;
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
      return {
        preferences: p,
        whole:
          parsed.success &&
          size(p.reports) === size(reports) &&
          size(p.pages) === size(pages) &&
          size(p.comparisons) === size(comparisons),
      };
  } catch {
    // No JSON, or not of this store.
  }
  return { preferences: defaults, whole: false };
}

/**
 * The preferences in hand and the text they were read from: another text in the store means another tab or the sync
 * wrote since, whether or not a screen was listening. The same text gives the same object, so the revealed words stay
 * in place when Settings opens over the exercise.
 */
let held: { preferences: Preferences; text: string | null } | undefined;
/** The options as they are now, for what happens outside a render. */
export function practicePreferences() {
  return snapshot();
}
function snapshot() {
  let text: string | null;
  try {
    text = localStorage.getItem(practiceKey);
  } catch {
    // An unavailable store should still allow practice in memory.
    held ??= { preferences: defaults, text: null };
    return held.preferences;
  }
  if (!held || held.text !== text)
    held = { preferences: text ? readPractice(text).preferences : defaults, text };
  return held.preferences;
}
function subscribe(notify: () => void) {
  function sync(event: StorageEvent) {
    if (event.key === null || event.key === practiceKey) notify();
  }
  window.addEventListener("storage", sync);
  window.addEventListener(practiceKey, notify);
  return () => {
    window.removeEventListener("storage", sync);
    window.removeEventListener(practiceKey, notify);
  };
}

function update(changes: Partial<Preferences>) {
  const next = { ...snapshot(), ...changes };
  let saved = true;
  let text = held?.text ?? null;
  try {
    if (!currentTab()) return false;
    const stored = localStorage.getItem(practiceKey);
    if (stored && !readPractice(stored).whole) setAside(practiceKey, "record");
    const written = JSON.stringify(next);
    localStorage.setItem(practiceKey, written);
    text = written;
  } catch {
    // Report history drives the Save button. Keep a failed save retryable while other settings work in memory.
    if (changes.reports) return false;
    saved = false;
  }
  held = { preferences: next, text };
  window.dispatchEvent(new Event(practiceKey));
  return saved;
}

/** Records [action] on [keys], printed words or, with word zero, whole ayahs; false when it could not be kept. */
export function track(action: Action, ...keys: number[]) {
  return update({ items: record(snapshot().items, action, keys) });
}

export function usePracticeSettings() {
  const options = useSyncExternalStore(subscribe, snapshot, () => defaults);
  function mark(key: number, page: number, color?: Color) {
    const marks = { ...snapshot().marks };
    if (color) marks[key] = { page, color };
    else delete marks[key];
    const items = { ...snapshot().items };
    const id = Math.floor(key / 1000);
    if (color && items[id]?.mastered) items[id] = { ...items[id], mastered: false };
    update({ marks, items });
  }
  /**
   * What a take leaves by itself: how its [pages] went, and [result] in the place of its saved copy when there is
   * one. Done again as the reader dismisses a note; a page recited again since then keeps its later result.
   */
  function settle(result: Result, pages: Record<number, PageResult>) {
    const { pages: prior = {}, reports } = snapshot();
    const mine = Object.entries(pages).filter(([n, { at }]) => (prior[Number(n)]?.at ?? 0) <= at);
    const changes: Partial<Preferences> = {};
    if (mine.length) changes.pages = { ...prior, ...Object.fromEntries(mine) };
    if (reports?.some((r) => r.date === result.date))
      changes.reports = reports.map((r) => (r.date === result.date ? result : r));
    if (changes.pages || changes.reports) update(changes);
  }
  return { ...options, update, mark, track, settle };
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

const levels = ["easy", "normal", "strict"] as const;
type Group = "letters" | "vowels" | "madd" | "tafkheem" | "ghunna" | "qalqalah";

/** «مستوى التحقّق»: three ready choices of what a take checks, and the choices themselves under them. */
function Checks() {
  const { checks = [], update } = usePracticeSettings();
  const t = useTranslations("Practice");
  const level = levels.find((level) => level === checkLevelOf(checks));
  const groups = checkGroups() as Group[];
  return (
    <div className="column py-3" data-setting="CHECKING">
      <div>
        {t("checks")}
        <p className="text-sm text-muted-foreground">{t(`checksSummary.${level ?? "own"}`)}</p>
      </div>
      <Segmented
        label={t("checks")}
        className="even"
        value={level}
        choices={levels.map((value) => ({ value, label: t(`level.${value}`) }))}
        onChange={(level) => update({ checks: checkGroupsOf(level) })}
      />
      {/* biome-ignore lint/a11y/useSemanticElements: a fieldset would need its legend, which the row shows already. */}
      <div role="group" aria-label={t("checks")} className="flex flex-wrap gap-2">
        {groups.map((group) => (
          <button
            key={group}
            type="button"
            className="check-chip"
            aria-pressed={checks.includes(group)}
            onClick={() =>
              update({
                checks: groups.filter((g) => checks.includes(g) !== (g === group)),
              })
            }
          >
            {checks.includes(group) && <Check aria-hidden size={16} />}
            {t(`group.${group}`)}
          </button>
        ))}
      </div>
      <p className="text-sm text-muted-foreground">{t("checksTrial")}</p>
    </div>
  );
}

/** Two groups, each under its name: what stays hidden while reading from memory, then what a take listens for. */
export function PracticeSettings() {
  const { color, byWord, hideGuides, hideNumbers, teacher, vibration, update } =
    usePracticeSettings();
  const t = useTranslations("Practice");
  const s = useTranslations("Settings");
  const option = (
    name: "byWord" | "hideGuides" | "hideNumbers" | "teacher" | "vibration",
    on: boolean | undefined,
    setting: SettingId,
  ) => (
    <label
      className="flex cursor-pointer items-center justify-between gap-3 py-3"
      data-setting={setting}
    >
      <span>
        {t(name)}
        <span className="block text-sm text-muted-foreground">{t(`${name}Summary`)}</span>
      </span>
      <ReaderSwitch checked={on === true} onChange={(value) => update({ [name]: value })} />
    </label>
  );
  return (
    <>
      <h3>{s("hiding")}</h3>
      <div className="settings-group">
        <div
          className="flex flex-wrap items-center justify-between gap-2 py-3"
          data-setting="MARK_COLOR"
        >
          {t("defaultColor")}
          <div className="flex">
            <Swatches chosen={color} choose={(color) => update({ color })} />
          </div>
        </div>
        {option("byWord", byWord, "WORD_BY_WORD")}
        {option("hideGuides", hideGuides, "HIDE_GUIDES")}
        {option("hideNumbers", hideNumbers, "HIDE_NUMBERS")}
      </div>
      <h3>{t("recite")}</h3>
      <div className="settings-group">
        {option("teacher", teacher, "TEACHER")}
        {canVibrate() && option("vibration", vibration !== false, "VIBRATION")}
        <Checks />
      </div>
    </>
  );
}
