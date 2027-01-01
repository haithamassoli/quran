/**
 * Makes a page of the mushaf ready to draw whole, one of two ways, and remembers which one so that the mushaf draws
 * it the same way (mushaf.tsx).
 *
 * The page's QCF 4 font (qcf.ts) is the first choice: one download of about 110 KB, its glyph runs laid over the
 * pack's word boxes like the tajweed mushaf's. The lines the font does not cover (a surah's header, a separate
 * basmala) keep their line images, decoded here as well. When the font cannot be had in time, or cannot be trusted
 * (offline and never kept, a digest that does not match, an index that disagrees with the pack about the page), the
 * page is prepared as before the font: every line image decoded, so a partial download never passes for the whole
 * text. A CSS mask silently disappears on failure, hence the decoding before the page may show.
 *
 * A page of the installed mushaf (offline.tsx) carries its line images inside it: it takes the font only when the
 * font is at hand without the network, and its images otherwise.
 */
import type { QcfPage } from "./qcf";
import { layoutRuns, type TajweedRun } from "./tajweed/layout";
import type { ReaderPage } from "./types";

/** The runs of each line of the pages prepared with their font, by page object. */
const plainLines = new WeakMap<ReaderPage, TajweedRun[][]>();

/** The pages ready to be drawn. One read for its text alone (study/page-text.ts) is not. */
const prepared = new WeakSet<ReaderPage>();
export const isPrepared = (page: ReaderPage) => prepared.has(page);

/** The runs per line (0-based) of a page prepared with its font; absent where the line images draw it. */
export function preparedLines(page: ReaderPage) {
  return plainLines.get(page);
}

/** How often the line images of a page were asked for in vain. */
const tries = new WeakMap<ReaderPage, number>();
/**
 * Gives the line images of `page` another address, for when the requests for them hang: whoever asked for the same one
 * would only join those, in Safari even after the images have let go of them.
 */
export const askAnew = (page: ReaderPage) => tries.set(page, (tries.get(page) ?? 0) + 1);

/** The line image of `line` on `page`: embedded in an installed page, from the pack otherwise. */
export const lineImage = (page: ReaderPage, line: { line: number; image?: string }) =>
  line.image ??
  `/api/mushaf/lines/${page.page}/${line.line}.png${tries.has(page) ? `?${tries.get(page)}` : ""}`;

/** Decodes an image as the line masks fetch it, with the same CORS mode as CSS. */
export async function decodeImage(src: string, priority?: RequestPriority) {
  const image = new Image();
  image.crossOrigin = "anonymous";
  if (priority) image.fetchPriority = priority;
  image.src = src;
  await image.decode();
}

export interface Ways {
  /** The page's font, or a rejection when it cannot be had in time. */
  font: () => Promise<QcfPage>;
  /** Whether the font is at hand without the network. */
  kept: (page: number) => Promise<boolean>;
  decode: (src: string) => Promise<void>;
}

/** Nobody waits for a page any more whose font has not come: its line images are not worth asking for. */
export class LeftBehind extends Error {}

/** Prepares `page` with its font when it can, with its line images otherwise; resolves once it can be drawn whole. */
export async function preparePage(page: ReaderPage, ways: Ways) {
  const embedded = page.lines.some((line) => line.image);
  // A line without words, a surah's header or the basmala, needs its image whatever becomes of the font: it is asked
  // for beside the font, not after it.
  const written = new Set(page.words.map((word) => word.line));
  const wordless = new Map<number, Promise<void>>();
  for (const line of page.lines) {
    if (embedded || line.empty || written.has(line.line)) continue;
    const image = ways.decode(lineImage(page, line));
    image.catch(() => {});
    wordless.set(line.line, image);
  }
  let lines: TajweedRun[][] | undefined;
  try {
    if (!embedded || (await ways.kept(page.page)))
      lines = layoutRuns(page, (await ways.font()).row);
  } catch (error) {
    if (error instanceof LeftBehind) throw error;
    // The line images draw the page instead.
  }
  // With the font, only the lines it leaves to their images; without it, every line.
  await Promise.all(
    page.lines
      .filter((line) => !line.empty && !lines?.[line.line - 1]?.length)
      .map((line) => {
        const decode = () => ways.decode(lineImage(page, line));
        // One that failed meanwhile has its chance now, as if it were first asked for here.
        return wordless.get(line.line)?.catch(decode) ?? decode();
      }),
  );
  if (lines) plainLines.set(page, lines);
  prepared.add(page);
  return page;
}

/** Rejects once `ms` have passed, unless `promise` settled first. */
export function within<T>(promise: Promise<T>, ms: number) {
  return new Promise<T>((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(`Not ready in ${ms} ms`)), ms);
    promise.then(
      (value) => {
        clearTimeout(timer);
        resolve(value);
      },
      (error) => {
        clearTimeout(timer);
        reject(error);
      },
    );
  });
}
