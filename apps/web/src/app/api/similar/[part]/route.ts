import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { similarParts } from "@/reader/similar/parts";

/** Both parts, so that the build writes them and a deployment needs no access to the native sources. */
export function generateStaticParams() {
  return similarParts.map((part) => ({ part }));
}

const file = resolve(
  /* turbopackIgnore: true */ "../../shared/ui/src/commonMain/composeResources/files",
  "search/similar.tsv",
);

/**
 * The scholars' table of similar passages (tools/quran-data/similar.py), read from the native resource so that the
 * repository keeps a single reviewed copy. `table` is the file, 400 KB compressed, which a card, a review or a test
 * asks for. `places` is its first two columns, 40 KB: all that the lines under the words need, and whether an ayah
 * has a card (reader/similar/table.ts).
 */
export async function GET(_request: Request, { params }: RouteContext<"/api/similar/[part]">) {
  const { part } = await params;
  if (!similarParts.some((name) => name === part)) return new Response(null, { status: 404 });
  try {
    const rows = readFileSync(file, "utf8").trimEnd().split("\n");
    const kept =
      part === "table"
        ? rows
        : rows
            .filter((row) => !row.startsWith("#"))
            .map((row) => row.split("\t").slice(0, 2).join("\t"));
    // The last row's end is what tells the reader that nothing was cut off.
    return new Response(`${kept.join("\n")}\n`, {
      headers: {
        "Content-Type": "text/plain; charset=utf-8",
        // A new deployment may correct the table: the client also keeps the last copy for offline use.
        "Cache-Control": "public, max-age=3600, stale-while-revalidate=86400",
      },
    });
  } catch {
    return new Response(null, { status: 404 });
  }
}
