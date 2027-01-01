/**
 * The web keeps references as base-1000 numbers and books as local ids. Only the portable forms cross
 * this boundary. shared/core's BackupJson checks both directions, including snapshots used for undo.
 */
import {
  backupSourceOfBook,
  bookOfBackupSource,
  checkGroups,
  readBackup,
  readHifz,
  readWird,
  surahCount,
} from "@/lib/quran";
import type { Annotation } from "../annotations/store";
import { favoriteKeys, readFavorites } from "../listening/favorites";
import type { Shuffle } from "../listening/player";
import { defaultSlots, type Reading, type Saved, type Slot } from "../navigation/library";
import { defaultOrnaments, type Ornaments, toOrnaments } from "../ornaments";
import { pageTimeKey } from "../place";
import { reportNote, warningKinds } from "../practice/metrics";
import { type PageResult, type Training, training } from "../practice/progress";
import { defaults, type Preferences } from "../practice/settings";
import { parseOptions } from "../share/options";
import { ayahId, pack, pairId, savedPairId, wordId } from "../similar/ids";
import { type Focus, toFocus } from "../tajweed/layout";
import { wirdKey } from "../wird/present";

type PageBackup = PageResult & { page: number };

/** A book the file cannot name (one no longer offered) leaves its rows out, as on the phones. */
const source = (book: number) => backupSourceOfBook(book) ?? null;
function place({ key, page, book, at }: Saved) {
  return { ayah: ayahId(key), page, source: book === undefined ? null : source(book), at };
}
const named = (row: { book?: number }) => row.book === undefined || source(row.book) !== null;

// The rows of the library and of the annotations one by one, for the sync with the reader's account as well
// (src/account/spaces.ts): its rows are the backup's.
export const slotOut = ({ color, name, placed }: Slot) => ({
  color,
  name: name || null,
  placed: placed ? place(placed) : null,
});
export const savedOut = (rows: Saved[]) =>
  rows.filter(named).map((row) => {
    const { at, ...location } = place(row);
    return { ...location, updatedAt: at, note: row.note ?? null };
  });
export const annotationsOut = (rows: Annotation[]) =>
  rows.filter(named).map(({ book, key, ...row }) => ({
    ...row,
    source: source(book) as string,
    ayah: ayahId(key),
  }));

/** The web's number of a book; `null` for one it cannot show, whose rows it leaves out. */
const bookIn = (id: string) => bookOfBackupSource(id) ?? null;
/** A place back in the web's numbers, or `null` on a book it cannot show. */
export function placeIn(
  { ayah, page, source, at }: ReturnType<typeof place>,
  bookOf = bookIn,
): Saved | null {
  const row = { key: pack(ayah), page, at };
  if (source === null) return row;
  const book = bookOf(source);
  return book === null ? null : { ...row, book };
}
export function savedIn(
  { updatedAt, note, ...location }: ReturnType<typeof savedOut>[number],
  bookOf = bookIn,
): Saved | null {
  const row = placeIn({ ...location, at: updatedAt }, bookOf);
  return row && { ...row, note: note ?? undefined };
}
export function annotationIn(
  { source, ayah, ...row }: ReturnType<typeof annotationsOut>[number],
  bookOf = bookIn,
): Annotation | null {
  const book = bookOf(source);
  return book === null ? null : { ...row, key: pack(ayah), book };
}

/**
 * A record of shared/core, «حفظي»'s or «وردي»'s, as its own reader writes it again, or `null` for none or one it cannot
 * read. It is carried as it is: nothing else here knows what is in it.
 */
function carried(
  text: string | null,
  read: (text: string) => { stored(): string } | null | undefined,
) {
  return JSON.parse((text && read(text)?.stored()) || "null") as Record<string, unknown> | null;
}

function memorization(p: Preferences, record: string | null) {
  const { plan, items, reports, checks = [], pages = {} } = training.parse(p);
  const peeks: Record<string, number> = {};
  const retries: Record<string, number> = {};
  const confirmed: string[] = [];
  const mastered: string[] = [];
  for (const [key, item] of Object.entries(items ?? {})) {
    const id = ayahId(Number(key));
    for (const [word, n] of Object.entries(item.peeks ?? {})) peeks[`${id}:${word}`] = n;
    if (item.retries !== undefined) retries[id] = item.retries;
    for (const word of item.confirmed ?? []) confirmed.push(word ? `${id}:${word}` : id);
    if (item.mastered) mastered.push(id);
  }
  return {
    tenths: Math.round(p.seconds * 10),
    defaultColor: p.color,
    byWord: p.byWord,
    // What the apps had before the groups, for one that still knows nothing else.
    pronunciation: (checks.length > 0) as boolean | null,
    checks: checks as string[] | null,
    // Left out when there is none, or none that can be read: whoever imports the file starts it from the pages.
    hifz: carried(record, readHifz),
    pages: Object.entries(pages).map(([page, result]) => ({
      page: Number(page),
      ...result,
    })) as PageBackup[] | null,
    hideGuides: p.hideGuides === true,
    hideNumbers: p.hideNumbers === true,
    teacher: p.teacher === true,
    vibration: p.vibration !== false,
    marks: Object.fromEntries(Object.entries(p.marks).map(([key, m]) => [wordId(Number(key)), m])),
    comparisons: Object.fromEntries(
      Object.entries(p.comparisons ?? {}).map(([pair, text]) => [pairId(pair), text]),
    ),
    dailyPlan: plan
      ? {
          startPage: plan.start,
          startDay: plan.since,
          fresh: plan.fresh,
          near: plan.near,
          far: plan.far,
          checkedDay: plan.day,
          checked: plan.done,
        }
      : null,
    review: { peeks, retries, confirmed, mastered },
    reports: (reports ?? []).map((r) => ({
      timestamp: r.date,
      first: r.first ? ayahId(r.first) : null,
      range:
        r.surah && r.fromAyah && r.toAyah
          ? { surah: r.surah, fromAyah: r.fromAyah, toAyah: r.toAyah }
          : null,
      seconds: r.seconds,
      ayahs: r.verses,
      hints: r.hints,
      warnings: r.notes.map(({ key, kind, reason, ...note }) => ({
        word: wordId(key),
        kind: kind ?? warningKinds[reason],
        expected: note.expected ?? null,
        heard: note.heard ?? null,
        madd: note.madd ?? null,
        held: note.held ?? null,
      })),
      ambiguous: r.similar.map(ayahId),
    })),
  };
}

/** What a take checked besides the words; a file made before the groups only says whether it did, and then all. */
function checksOf({ checks, pronunciation }: ReturnType<typeof memorization>) {
  const groups = checks ?? (pronunciation ? checkGroups() : []);
  return groups.length ? groups : undefined;
}

function practice(m: ReturnType<typeof memorization>): Preferences {
  const { dailyPlan: plan, review } = m;
  type Item = NonNullable<Training["items"]>[string];
  const items: Record<string, Item> = {};
  function item(id: string): Item {
    const key = pack(id);
    items[key] ??= {};
    return items[key];
  }
  for (const [id, n] of Object.entries(review.peeks)) {
    const at = id.lastIndexOf(":");
    const row = item(id.slice(0, at));
    row.peeks ??= {};
    row.peeks[id.slice(at + 1)] = n;
  }
  for (const [id, n] of Object.entries(review.retries)) item(id).retries = n;
  for (const id of review.confirmed) {
    const [s, a, w] = id.split(":");
    const row = item(`${s}:${a}`);
    row.confirmed ??= [];
    row.confirmed.push(Number(w ?? 0));
  }
  for (const id of review.mastered) item(id).mastered = true;
  return {
    seconds: m.tenths / 10,
    color: m.defaultColor,
    byWord: m.byWord,
    // `null` in a file made before the options.
    hideGuides: m.hideGuides || undefined,
    hideNumbers: m.hideNumbers || undefined,
    teacher: m.teacher || undefined,
    // On unless the file says otherwise, as in the store.
    vibration: m.vibration === false ? false : undefined,
    checks: checksOf(m),
    pages: m.pages?.length
      ? Object.fromEntries(m.pages.map(({ page, ...result }) => [page, result]))
      : undefined,
    marks: Object.fromEntries(Object.entries(m.marks).map(([id, mark]) => [pack(id), mark])),
    comparisons: Object.fromEntries(
      Object.entries(m.comparisons).map(([pair, text]) => [savedPairId(pair), text]),
    ),
    plan: plan
      ? {
          start: plan.startPage,
          since: plan.startDay,
          fresh: plan.fresh,
          near: plan.near,
          far: plan.far,
          day: plan.checkedDay,
          done: plan.checked,
        }
      : undefined,
    items,
    reports: m.reports.map((r) => ({
      date: r.timestamp,
      first: r.first ? pack(r.first) : undefined,
      ...r.range,
      seconds: r.seconds,
      verses: r.ayahs,
      hints: r.hints,
      notes: r.warnings.map(({ word, kind, expected, heard, madd, held }) => ({
        ...reportNote(pack(word), kind),
        expected: expected ?? undefined,
        heard: heard ?? undefined,
        madd: madd ?? undefined,
        held: held ?? undefined,
      })),
      similar: r.ambiguous.map(pack),
    })),
  };
}

/** What the exercises left, without their options: the part of the practice store that is synced (`SyncPractice`). */
export function exercisesOut(p: Preferences) {
  const { marks, comparisons, pages, reports, review } = memorization(p, null);
  return { marks, comparisons, pages: pages ?? [], reports, review };
}
export function withExercises(
  p: Preferences,
  exercises: ReturnType<typeof exercisesOut>,
): Preferences {
  const { marks, comparisons, pages, reports, items } = practice({
    ...memorization(p, null),
    ...exercises,
  });
  return { ...p, marks, comparisons, pages, reports, items };
}

export interface Downloads {
  tafsirs: string[];
  reciters: string[];
}
const surahs = Array.from({ length: surahCount }, (_, i) => i + 1);

export function collect(
  get: (key: string) => string | null,
  annotations: Annotation[],
  downloads: Downloads,
) {
  function json<T>(key: string, fallback: T): T {
    const raw = get(`aywabayan.${key}`);
    return raw === null ? fallback : JSON.parse(raw);
  }
  function number(key: string) {
    const value = get(key);
    return value === null ? null : Number(value);
  }
  const selection = json<{ books: number[] } | null>("tafsir", null);
  const sharing = parseOptions(get("aywabayan.share"));
  const positions: Record<string, number> = {};
  for (const s of surahs) {
    const ayah = number(`listening-ayah-${s}`);
    if (ayah !== null) positions[s] = ayah;
  }
  const scene = get("listening-scene");
  const shuffle = get("listening-shuffle");
  return {
    format: "aywabayan-backup",
    version: 1,
    exportedAt: Date.now(),
    source: "web" as "web" | "android" | "ios",
    bookmarks: json("bookmarks", defaultSlots).map(slotOut),
    saved: savedOut(json<Saved[]>("saved", [])),
    annotations: annotationsOut(annotations),
    reading: {
      lastPage: number("reader-page"),
      mode: get("reader-mode") ?? "reading",
      history: json<Reading[]>("history", []).map(({ start, page, at }) => ({
        startPage: start,
        page,
        updatedAt: at,
      })),
      // Left out when there is none, or none that can be read.
      wird: carried(get(wirdKey), readWird),
    },
    memorization: memorization(json("practice", defaults), get("aywabayan.hifz")),
    listening: {
      surah: number("listening-surah"),
      positions,
      reciter: get("listening-reader"),
      speed: Math.round((number("listening-speed") ?? 1) * 100),
      background: scene === "sky" || scene === "pattern" || scene === "ink" ? scene : "surah",
      // `null` in a file made before the choice, which had none.
      shuffle: (shuffle === "surah" || shuffle === "reciter" || shuffle === "all"
        ? shuffle
        : "off") as Shuffle | null,
      // `null` in a file made before a voice could be starred.
      favoriteReciters: readFavorites(get(favoriteKeys.reciters)) as string[] | null,
      favoriteExcerpts: readFavorites(get(favoriteKeys.excerpts)) as string[] | null,
      favoriteRadio: readFavorites(get(favoriteKeys.radio)) as string[] | null,
    },
    display: {
      theme: get("theme") ?? "system",
      blackBackground: get("reader-black") === "1",
      // `null` in a file made before the choice, which had the cream page.
      whiteBackground: (get("reader-white") === "1") as boolean | null,
      // `null` in a file made before the choice, which left the page in the colour of «السمة».
      creamBackground: (get("reader-cream") === "1") as boolean | null,
      // `null` in a file made before the choice, which leaves it to the default.
      ornaments: toOrnaments(get("reader-ornaments")) as Ornaments | null,
      // `null` in a file made before the choice, which leaves every rule in colour.
      tajweedFocus: toFocus(get("reader-tajweed-focus")) as Focus | null,
      topicSections: get("reader-topics") === "1",
      // `null` in a file made before the choice, which had no such lines.
      similarMarks: (get("reader-similarMarks") === "1") as boolean | null,
      // `null` in a file made before the choice, which leaves the lines to what is memorized.
      similarEverywhere: (get("reader-similarEverywhere") === "1") as boolean | null,
      textMushafScale: number("reader-textScale") ?? 1,
      tafsirTextScale: number("reader-tafsirScale") ?? 1,
      verticalScroll: get("reader-vertical") !== "0",
      compactSpread: null as boolean | null,
      keepAwake: get("reader-wake") === "1",
      tafsirSelection: selection?.books.map(source).filter((id) => id !== null) ?? null,
    },
    sharing: { ...sharing, tafsir: sharing.tafsir === null ? null : source(sharing.tafsir) },
    downloads,
  };
}

export type Backup = ReturnType<typeof collect>;

export function checked(text: string) {
  const { json, problem } = readBackup(text);
  if (json == null) throw new Error(problem ?? "damaged");
  return { json, backup: JSON.parse(json) as Backup };
}

/** Include absent keys in the replacement: a position from the previous reader must not survive. */
export function restore(backup: Backup, undoing = false) {
  const { reading, listening, display, sharing } = backup;
  let skipped = 0;
  function bookOf(id: string) {
    const book = bookIn(id);
    if (book === null) skipped++;
    return book;
  }
  const slots: Slot[] = backup.bookmarks.flatMap(({ color, name, placed }, id) => {
    const slot = { id, color, name: name ?? "" };
    if (!placed) return [slot];
    const row = placeIn(placed, bookOf);
    return row ? [{ ...slot, placed: row }] : [];
  });
  const rows = backup.saved.flatMap((row) => savedIn(row, bookOf) ?? []);
  const annotations = backup.annotations.flatMap((row) => annotationIn(row, bookOf) ?? []);
  const books = display.tafsirSelection?.map(bookOf).filter((n) => n !== null);
  const local: Record<string, string | null> = {
    "aywabayan.bookmarks": JSON.stringify(slots),
    "aywabayan.saved": JSON.stringify(rows),
    "aywabayan.history": JSON.stringify(
      reading.history.map(({ startPage, page, updatedAt }) => ({
        start: startPage,
        page,
        at: updatedAt,
      })),
    ),
    "reader-page": reading.lastPage?.toString() ?? null,
    // When the reader was there, which the sync compares: the file only says it of the sessions.
    [pageTimeKey]: reading.lastPage
      ? String(reading.history[0]?.updatedAt ?? backup.exportedAt)
      : null,
    "reader-mode": reading.mode,
    "reader-session": null,
    "aywabayan.practice": JSON.stringify(practice(backup.memorization)),
    // Without one (an older file) the record starts again from the pages, not from what this browser had.
    "aywabayan.hifz": backup.memorization.hifz ? JSON.stringify(backup.memorization.hifz) : null,
    "listening-surah": listening.surah?.toString() ?? null,
    "listening-reader": listening.reciter,
    "listening-speed": String(listening.speed / 100),
    "listening-scene": listening.background,
    "listening-shuffle": listening.shuffle,
    theme: display.theme,
    "reader-black": display.blackBackground ? "1" : "0",
    "reader-white": display.whiteBackground ? "1" : "0",
    "reader-cream": display.creamBackground ? "1" : "0",
    "reader-ornaments": display.ornaments ?? defaultOrnaments,
    "reader-tajweed-focus": display.tajweedFocus ?? "all",
    "reader-topics": display.topicSections ? "1" : "0",
    "reader-similarMarks": display.similarMarks ? "1" : "0",
    "reader-similarEverywhere": display.similarEverywhere ? "1" : "0",
    "reader-textScale": String(display.textMushafScale),
    "reader-tafsirScale": String(display.tafsirTextScale),
    "reader-vertical": display.verticalScroll ? "1" : "0",
    "reader-wake": display.keepAwake ? "1" : "0",
    "aywabayan.tafsir": books ? JSON.stringify({ books }) : null,
    "aywabayan.share": JSON.stringify({
      ...sharing,
      tafsir: sharing.tafsir === null ? null : bookOf(sharing.tafsir),
    }),
  };
  // A file without the record (of an app before «وردي», or of a reader without one) leaves this browser's own alone.
  // An empty one says as little, but in the copy an import can be undone with it is a browser that had none.
  if (reading.wird && Object.keys(reading.wird).length > 0)
    local[wirdKey] = JSON.stringify(reading.wird);
  else if (reading.wird && undoing) local[wirdKey] = null;
  // Neither does a file made before a voice could be starred: emptied here, the lists would go from the account too.
  for (const [kind, ids] of [
    ["reciters", listening.favoriteReciters],
    ["excerpts", listening.favoriteExcerpts],
    ["radio", listening.favoriteRadio],
  ] as const)
    if (ids) local[favoriteKeys[kind]] = JSON.stringify(ids);
  for (const s of surahs) local[`listening-ayah-${s}`] = listening.positions[s]?.toString() ?? null;
  return { local, annotations, skipped };
}
