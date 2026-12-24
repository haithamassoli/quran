import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { PART_PAGES } from "@/reader/tajweed/parts";

const PAGES = 604;
const PARTS = Math.ceil(PAGES / PART_PAGES);

/** Every part, so that the build writes them all and a deployment needs no access to the native sources. */
export function generateStaticParams() {
  return [...Array.from({ length: PARTS }, (_, i) => ({ part: String(i + 1) })), { part: "words" }];
}

const read = (file: string) =>
  readFileSync(
    resolve(
      /* turbopackIgnore: true */ "../../shared/ui/src/commonMain/composeResources/files",
      file,
    ),
    "utf8",
  );

let index: string[] | undefined;
function readIndex() {
  index ??= read("tajweed.txt").trimEnd().split("\n");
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
 *
 * Both are read from the native resources so the repository keeps a single reviewed copy.
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/tajweed/[part]">) {
  const { part } = await params;
  const number = /^[1-9]\d?$/.test(part) ? Number(part) : 0;
  if (part !== "words" && (number < 1 || number > PARTS))
    return new Response(null, { status: 404 });
  try {
    const rows =
      part === "words"
        ? read("tajweed_words.txt").trimEnd().split("\n")
        : readIndex().slice((number - 1) * PART_PAGES, number * PART_PAGES);
    // The last row's end is what tells the reader that nothing was cut off (qcf.ts `whole`).
    return new Response(`${rows.join("\n")}\n`, {
      headers: {
        "Content-Type": "text/plain; charset=utf-8",
        // A new deployment may review new fonts: the client also keeps the last copy for offline use.
        "Cache-Control": "public, max-age=3600, stale-while-revalidate=86400",
      },
    });
  } catch {
    return new Response(null, { status: 404 });
  }
}
