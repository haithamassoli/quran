import { useMemo, useSyncExternalStore } from "react";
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
import { dayNumber, useToday } from "../days";
import type { PageResult } from "../practice/progress";
import { practicePreferences, track } from "../practice/settings";
import { recordStore, useKept } from "../record";
import { pack } from "../similar/ids";
import { subscribeTo } from "../stored";
import type { Answer, Command, HifzRecord, Marking, Request, Test, TestKind, View } from "./model";
import { hifzKey } from "./present";

/** The first record: what the reader recited whole before there was one. */
function seedFrom(pages: Record<number, PageResult> = {}) {
  const rows = Object.entries(pages);
  return seededHifz(
    rows.map(([page]) => Number(page)),
    rows.map(([, { at }]) => at),
    rows.map(([, { at }]) => dayNumber(new Date(at))),
    rows.map(([, { words, mistakes, hints }]) => pageStanding(words, mistakes, hints)),
    rows.map(([, { mistakes, hints }]) => mistakes + hints),
  );
}

// The record of memorization in the browser (record.ts). Until there is one, a page recited meanwhile belongs to its seed.
const store = recordStore(hifzKey, readHifz, seedFrom, () => practicePreferences().pages);
export const { keepUnreadable } = store;
/** The book as it is now, for what happens outside a render. */
export const hifzBook = store.latest;
export const sendHifz: (...commands: Command[]) => boolean = store.send;
export const subscribeHifz = subscribeTo(hifzKey);

/** The record of a reader who memorized something; `undefined` for one who keeps none, whose screens stay as they are. */
export function memorizedBook(): HifzBook | undefined {
  const book = store.kept();
  return book?.nothingMemorized ? undefined : book;
}

/**
 * Keeps a finished [test], after the commands [before] it, and puts every ayah missed in it in the weak spots, as if
 * the reader had confirmed it: «راجع مواضع ضعفي» asks for it again, even one marked «أتقنته» earlier. The record alone
 * counts the miss against the page. Kept twice, neither changes. False when one of them could not be kept.
 */
export function keepTest(test: Test, ...before: Command[]) {
  const saved = sendHifz(...before, { type: "test", test });
  // Word zero is the whole ayah.
  const missed = test.missed.map((id) => pack(id) * 1000);
  return (!missed.length || track("confirm", ...missed)) && saved;
}

/** The record as it is now, for what happens outside a render. */
export function hifzRecord(today = dayNumber()): HifzRecord {
  return JSON.parse(store.latest().on(today).record());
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
    () => store.latest().quiet,
    () => false,
  );

/** What the screens show of the record [stored] on the day [today]. */
function workOut(stored: HifzBook, today: number) {
  const book = stored.on(today);
  return {
    book,
    record: JSON.parse(book.record()) as HifzRecord,
    view: JSON.parse(book.view(today)) as View,
    /** The test before [test] that asked about the same thing, to set its score beside. */
    testBefore: (test: Test): Test | undefined =>
      JSON.parse(book.previousTest(JSON.stringify(test)) ?? "null") ?? undefined,
  };
}
let last: { stored: HifzBook; today: number; shown: ReturnType<typeof workOut> } | undefined;

/** [workOut], once for all the screens and kept while they are closed: a book never changes, another takes its place. */
export function shownOf(stored: HifzBook, today: number) {
  if (last?.stored !== stored || last.today !== today)
    last = { stored, today, shown: workOut(stored, today) };
  return last.shown;
}

export function useHifz() {
  const send = useSendHifz();
  const today = useToday();
  const stored = useSyncExternalStore(subscribeHifz, store.latest, emptyHifz);
  const shown = useMemo(() => shownOf(stored, today), [stored, today]);
  return { ...shown, today, send };
}
export type Hifz = ReturnType<typeof useHifz>;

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

/** The part of a page the ayah [key] is in, by the web's numbers. */
export function unitOfAyah(key: number) {
  const surah = Math.floor(key / 1000);
  const ayah = key % 1000;
  return allUnits().find((u) => u.surah === surah && ayah >= u.firstAyah && ayah <= u.lastAyah);
}
export const pageOfAyah = (key: number) => unitOfAyah(key)?.page ?? 1;

export function pagesOfJuz(juz: number): [first: number, last: number] {
  const [first = 1, last = 604] = juzPages(juz);
  return [first, last];
}
export const juzs = Array.from({ length: 30 }, (_, i) => i + 1);

export function scoreTest(
  kind: TestKind,
  request: Request,
  answers: Answer[],
  marking?: Marking,
  name?: string,
): Test {
  return JSON.parse(
    hifzTest(
      kind,
      JSON.stringify(request),
      JSON.stringify(answers),
      Date.now(),
      dayNumber(),
      marking ? JSON.stringify(marking) : null,
      name ?? null,
    ),
  );
}
