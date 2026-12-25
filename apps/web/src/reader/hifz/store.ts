import { useTranslations } from "next-intl";
import { useEffect, useMemo, useState, useSyncExternalStore } from "react";
import {
  emptyHifz,
  type HifzBook,
  type HifzUnitInfo,
  hifzTest,
  hifzUnits,
  juzPages,
  pageStanding,
  readHifz,
  seededHifz,
} from "@/lib/quran";
import { currentTab } from "../backup/tabs";
import { notify } from "../notice";
import type { PageResult } from "../practice/progress";
import { practicePreferences, track } from "../practice/settings";
import type { Answer, Command, HifzRecord, Request, Test, TestKind, View } from "./model";

/**
 * The record of memorization in the browser. It has a key of its own, apart from the options of memorization: it is
 * the one thing here a reader cannot make again. A text that cannot be read is copied aside before anything is
 * written in its place.
 */
export const hifzKey = "aywabayan.hifz";
export const unreadableKey = `${hifzKey}.unreadable`;

/** Days since 1970-01-01 by the reader's own calendar, across daylight saving too. */
export function dayNumber(date = new Date()) {
  return Date.UTC(date.getFullYear(), date.getMonth(), date.getDate()) / 86400000;
}

/** The first record: what the reader recited whole before there was one. */
export function seedFrom(pages: Record<number, PageResult> = {}) {
  const rows = Object.entries(pages);
  return seededHifz(
    rows.map(([page]) => Number(page)),
    rows.map(([, { at }]) => at),
    rows.map(([, { at }]) => dayNumber(new Date(at))),
    rows.map(([, { words, mistakes, hints }]) => pageStanding(words, mistakes, hints)),
    rows.map(([, { mistakes, hints }]) => mistakes + hints),
  );
}

/**
 * The book in hand and the text it was read from: another text in the store means another tab wrote since. A [seed] is
 * what there would be to start a record from, and no record yet.
 */
let held: { book: HifzBook; text: string | null; pages?: unknown; seed?: boolean } | undefined;

function latest(): HifzBook {
  let text: string | null;
  try {
    text = localStorage.getItem(hifzKey);
  } catch {
    // Storage disabled: the record lasts as long as the page.
    held ??= { book: emptyHifz(), text: null };
    return held.book;
  }
  const { pages } = practicePreferences();
  // Until there is a record, a page recited meanwhile belongs to its seed.
  if (held && held.text === text && (text !== null || held.pages === pages)) return held.book;
  const read = text === null ? null : readHifz(text);
  held = { book: read ?? seedFrom(pages), text, pages, seed: !read };
  return held.book;
}

/** The record of a reader who memorized something; `undefined` for one who keeps none, whose screens stay as they are. */
export function memorizedBook(): HifzBook | undefined {
  const book = latest();
  return held?.seed || book.nothingMemorized ? undefined : book;
}

/** Never over a text no version could read: a later one may. */
export function keepUnreadable() {
  const text = localStorage.getItem(hifzKey);
  if (text === null || readHifz(text)) return;
  const taken = localStorage.getItem(unreadableKey);
  if (taken === text) return;
  localStorage.setItem(taken === null ? unreadableKey : `${unreadableKey}.${Date.now()}`, text);
}

/** Applies [commands] to the record as it is stored now, whoever wrote it last. False when it could not be kept. */
export function sendHifz(...commands: Command[]) {
  const today = dayNumber();
  let saved = true;
  let book = latest();
  for (const command of commands) book = book.after(JSON.stringify(command), today);
  try {
    if (!currentTab()) return false;
    keepUnreadable();
    const text = book.stored();
    localStorage.setItem(hifzKey, text);
    held = { book, text };
  } catch {
    // The page goes on with it; the stored one stays as it was.
    held = { book, text: held?.text ?? null, pages: held?.pages };
    saved = false;
  }
  window.dispatchEvent(new Event(hifzKey));
  return saved;
}

/**
 * Keeps a finished [test], after the commands [before] it, and puts every ayah missed in it in the weak spots, as if
 * the reader had confirmed it: «راجع مواضع ضعفي» asks for it again, even one marked «أتقنته» earlier. The record alone
 * counts the miss against the page. Kept twice, neither changes. False when one of them could not be kept.
 */
export function keepTest(test: Test, ...before: Command[]) {
  const saved = sendHifz(...before, { type: "test", test });
  const missed = test.missed.map((id) => {
    const [surah = 0, ayah = 0] = id.split(":").map(Number);
    return (surah * 1000 + ayah) * 1000;
  });
  return (!missed.length || track("confirm", ...missed)) && saved;
}

export function subscribeHifz(notify: () => void) {
  function sync(event: StorageEvent) {
    if (event.key === null || event.key === hifzKey) notify();
  }
  window.addEventListener("storage", sync);
  window.addEventListener(hifzKey, notify);
  return () => {
    window.removeEventListener("storage", sync);
    window.removeEventListener(hifzKey, notify);
  };
}

/** Today's number; it follows a page left open past midnight. */
export function useToday() {
  const [today, setToday] = useState(dayNumber);
  useEffect(() => {
    const id = window.setInterval(() => setToday(dayNumber()), 30000);
    return () => clearInterval(id);
  }, []);
  return today;
}

/** The record as it is now, for what happens outside a render. */
export function hifzRecord(today = dayNumber()): HifzRecord {
  return JSON.parse(latest().on(today).record());
}

/** [keep], telling the reader when it could not be kept. */
function useKept<T extends unknown[]>(keep: (...what: T) => boolean) {
  const t = useTranslations("Navigation");
  return (...what: T) => {
    const saved = keep(...what);
    if (!saved) notify(t("storageError"));
    return saved;
  };
}
export const useSendHifz = () => useKept(sendHifz);
export const useKeepTest = () => useKept(keepTest);

/** [memorizedBook], as it changes. */
export const useMemorizedBook = () =>
  useSyncExternalStore(subscribeHifz, memorizedBook, () => undefined);

/** Whether the counts are hidden: all a page of the mushaf asks of the record, which it must not work out each turn. */
export const useQuiet = () =>
  useSyncExternalStore(
    subscribeHifz,
    () => latest().quiet,
    () => false,
  );

export function useHifz() {
  const send = useSendHifz();
  const today = useToday();
  const stored = useSyncExternalStore(subscribeHifz, latest, emptyHifz);
  const { book, record, view } = useMemo(() => {
    const book = stored.on(today);
    return {
      book,
      record: JSON.parse(book.record()) as HifzRecord,
      view: JSON.parse(book.view(today)) as View,
    };
  }, [stored, today]);
  return { book, record, view, today, send };
}

export interface UnitInfo
  extends Pick<HifzUnitInfo, "page" | "surah" | "firstAyah" | "lastAyah" | "lines"> {
  id: number;
}
let units: UnitInfo[] | undefined;
/** Every part of a page that belongs to one surah, by its id. */
export function allUnits(): readonly UnitInfo[] {
  units ??= hifzUnits().map(({ page, surah, firstAyah, lastAyah, lines }, id) => ({
    id,
    page,
    surah,
    firstAyah,
    lastAyah,
    lines,
  }));
  return units;
}

export const unitsOfPages = (first: number, last = first) =>
  allUnits().filter(({ page }) => page >= first && page <= last);

export const unitOfAyah = (surah: number, ayah: number) =>
  allUnits().find((u) => u.surah === surah && ayah >= u.firstAyah && ayah <= u.lastAyah);

export function pagesOfJuz(juz: number): [first: number, last: number] {
  const [first = 1, last = 604] = juzPages(juz);
  return [first, last];
}
export const juzs = Array.from({ length: 30 }, (_, i) => i + 1);

export function scoreTest(
  kind: TestKind,
  request: Request,
  answers: Answer[],
  marking?: { prompt: number; opening: number },
): Test {
  return JSON.parse(
    hifzTest(
      kind,
      JSON.stringify(request),
      JSON.stringify(answers),
      Date.now(),
      dayNumber(),
      marking ? JSON.stringify(marking) : null,
    ),
  );
}
