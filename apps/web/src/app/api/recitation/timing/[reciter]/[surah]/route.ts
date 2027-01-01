import { formerTimingUrl, surahTimingUrl } from "@/lib/quran";
import { askUpstream, relayed } from "../../../../relay";
import { readLimited } from "../../../body";

// Timings hold a few numbers per ayah, or per word: far more than any real answer, and still a bound.
const timingLimit = 2 * 1024 * 1024;

// Not every host of timings allows another origin (reader/listening/sources.ts). Only a reciter id of the shared catalog and a
// canonical surah number cross: the upstream address comes from the catalog, never from the request.
export async function GET(
  request: Request,
  context: RouteContext<"/api/recitation/timing/[reciter]/[surah]">,
) {
  const { reciter, surah } = await context.params;
  const number = /^[1-9]\d{0,2}$/.test(surah) ? Number(surah) : 0;
  // A page that was open before MP3Quran's timings moved reads only their former form, and does not say `v`.
  const former = new URL(request.url).searchParams.has("v")
    ? null
    : formerTimingUrl(reciter, number);
  const url = former ?? surahTimingUrl(reciter, number);
  if (!url) return new Response(null, { status: 404 });
  try {
    const result = await askUpstream(request, url, 30_000);
    const body =
      result.ok && result.headers.get("content-type")?.startsWith("application/json")
        ? await readLimited(result, timingLimit)
        : null;
    // An alignment changes only when the file is re-encoded, which the catalog would follow.
    if (body) return relayed(body, "application/json", 604800);
  } catch {
    // The player says the audio failed and offers a retry, without upstream details.
  }
  return new Response(null, { status: 502 });
}
