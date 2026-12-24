import type { TafsirSnippet, TafsirTextSearch } from "@/lib/quran";
import { pageSize, type Snippet, type TafsirAnswer, type TafsirQuery } from "./query";

/** The entry of an ayah in a book. */
export interface EntryRef {
  key: number;
  book: number;
}

/** [Map] key of an entry. */
export const entryId = ({ key, book }: EntryRef) => `${book}:${key}`;

/**
 * One page of the answer of [engine] to a query over [books]. Snippets are cut from the entries themselves, which
 * [read] fetches together (by [entryId]), so only the page asked for costs any.
 */
export async function answerFrom(
  engine: TafsirTextSearch,
  { text, surah, widened, offset }: TafsirQuery,
  books: number[],
  read: (entries: EntryRef[]) => Map<string, string> | Promise<Map<string, string>>,
  pageOf?: (key: number) => number | undefined,
): Promise<TafsirAnswer> {
  const results = engine.search(text, books.map(String), surah, widened);
  const shown = results.hits.slice(offset, offset + pageSize).map((hit) => ({
    key: hit.surah * 1000 + hit.ayah,
    passages: hit.passages.map(({ source, passage }) => ({ book: Number(source), passage })),
  }));
  // An ayah found by its subjects alone has no passage: it shows the start of the first book with a text on it.
  const placesOf = ({ passages }: (typeof shown)[number]) =>
    passages.length ? passages.slice(0, 1) : books.map((book) => ({ book, passage: 0 }));
  const entries = await read(
    shown.flatMap((hit) => placesOf(hit).map(({ book }) => ({ key: hit.key, book }))),
  );
  const snippets: TafsirSnippet[] = [];
  const hits = shown.map((hit) => {
    let snippet: Snippet | null = null;
    let from = placesOf(hit)[0]?.book ?? 0;
    for (const { book, passage } of placesOf(hit)) {
      const raw = entries.get(entryId({ key: hit.key, book }));
      const found = raw ? results.snippet(raw, passage) : null;
      if (!found?.text) continue;
      snippets.push(found);
      from = book;
      snippet = {
        text: found.text,
        highlights: found.highlights,
        cutStart: found.cutStart,
        cutEnd: found.cutEnd,
        segment: found.segment ?? null,
      };
      break;
    }
    return {
      key: hit.key,
      page: pageOf?.(hit.key),
      book: from,
      others: hit.passages.slice(1).map(({ book }) => book),
      snippet,
    };
  });
  return {
    topics: results.topics.map(({ id, name, parent, ayahs }) => ({
      id,
      name,
      parent: parent ?? null,
      ayahs: pairs(ayahs).flatMap(([surah, ayah]) => {
        const key = surah * 1000 + ayah;
        return [key, pageOf?.(key) ?? 0];
      }),
    })),
    ranking: offset
      ? []
      : results.hits.flatMap((hit) => [
          hit.surah * 1000 + hit.ayah,
          Math.round(hit.score * 1000) / 1000,
        ]),
    hits,
    expansions: results.expansions.map(({ asked, said }) => ({ asked, said })),
    suggestion: offset ? null : (results.suggestion(text, snippets) ?? null),
  };
}

/** A flat `[a, b, a, b, …]` as its pairs. */
export function pairs(flat: readonly number[]): [number, number][] {
  const out: [number, number][] = [];
  for (let i = 0; i + 1 < flat.length; i += 2) out.push([flat[i] ?? 0, flat[i + 1] ?? 0]);
  return out;
}
