import { surahAudioUrl } from "@/lib/quran";
import { needsProxy } from "@/reader/listening/sources";

// A download of a surah file whose host allows no other origin (reader/listening/sources.ts); streaming plays the
// host directly. Only catalog reciters on such a host are relayed, so this never becomes a proxy for any URL or for
// the hosts the browser can reach itself. The body streams through without being held in memory.
export async function GET(
  request: Request,
  context: RouteContext<"/api/recitation/audio/[reciter]/[surah]">,
) {
  const { reciter, surah } = await context.params;
  const url = /^[1-9]\d{0,2}$/.test(surah) ? surahAudioUrl(reciter, Number(surah)) : null;
  if (!url || !needsProxy(url)) return new Response(null, { status: 404 });
  try {
    const result = await fetch(url, {
      redirect: "error",
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(300_000)]),
    });
    const type = result.headers.get("content-type") ?? "";
    if (result.status === 200 && result.body && type.startsWith("audio/")) {
      return new Response(result.body, {
        headers: {
          "Content-Type": type,
          "Cache-Control": "public, max-age=2592000",
          "X-Content-Type-Options": "nosniff",
        },
      });
    }
  } catch {
    // The download says it stopped and can be resumed, without upstream details.
  }
  return new Response(null, { status: 502 });
}
