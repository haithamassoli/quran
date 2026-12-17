import { readFileSync } from "node:fs";
import { resolve } from "node:path";

/**
 * The native app's tajweed index (tools/quran-data/README.md, "Native tajweed index"): one row per page with its
 * QCF 4 font's SHA-256, palette offset and line runs. It is read from the native resource so the repository keeps
 * a single reviewed copy. The handler reads no request data and reads the file synchronously, so the build
 * prerenders it and a deployment needs no access to the native sources.
 */
export function GET() {
  try {
    const index = readFileSync(
      resolve(
        /* turbopackIgnore: true */ "../../shared/ui/src/commonMain/composeResources/files/tajweed.txt",
      ),
      "utf8",
    );
    return new Response(index, {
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
