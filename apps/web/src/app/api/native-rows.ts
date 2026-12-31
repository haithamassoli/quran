import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { packHeaders } from "@/reader/pack";

/** The rows of a text file of the native resources, which are the repository's single reviewed copy of it. */
export const nativeRows = (file: string) =>
  readFileSync(
    resolve(
      /* turbopackIgnore: true */ "../../shared/ui/src/commonMain/composeResources/files",
      file,
    ),
    "utf8",
  )
    .trimEnd()
    .split("\n");

export const rowHeaders = {
  ...packHeaders,
  // As long as the pack's own answers, but asked for again after an hour: a new deployment may correct the rows.
  "Cache-Control": "public, max-age=3600, stale-while-revalidate=691200",
};

export const rowsResponse = (rows: string[]) =>
  // The last row's end is what tells the reader that nothing was cut off (`whole` in qcf.ts, `keptText`).
  new Response(`${rows.join("\n")}\n`, {
    headers: { ...rowHeaders, "Content-Type": "text/plain; charset=utf-8" },
  });
