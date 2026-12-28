/**
 * «التكرار» as the web's player, dock and listening screen see it. What is heard after an ayah of a repeat is the
 * shared rule (shared/core `listening/ListeningRepeat.kt`); here is what the screens ask around it.
 */
import { listeningRepeat, type RepeatInfo, repeatWithin } from "@/lib/quran";
import { ayahsOfPage } from "../page-of";
import type { Catalog } from "../types";
import type { RecitationState } from "./player";
import { recites } from "./reciters";

export const repeatScopes = ["ayah", "passage", "page", "surah"] as const;
export type RepeatScope = (typeof repeatScopes)[number];

/** The choices of the panels, as in shared/core; 0 is until the reader ends it. */
export const repeatCounts = [2, 3, 5, 10, 0];
/** How often, for a reader who chose only what to repeat. */
export const usualCount = 3;

export const inRepeat = (repeat: RepeatInfo, surah: number, ayah: number) => {
  const key = surah * 1000 + ayah;
  return (
    repeat.fromSurah * 1000 + repeat.fromAyah <= key && key <= repeat.toSurah * 1000 + repeat.toAyah
  );
};

/** Whether both repeat the same ayahs, however often and by whatever name. */
export const sameAyahs = (a: RepeatInfo, b: RepeatInfo) =>
  a.fromSurah === b.fromSurah &&
  a.fromAyah === b.fromAyah &&
  a.toSurah === b.toSurah &&
  a.toAyah === b.toAyah;

/** [repeat] heard for the [round]th time. */
export const inRound = (repeat: RepeatInfo, round: number) =>
  listeningRepeat(
    repeat.scope,
    repeat.fromSurah,
    repeat.fromAyah,
    repeat.toSurah,
    repeat.toAyah,
    repeat.times,
    round,
  );

/** The same ayahs, repeated [times] times. */
export const inTimes = (repeat: RepeatInfo, times: number) =>
  listeningRepeat(
    repeat.scope,
    repeat.fromSurah,
    repeat.fromAyah,
    repeat.toSurah,
    repeat.toAyah,
    times,
  );

/** The last ayah of a passage of a surah of [count] ayahs that starts as [ayah], the one heard, and the two after it. */
export const usualEnd = (ayah: number, count: number) => Math.min(count, ayah + 2);

/** The ayahs [from]..[to] of one surah. */
export const passageOf = (surah: number, from: number, to: number, times: number) =>
  listeningRepeat(from === to ? "ayah" : "passage", surah, from, surah, to, times);

/**
 * What a choice of [scope] repeats, from where the voice is: a passage starts as the ayah heard and the two after it.
 * Nothing where it is not known: the page of the ayah, or its ayahs with a catalog of an older download (page-of.ts).
 */
export function repeatOf(
  scope: RepeatScope,
  { surah, ayah, page, reader }: RecitationState,
  catalog: Catalog,
  times: number,
): RepeatInfo | undefined {
  const count = catalog.surahs[surah - 1]?.count ?? ayah;
  if (scope === "ayah") return listeningRepeat(scope, surah, ayah, surah, ayah, times);
  if (scope === "surah") return listeningRepeat(scope, surah, 1, surah, count, times);
  if (scope === "passage")
    return listeningRepeat(scope, surah, ayah, surah, usualEnd(ayah, count), times);
  const on = page === undefined ? undefined : ayahsOfPage(catalog, page);
  if (!on?.some((part) => part.surah === surah)) return undefined;
  // Only the surahs of the page that the voice has, around the one heard.
  const at = on.findIndex((part) => part.surah === surah);
  let [first, last] = [at, at];
  while (first > 0 && recites(reader, on[first - 1]?.surah ?? 0)) first--;
  while (last < on.length - 1 && recites(reader, on[last + 1]?.surah ?? 0)) last++;
  const [from, to] = [on[first], on[last]];
  return from && to && listeningRepeat(scope, from.surah, from.first, to.surah, to.last, times);
}

/**
 * The places the steps and the slider reach: a passage that is repeated keeps them in it, a single ayah does not
 * (native `ListeningState.reach`).
 */
export function reachOf(
  { repeat, excerpt, surah }: RecitationState,
  catalog: Catalog,
): [first: number, last: number] {
  if (excerpt) return [1, excerpt.info.ayahs.length];
  const [first, last] = (repeat && repeat.scope !== "ayah" && repeatWithin(repeat, surah)) || [];
  return [first ?? 1, last ?? catalog.surahs[surah - 1]?.count ?? 1];
}
