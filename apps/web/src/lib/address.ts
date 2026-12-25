/**
 * The addresses of the reader: what one opens, and how the reader writes its own. The grammar is that of `QuranLink`
 * in shared/core, which the server and the apps use. The reader reads its address before anything else and does
 * without the Kotlin core on its first load, so this is the same grammar once more, small, without the ayah counts;
 * address.test.ts compares the two. The first script of the page (reader/boot.tsx) and the service worker
 * (public/sw.js) recognise the same paths.
 */
import type { Mode } from "@/reader/modes";

export type Place =
  | { kind: "surah" | "page" | "juz" | "hizb"; number: number }
  /** From `first` to `last` of the surah `number`, the same for one ayah. */
  | { kind: "ayahs"; number: number; first: number; last: number };

export interface Address {
  place: Place;
  mode?: Mode;
  /** The slug of a tafsir as the link has it; whoever opens it looks it up. */
  tafsir?: string;
  /** The word of the one ayah to open the word panel on. */
  word?: number;
  /** The id of a voice for the listening mode, as the link has it. */
  reciter?: string;
}

const modeNames: Mode[] = ["reading", "tajweed", "text", "tafsir", "practice", "listening"];
const limits = { surah: 114, page: 604, juz: 30, hizb: 60 };
const name = /^[a-z0-9-]{1,60}$/;
const isPlace = (kind: keyof typeof limits, number: number) =>
  number >= 1 && number <= limits[kind];

function placeOfHash(hash: string): Place | undefined {
  const page = Number(/^#page-(\d{1,3})$/.exec(hash)?.[1]);
  if (isPlace("page", page)) return { kind: "page", number: page };
  const key = Number(/^#ayah-(\d{4,6})$/.exec(hash)?.[1]);
  const surah = Math.floor(key / 1000);
  const ayah = key % 1000;
  return isPlace("surah", surah) && ayah
    ? { kind: "ayahs", number: surah, first: ayah, last: ayah }
    : undefined;
}

function placeOfPath(path: string): Place | undefined {
  const [, kind, id, ayah, end] =
    /^\/(surah|page|juz|hizb)\/([1-9]\d{0,2})(?:\/([1-9]\d{0,2})(?:-([1-9]\d{0,2}))?)?\/?$/.exec(
      path,
    ) ?? [];
  const number = Number(id);
  if (!kind || !isPlace(kind as keyof typeof limits, number)) return undefined;
  if (!ayah) return { kind: kind as keyof typeof limits, number };
  const first = Number(ayah);
  const last = Number(end ?? ayah);
  return kind === "surah" && (end === undefined || last > first)
    ? { kind: "ayahs", number, first, last }
    : undefined;
}

/** What the address opens; `undefined` for the home page, which opens where the reader left off. */
export function parseAddress({
  pathname,
  search,
  hash,
}: Pick<Location, "pathname" | "search" | "hash">): Address | undefined {
  // The addresses of older versions kept the place in the hash, over any path.
  const place = placeOfHash(hash) ?? placeOfPath(pathname);
  if (!place) return undefined;
  const query = new URLSearchParams(search);
  const named = (key: string) => {
    const value = query.get(key);
    return value && name.test(value) ? value : undefined;
  };
  const word = query.get("word") ?? "";
  return {
    place,
    mode: modeNames.find((mode) => mode === query.get("mode")),
    tafsir: named("tafsir"),
    word:
      place.kind === "ayahs" && place.first === place.last && /^[1-9]\d{0,2}$/.test(word)
        ? Number(word)
        : undefined,
    reciter: named("reciter"),
  };
}

/** The path and the query of an address, as `QuranLink.path` writes them. */
export function addressPath({ place, mode, tafsir, word, reciter }: Address): string {
  const path =
    place.kind === "ayahs"
      ? `/surah/${place.number}/${place.first}${place.last === place.first ? "" : `-${place.last}`}`
      : `/${place.kind}/${place.number}`;
  const query = new URLSearchParams();
  if (mode) query.set("mode", mode);
  // Without the mark of the backup's `@irab` and `@nozool`: some apps end a link they find in a text there.
  if (tafsir) query.set("tafsir", tafsir.replace(/^@/, ""));
  if (word) query.set("word", String(word));
  if (reciter) query.set("reciter", reciter);
  return query.size ? `${path}?${query}` : path;
}

/** The place of one ayah by its key, `surah * 1000 + ayah`. */
export const ayahPlace = (key: number, last = key % 1000): Place => ({
  kind: "ayahs",
  number: Math.floor(key / 1000),
  first: key % 1000,
  last,
});
