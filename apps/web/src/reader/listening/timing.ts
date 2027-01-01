import { type AyahSpan, spansFromStarts, type TimingKind } from "@/lib/quran";

/**
 * Reads the timings of one surah file into one span per ayah, by the rules of the native reader
 * (shared/data/src/commonMain/kotlin/listening/RecitationTiming.kt, `parseTiming`): change both together.
 *
 * Wahy's own alignment (`wahy`: `{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; the
 * others also give where the last one ends: Quran.com's (`qurancom`: `{"ayas":[[ayah,start,end,…],…]}`), MP3Quran's
 * (`mp3quran`: `{"data":{"ayahs":[[ayah,start,end],…]}}`, or `[{"ayah":…,"start_time":…,"end_time":…},…]` from its
 * former API and in browsers that kept it) and Itqan's (`itqan`:
 * `{"results":[{"ayahs_timings":[{"ayah_key":"1:1","start_ms":…,"end_ms":…},…]}]}`).
 *
 * MP3Quran and Itqan list what is heard in order: the opening as ayah 0 or -1, and an ayah again where the reciter goes
 * back to it. An ayah then starts where it is first heard, and what is repeated of the ones before is heard with it.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * (but see `withOpeningAyah`) or more than [maxMissing], is refused, so a stretch never plays the wrong ayah.
 *
 * [openings] is the ayah of the mushaf that each timed ayah opens, 0 for one that begins inside an ayah of the mushaf
 * (`timedAyahs`): a recitation of Warsh, for one, is timed by another count. An ayah of the mushaf that opens none is
 * heard like a skipped one.
 */
export function parseTiming(
  kind: TimingKind,
  text: string,
  ayahCount: number,
  openings: number[] = Array.from({ length: ayahCount }, (_, i) => i + 1),
): AyahSpan[] {
  let root: unknown;
  try {
    root = JSON.parse(text);
  } catch (error) {
    throw new Error("Unreadable timing", { cause: error });
  }
  const timed = timedRows(kind, root);
  if (!fits(timed, openings.length)) throw new Error("Timing does not match the surah");
  const ayas = inMushaf(timed, openings);
  if (!ayas.length) throw new Error("Timing does not match the surah");
  const numbered = ayas.map((row) => row[0] ?? 0);
  const starts = ayas.map((row) => row[1] ?? 0);
  const last = timed[timed.length - 1] ?? [];
  const spans =
    kind === "wahy"
      ? spansFromStarts(starts, whole(field(root, "start")), whole(field(root, "end")))
      : // The last timed ayah's own end would cut off a last ayah the timing skipped: run to the file's end then.
        spansFromStarts(starts, null, last[0] === openings.length ? (last[2] ?? null) : null);
  const byAyah = new Map(numbered.map((ayah, i) => [ayah, spans[i]]));
  let previous = spans[0];
  const result: AyahSpan[] = [];
  for (let ayah = 1; ayah <= ayahCount; ayah++) {
    previous = byAyah.get(ayah) ?? previous;
    if (!previous) throw new Error("Timing does not match the surah");
    result.push(previous);
  }
  return result;
}

function timedRows(kind: TimingKind, root: unknown): number[][] {
  if (kind === "mp3quran") return withOpeningAyah(asFirstHeard(mp3QuranRows(root)));
  return kind === "itqan" ? asFirstHeard(itqanRows(root)) : numberRows(field(root, "ayas"));
}

/** Rows that are lists: the numbers at the start of each. A row that lacks one is empty, and so refused. */
function numberRows(rows: unknown): number[][] {
  return Array.isArray(rows)
    ? rows.map((row) => (Array.isArray(row) ? (numbers(row) ?? []) : []))
    : [];
}

/** MP3Quran's rows in the same form. */
function mp3QuranRows(root: unknown): number[][] {
  return Array.isArray(root)
    ? root.map((row) => wholes(row, "ayah", "start_time", "end_time"))
    : numberRows(field(field(root, "data"), "ayahs"));
}

function itqanRows(root: unknown): number[][] {
  const results = field(root, "results");
  const rows =
    Array.isArray(results) && results.length === 1 ? field(results[0], "ayahs_timings") : null;
  if (!Array.isArray(rows)) return [];
  return rows.map((row) => {
    const ayah = whole(String(field(row, "ayah_key")).split(":")[1]);
    const times = wholes(row, "start_ms", "end_ms");
    return ayah === null || !times.length ? [] : [ayah, ...times];
  });
}

/**
 * Each ayah once, where it is first heard, without the opening. The last ends where the recitation does, which is later
 * than its first time when the reciter went back. A row that goes back to an ayah not heard yet stays, and is refused.
 */
function asFirstHeard(rows: number[][]): number[][] {
  if (rows.some((row) => !row.length)) return rows;
  const heard = new Set<number>();
  const recited = rows.filter(([ayah = 0]) => ayah > 0);
  const first = recited.filter(([ayah = 0]) => !heard.has(ayah) && heard.add(ayah));
  const end = recited.at(-1)?.[2];
  const last = first.at(-1);
  return last && end !== undefined ? [...first.slice(0, -1), [...last.slice(0, 2), end]] : first;
}

/**
 * MP3Quran leaves out a first ayah it does not hear: in al-Fatihah the basmala, from a reciter who does not say it
 * aloud. What comes before the second ayah can only be the first and the opening, so both are heard from the beginning
 * of the file.
 */
function withOpeningAyah(rows: number[][]): number[][] {
  const [first, ...rest] = rows;
  return first?.[0] === 2 ? [[1, 0], [2, 0, ...first.slice(2)], ...rest] : rows;
}

/**
 * The timed ayahs under the numbers of the mushaf, without those that begin inside one of its ayahs. Most counts
 * leave out the basmala of al-Fatihah: it is what is heard before the first ayah.
 */
function inMushaf(timed: number[][], openings: number[]): number[][] {
  const ayas = timed.flatMap(([number = 0, start = 0]) => {
    const ayah = openings[number - 1];
    return ayah ? [[ayah, start]] : [];
  });
  const [first = 1, start = 0] = ayas[0] ?? [];
  return first > 1 && start > 0 ? [[1, 0], ...ayas] : ayas;
}

/** More than this many ayahs of a surah without a time of their own is an alignment of something else. */
const maxMissing = 3;

/**
 * Whether [ayas] time this surah: numbered from 1 in order, none past its last ayah, at most [maxMissing] missing,
 * and each starting no earlier than the one before.
 */
function fits(ayas: number[][], ayahCount: number) {
  if (!ayas.length || ayas.some((row) => row.length < 2)) return false;
  const numbered = ayas.map((row) => row[0] ?? 0);
  return (
    numbered[0] === 1 &&
    numbered.every((n, i) => i === 0 || (numbered[i - 1] ?? 0) < n) &&
    (numbered[numbered.length - 1] ?? 0) <= ayahCount &&
    ayahCount - numbered.length <= maxMissing &&
    ayas.every((row, i) => i === 0 || (ayas[i - 1]?.[1] ?? 0) <= (row[1] ?? 0))
  );
}

/**
 * The leading whole numbers of a row, which stop at its first array (Quran.com's word segments); null when one of
 * them is not a whole number or fewer than two are, as Kotlin's `longOrNull` refuses it. JSON.parse cannot tell
 * `12.0` from `12`, so this accepts the first where the native reader would refuse the row.
 */
function numbers(row: unknown[]): number[] | null {
  const leading: number[] = [];
  for (const item of row) {
    if (typeof item === "object" && item !== null) break;
    const value = whole(item);
    if (value === null) return null;
    leading.push(value);
  }
  return leading.length >= 2 ? leading : null;
}

/** A whole number, or a string of one, as Kotlin's `JsonPrimitive.longOrNull` reads it; null for anything else. */
function whole(value: unknown): number | null {
  if (typeof value === "number") return Number.isSafeInteger(value) ? value : null;
  if (typeof value === "string" && /^[+-]?\d+$/.test(value)) {
    const parsed = Number(value);
    return Number.isSafeInteger(parsed) ? parsed : null;
  }
  return null;
}

/** The whole numbers under [names], or none when one is missing. */
function wholes(value: unknown, ...names: string[]): number[] {
  const read = names.map((name) => whole(field(value, name))).filter((number) => number !== null);
  return read.length === names.length ? read : [];
}

/** A field of a JSON object, or undefined for anything that is not one. */
function field(value: unknown, name: string): unknown {
  return typeof value === "object" && value !== null && !Array.isArray(value)
    ? (value as Record<string, unknown>)[name]
    : undefined;
}
