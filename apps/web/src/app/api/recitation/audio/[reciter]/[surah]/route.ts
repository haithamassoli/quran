import { surahAudioUrl } from "@/lib/quran";
import { needsProxy } from "@/reader/listening/sources";
import { askUpstream, relayed } from "../../../../relay";

// A download of a surah file whose host allows no other origin (reader/listening/sources.ts); streaming plays the
// host directly. Only catalog reciters on such a host are relayed, so this never becomes a proxy for any URL or for
// the hosts the browser can reach itself. The body streams through without being held in memory.
//
// Vercel ends a function after 300 seconds unless `maxDuration` says otherwise, the time its body streams included. So
// a slow download needs more than one answer: a range crosses, and what tells how long the file is and which version.
// `Content-Length` would not: Next.js drops it.
export async function GET(
  request: Request,
  context: RouteContext<"/api/recitation/audio/[reciter]/[surah]">,
) {
  const { reciter, surah } = await context.params;
  const url = /^[1-9]\d{0,2}$/.test(surah) ? surahAudioUrl(reciter, Number(surah)) : null;
  if (!url || !needsProxy(url)) return new Response(null, { status: 404 });
  try {
    const result = await askUpstream(request, url, 300_000, asked(request));
    const type = result.headers.get("content-type") ?? "";
    const { status } = result;
    if ((status === 200 || status === 206) && result.body && type.startsWith("audio/")) {
      const answer = relayed(result.body, type, 2592000, status);
      for (const name of ["Content-Range", "Last-Modified", "ETag"]) {
        const value = result.headers.get(name);
        if (value) answer.headers.set(name, value);
      }
      // No cache on the way may take a part for the file.
      if (status === 206) answer.headers.set("Cache-Control", "no-store");
      return answer;
    }
    await result.body?.cancel();
    if (status === 416) return new Response(null, { status });
  } catch {
    // The download says it stopped and can be resumed, without upstream details.
  }
  return new Response(null, { status: 502 });
}

/** What the host is told of [request]: one plain range at most, and the version that it is meant for. */
function asked({ headers }: Request) {
  // A range of a compressed body would be no part of the file.
  const told: Record<string, string> = { "Accept-Encoding": "identity" };
  const range = headers.get("range");
  if (!range || !/^bytes=\d{1,12}-\d{0,12}$/.test(range)) return told;
  const version = headers.get("if-range");
  return { ...told, Range: range, ...(version && { "If-Range": version }) };
}
