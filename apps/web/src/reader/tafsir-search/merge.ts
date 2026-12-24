import { pairs } from "./answer";
import type { TafsirHit } from "./query";

/** What one place found, the server or this browser: every ayah with its score, and the hits read so far. */
export interface Source {
  /** `[key, score, …]`, best first. */
  ranking: readonly number[];
  /** The first of them, in the same order. */
  hits: readonly TafsirHit[];
}

/** What another place's agreement counts beside the better score: as the engine counts another book's. */
const agreement = 0.5;

/** Found in the text of the book, not by the subjects of the ayah alone. */
const inText = (hit: TafsirHit) => Boolean(hit.snippet?.highlights.length);

/**
 * The hits of all [sources] as one list, best first; an ayah that several found is one hit with the books of all. The
 * order comes from the whole rankings, so it stays as more hits are read: the list ends at the first ayah whose hit is
 * not read yet, and [next] is the source to read on.
 */
export function mergeHits(sources: readonly Source[]) {
  const scores = new Map<number, number[]>();
  sources.forEach(({ ranking }, at) => {
    for (const [key, score] of pairs(ranking)) {
      const of = scores.get(key) ?? sources.map(() => 0);
      of[at] = score;
      scores.set(key, of);
    }
  });
  const combined = (of: number[]) => {
    const best = Math.max(...of);
    return best + agreement * (of.reduce((sum, score) => sum + score, 0) - best);
  };
  const ordered = [...scores]
    .map(([key, of]) => ({ key, of, score: combined(of) }))
    .sort((a, b) => b.score - a.score || a.key - b.key);
  const read = sources.map(({ hits }) => new Map(hits.map((hit) => [hit.key, hit])));
  const rows: TafsirHit[] = [];
  for (const { key, of } of ordered) {
    const found = read
      .flatMap((hits, at) => {
        const hit = hits.get(key);
        return hit ? [{ hit, score: of[at] ?? 0 }] : [];
      })
      .sort((a, b) => Number(inText(b.hit)) - Number(inText(a.hit)) || b.score - a.score)
      .map(({ hit }) => hit);
    const [first] = found;
    if (!first) return { rows, total: ordered.length, next: of.indexOf(Math.max(...of)) };
    const books = found.filter(inText).flatMap(({ book, others }) => [book, ...others]);
    rows.push({
      ...first,
      page: found.find((hit) => hit.page)?.page,
      others: [...new Set(books)].filter((book) => book !== first.book),
    });
  }
  return { rows, total: ordered.length, next: undefined };
}
