import { type AyahSpan, spansFromStarts } from "@/lib/quran";

/**
 * Reads Wahy's timings of one surah file into one span per ayah, by the rules of the native reader
 * (shared/data/src/commonMain/kotlin/listening/RecitationTiming.kt, `parseTiming`): change both together.
 *
 * Its own alignment (`wahy`: `{"ayas":[[ayah,start],…],"start":…,"end":…}`) gives where each ayah starts; Quran.com's
 * (`qurancom`: `{"ayas":[[ayah,start,end,…],…]}`) also gives where the last one ends.
 *
 * Wahy's alignment skips an ayah here and there, most often the last of a surah. A skipped ayah is heard within the
 * one before it, so both get that one stretch. A response that numbers the ayahs out of order, misses the first one
 * or more than [maxMissing], is refused, so a stretch never plays the wrong ayah.
 */
export function parseTiming(
  kind: "wahy" | "qurancom",
  text: string,
  ayahCount: number,
): AyahSpan[] {
  let root: unknown;
  try {
    root = JSON.parse(text);
  } catch (error) {
    throw new Error("Unreadable timing", { cause: error });
  }
  if (!isObject(root)) throw new Error("Unreadable timing");
  const ayas = Array.isArray(root.ayas)
    ? root.ayas.map((row) => (Array.isArray(row) ? (numbers(row) ?? []) : []))
    : [];
  if (!fits(ayas, ayahCount)) throw new Error("Timing does not match the surah");
  const numbered = ayas.map((row) => row[0] ?? 0);
  const starts = ayas.map((row) => row[1] ?? 0);
  const last = ayas[ayas.length - 1] ?? [];
  const spans =
    kind === "wahy"
      ? spansFromStarts(starts, whole(root.start), whole(root.end))
      : // The last timed ayah's own end would cut off a last ayah the timing skipped: run to the file's end then.
        spansFromStarts(
          starts,
          null,
          numbered[numbered.length - 1] === ayahCount ? (last[2] ?? null) : null,
        );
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

function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
