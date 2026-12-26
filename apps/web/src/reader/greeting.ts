/** Raised, with the rows of news.tsx changed, by a release whose news is worth stopping a reader for. */
export const NEWS = "1";

/** The visit being opened, and what the browser remembers of the ones before it. */
interface Visit {
  path: string;
  hash: string;
  /** Back from the sign-in, to the account it was for. */
  back: boolean;
  /** The memorization or the listening the last visit left open goes on. */
  reopens: boolean;
  /** `reader-tour`. */
  toured: string | null;
  /** `reader-news`. */
  news: string | null;
}

/**
 * What a visit opens with: the tour on the first one, «ما الجديد» once for a reader who took the tour before it. A
 * link shows its place alone, and the news waits for a visit that does not go on with something.
 */
export function greeting({
  path,
  hash,
  back,
  reopens,
  toured,
  news,
}: Visit): "tour" | "news" | undefined {
  if (path !== "/" || hash || back) return undefined;
  if (!toured) return "tour";
  return !reopens && news !== NEWS ? "news" : undefined;
}
