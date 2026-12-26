import { backupSourceOfBook, parseQuranLink } from "@aywabayan/core";
import type { Mode } from "@/reader/modes";
import type { Address, Place } from "../address";

/** A link into the mushaf as the server needs it. */
export interface FoundLink {
  address: Address;
  /** The page it opens, and the surah of the first ayah there. */
  page: number;
  surah: number;
  /** Its one address: the path and the query as the apps write them. */
  path: string;
}

/** The web's number of the tafsir a link names: a book's slug, or `irab` and `nozool`. */
export const bookOfSlug = (slug: string): number | undefined =>
  parseQuranLink(`/page/1?tafsir=${slug}`)?.book ?? undefined;

/** What a path of the site opens in the mushaf; `undefined` for one that names no place in it. */
export function findLink(path: string): FoundLink | undefined {
  const link = parseQuranLink(path);
  if (!link) return undefined;
  const { kind, number, first, last, page, surah } = link;
  const slug = link.book == null ? undefined : backupSourceOfBook(link.book)?.replace(/^@/, "");
  return {
    address: {
      place: (kind === "ayahs" ? { kind, number, first, last } : { kind, number }) as Place,
      mode: (link.mode as Mode | null) ?? undefined,
      tafsir: slug,
      word: link.word ?? undefined,
      reciter: link.reciter ?? undefined,
    },
    page,
    surah,
    path: link.path,
  };
}
