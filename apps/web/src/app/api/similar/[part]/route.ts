import { listSurahs, SimilarBook } from "@/lib/quran";
import { hasCard, similarParts } from "@/reader/similar/parts";
import { nativeRows, rowsResponse } from "../../native-rows";

/** All the parts, so that the build writes them and a deployment needs no access to the native sources. */
export function generateStaticParams() {
  return similarParts.map((part) => ({ part }));
}

/**
 * Which ayahs have a card, by the rule of shared/core, which the browser then does not need: a line a surah, a digit an
 * ayah.
 */
function cards(places: string[]) {
  const book = new SimilarBook(places.join("\n"));
  let index = 0;
  return listSurahs().map(({ ayahCount }) =>
    Array.from({ length: ayahCount }, () => (hasCard(book, index++) ? 1 : 0)).join(""),
  );
}

/**
 * The scholars' table of similar passages (tools/quran-data/similar.py). `table` is the file, 400 KB compressed, which
 * a card, a review or a test asks for. `places` is its first two columns, 40 KB: all that the lines under the words
 * need. `cards` tells the sheet of an ayah whether it has any, in 1 KB (reader/similar/cards.ts).
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/similar/[part]">) {
  const { part } = await params;
  if (!similarParts.some((name) => name === part)) return new Response(null, { status: 404 });
  try {
    const rows = nativeRows("search/similar.tsv");
    if (part === "table") return rowsResponse(rows);
    const places = rows
      .filter((row) => !row.startsWith("#"))
      .map((row) => row.split("\t").slice(0, 2).join("\t"));
    return rowsResponse(part === "cards" ? cards(places) : places);
  } catch {
    return new Response(null, { status: 404 });
  }
}
