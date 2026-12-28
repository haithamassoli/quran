import { excerpts } from "@aywabayan/core";

/**
 * One selected recitation, «تلاوة مختارة» (shared/core listening/Excerpts.kt): a stretch of one surah as it was recited
 * on one occasion, in a file of its own.
 *
 * @property name `person` and `recording` in one line, for a place without a layout.
 * @property first the lowest ayah recited, and `last` the highest.
 * @property duration in milliseconds.
 * @property searchText what a search looks in.
 * @property ayahs the ayahs in the order heard, one that is repeated more than once: a place in the excerpt is an index
 *   into these, never an ayah.
 * @property starts when each of `ayahs` begins, in milliseconds.
 */
export interface CatalogExcerpt {
  id: string;
  name: string;
  person: string;
  recording: string | undefined;
  surah: number;
  first: number;
  last: number;
  url: string;
  duration: number;
  searchText: string;
  ayahs: readonly number[];
  starts: readonly number[];
}

let catalogExcerpts: CatalogExcerpt[] | undefined;

/** Every selected recitation, in the order they are listed and follow one another. */
export function excerptCatalog(): readonly CatalogExcerpt[] {
  catalogExcerpts ??= excerpts().map((info) => ({
    id: info.id,
    name: info.name,
    person: info.person,
    recording: info.recording ?? undefined,
    surah: info.surah,
    first: info.first,
    last: info.last,
    url: info.url,
    duration: info.duration,
    searchText: info.searchText,
    ayahs: [...info.ayahs],
    starts: [...info.starts],
  }));
  return catalogExcerpts;
}
