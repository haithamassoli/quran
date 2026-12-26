import { readFileSync } from "node:fs";
import { resolve } from "node:path";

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

export const rowsResponse = (rows: string[]) =>
  // The last row's end is what tells the reader that nothing was cut off (`whole` in qcf.ts, `keptText`).
  new Response(`${rows.join("\n")}\n`, {
    headers: {
      "Content-Type": "text/plain; charset=utf-8",
      // A new deployment may correct the rows: the client also keeps the last copy for offline use.
      "Cache-Control": "public, max-age=3600, stale-while-revalidate=86400",
    },
  });
