import { ayahSpans, recitations, surahTimedAyahs, surahTimingKind } from "@aywabayan/core";

/**
 * One voice of the shared catalog (shared/core practice/Reciters.kt).
 *
 * @property name `person` and `recording` in one line, for a place without a layout.
 * @property recording what sets it apart from the plain recording of the same person, such as «مجوّد».
 * @property kind `ayah`: one file per ayah; `surah`: one file per surah, cut at each ayah by its timings.
 * @property bytes the approximate size of all the voice recorded.
 * @property surahs the surahs of the voice in the order of the mushaf, fewer than 114 for one that recorded only some.
 */
export interface CatalogReciter {
  id: string;
  name: string;
  person: string;
  recording: string | undefined;
  kind: "ayah" | "surah";
  bytes: number;
  surahs: readonly number[];
}

let catalogReciters: CatalogReciter[] | undefined;

/** All the voices in the native picker order, the six the apps started with first. */
export function reciterCatalog(): readonly CatalogReciter[] {
  catalogReciters ??= recitations().map((info) => ({
    id: info.id,
    name: info.name,
    person: info.person,
    recording: info.recording ?? undefined,
    kind: info.kind === "surah" ? "surah" : "ayah",
    bytes: info.bytes,
    surahs: [...info.surahs],
  }));
  return catalogReciters;
}

/** One ayah inside a surah file, in milliseconds; `end` is null when it runs to the end of the file. */
export interface AyahSpan {
  start: number;
  end: number | null;
}

/**
 * The stretch of each ayah from the start of every ayah in order, by the shared `ayahSpans`: each ends where the
 * next starts, the first takes in an opening before [start], the last runs to [end]. Ayahs that start at one moment
 * share one span, the same object, which tells the player they were heard together. Empty for starts out of order.
 */
export function spansFromStarts(
  starts: number[],
  start: number | null,
  end: number | null,
): AyahSpan[] {
  const flat = ayahSpans(starts, start, end);
  const spans: AyahSpan[] = [];
  for (let i = 0; i + 1 < flat.length; i += 2) {
    const to = flat[i + 1] ?? -1;
    const span = { start: flat[i] ?? 0, end: to < 0 ? null : to };
    const before = spans.at(-1);
    spans.push(before?.start === span.start && before.end === span.end ? before : span);
  }
  return spans;
}

/** How the timings of a surah file are written. */
export type TimingKind = (typeof timingKinds)[number];

const timingKinds = ["wahy", "qurancom", "mp3quran", "itqan"] as const;

/** How a surah-file reciter's timings are written, or null for a reciter with a file per ayah. */
export function timingKind(reciter: string): TimingKind | null {
  const kind = surahTimingKind(reciter);
  return timingKinds.find((known) => known === kind) ?? null;
}

/**
 * The ayah of the mushaf that each ayah timed in one surah file opens, 0 for one that begins inside an ayah of the
 * mushaf: a recitation of Warsh, for one, is timed by another count. Undefined when the timings count as the mushaf does.
 */
export function timedAyahs(reciter: string, surah: number): number[] | undefined {
  const ayahs = surahTimedAyahs(reciter, surah);
  return ayahs ? [...ayahs] : undefined;
}
