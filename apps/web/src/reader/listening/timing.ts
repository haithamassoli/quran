import { type AyahSpan, spansFromStarts, type TimingKind } from "@/lib/quran";

/**
 * Reads the timings of one surah file into one span per ayah, by the rules of the native reader
 * (shared/data/src/commonMain/kotlin/listening/RecitationTiming.kt, `parseTiming`): change both together.
 *
 * Wahy's own alignment (`wahy`: `{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; Quran.com's
 * (`qurancom`: `{"ayas":[[ayah,start,end,…],…]}`) and MP3Quran's (`mp3quran`:
 * `[{"ayah":…,"start_time":…,"end_time":…},…]`, where ayah 0 is the opening) also give where the last one ends.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * or more than [maxMissing], is refused, so a stretch never plays the wrong ayah.
 *
 * [openings] is the ayah of the mushaf that each timed ayah opens, 0 for one that begins inside an ayah of the mushaf
 * (`timedAyahs`): a recitation of Warsh is timed by another count. An ayah of the mushaf that opens none is heard
 * like a skipped one.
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
  const timed = kind === "mp3quran" ? mp3QuranRows(root) : rows(root);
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

/** Wahy's and Quran.com's rows: the numbers at the start of each. */
function rows(root: unknown): number[][] {
  const ayas = field(root, "ayas");
  return Array.isArray(ayas)
    ? ayas.map((row) => (Array.isArray(row) ? (numbers(row) ?? []) : []))
    : [];
}

/** MP3Quran's rows in the same form, without the opening. A row that lacks a number is empty, and so refused. */
function mp3QuranRows(root: unknown): number[][] {
  if (!Array.isArray(root)) return [];
  return root
    .map((row) => {
      const read = ["ayah", "start_time", "end_time"].map((name) => whole(field(row, name)));
      return read.every((value) => value !== null) ? read : [];
    })
    .filter((row) => row[0] !== 0);
}

/**
 * The timed ayahs under the numbers of the mushaf, without those that begin inside one of its ayahs. Warsh does not
 * count the basmala of al-Fatihah: it is what is heard before the first ayah.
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

/** A field of a JSON object, or undefined for anything that is not one. */
function field(value: unknown, name: string): unknown {
  return typeof value === "object" && value !== null && !Array.isArray(value)
    ? (value as Record<string, unknown>)[name]
    : undefined;
}
