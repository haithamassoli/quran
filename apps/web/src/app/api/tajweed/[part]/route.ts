import { PART_PAGES } from "@/reader/tajweed/parts";
import { nativeRows, rowsResponse } from "../../native-rows";

const PAGES = 604;
const PARTS = Math.ceil(PAGES / PART_PAGES);

/** Every part, so that the build writes them all and a deployment needs no access to the native sources. */
export function generateStaticParams() {
  return [...Array.from({ length: PARTS }, (_, i) => ({ part: String(i + 1) })), { part: "words" }];
}

let index: string[] | undefined;
function readIndex() {
  index ??= nativeRows("tajweed.txt");
  return index;
}

/**
 * A part of the native app's tajweed index (tools/quran-data/README.md, "Native tajweed index"): one row per page
 * with its QCF 4 font's SHA-256, palette offset and line runs, for [PART_PAGES] pages. A page cannot be drawn with
 * its font before its row is here, and the whole index is 36 KB that a slow connection carried ahead of the reader's
 * own code; a part is about 1 KB and holds the rows of the pages turned to next as well.
 *
 * The part `words` is the native `tajweed_words.txt`, whole: how many words of each page have each rule, which only the
 * colour key asks for (reader/tajweed/words.ts).
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/tajweed/[part]">) {
  const { part } = await params;
  const number = /^[1-9]\d?$/.test(part) ? Number(part) : 0;
  if (part !== "words" && (number < 1 || number > PARTS))
    return new Response(null, { status: 404 });
  try {
    return rowsResponse(
      part === "words"
        ? nativeRows("tajweed_words.txt")
        : readIndex().slice((number - 1) * PART_PAGES, number * PART_PAGES),
    );
  } catch {
    return new Response(null, { status: 404 });
  }
}
