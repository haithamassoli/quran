import { similarParts } from "@/reader/similar/parts";
import { nativeRows, rowsResponse } from "../../native-rows";

/** Both parts, so that the build writes them and a deployment needs no access to the native sources. */
export function generateStaticParams() {
  return similarParts.map((part) => ({ part }));
}

/**
 * The scholars' table of similar passages (tools/quran-data/similar.py). `table` is the file, 400 KB compressed, which
 * a card, a review or a test asks for. `places` is its first two columns, 40 KB: all that the lines under the words
 * need, and whether an ayah has a card (reader/similar/table.ts).
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/similar/[part]">) {
  const { part } = await params;
  if (!similarParts.some((name) => name === part)) return new Response(null, { status: 404 });
  try {
    const rows = nativeRows("search/similar.tsv");
    return rowsResponse(
      part === "table"
        ? rows
        : rows
            .filter((row) => !row.startsWith("#"))
            .map((row) => row.split("\t").slice(0, 2).join("\t")),
    );
  } catch {
    return new Response(null, { status: 404 });
  }
}
