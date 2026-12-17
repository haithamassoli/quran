import { surahTimingUrl } from "@/lib/quran";
import { readLimited } from "../../../body";

// Timings hold a few numbers per ayah, or per word: far more than any real answer, and still a bound.
const timingLimit = 2 * 1024 * 1024;

// Wahy's timings allow no other origin (reader/listening/sources.ts). Only a reciter id of the shared catalog and a
// canonical surah number cross: the upstream address comes from the catalog, never from the request.
export async function GET(
  request: Request,
  context: RouteContext<"/api/recitation/timing/[reciter]/[surah]">,
) {
  const { reciter, surah } = await context.params;
  const url = /^[1-9]\d{0,2}$/.test(surah) ? surahTimingUrl(reciter, Number(surah)) : null;
  if (!url) return new Response(null, { status: 404 });
  try {
    const result = await fetch(url, {
      redirect: "error",
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(30_000)]),
    });
    const body =
      result.ok && result.headers.get("content-type")?.startsWith("application/json")
        ? await readLimited(result, timingLimit)
        : null;
    if (body) {
      return new Response(body, {
        headers: {
          "Content-Type": "application/json",
          // An alignment changes only when the file is re-encoded, which the catalog would follow.
          "Cache-Control": "public, max-age=604800",
          "X-Content-Type-Options": "nosniff",
        },
      });
    }
  } catch {
    // The player says the audio failed and offers a retry, without upstream details.
  }
  return new Response(null, { status: 502 });
}
